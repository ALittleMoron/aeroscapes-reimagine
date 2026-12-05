package dev.aeroscapes.clientregression;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aeroscapes.testship.TestAirshipBlueprint;
import dev.aeroscapes.testship.TestShips;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.network.packets.ClientboundSableSnapshotDualPacket;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3d;

/** Checks that the real client receives, controls, and can rejoin a moving Sable airship. */
final class MovingShipTrackingClientCase {
  private static final BlockPos AIRFIELD_STAND = new BlockPos(2, 64, 2);
  private static final ResourceLocation TRACKING_MARKER =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "sable_tracking");
  private final ClientTest test;
  private final Vector3d start = new Vector3d();
  private final Vector3d serverPosition = new Vector3d();
  private UUID shipId;
  private TransportProbe transport;

  private MovingShipTrackingClientCase(ClientTest test) {
    this.test = test;
  }

  static void add(ClientTest test) {
    new MovingShipTrackingClientCase(test).schedule();
  }

  private void schedule() {
    test.fixture("moving-ship");
    test.step("Observe startup packets on the stock-airship connection", this::observeTransport);
    test.await("Prepare the airship fixture clearing", 180, server(this::prepareAirfield));
    test.await("Assemble the airship through native Sable tracking", 90, server(this::spawn));
    test.await("Load the real ship plot and board its seat", 90, this::boardedInClient);
    startMotion(13);
    test.await(
        "Movement stays on TCP until the tracking acknowledgment",
        () -> {
          if (transport == null) return true;
          if (transport.acknowledgments.get() == 0 || transport.reliableSnapshots.get() == 0)
            return false;
          ClientRegression.LOG.info(
              "Tracking regression observed {} reliable movement packets before acknowledgement",
              transport.reliableSnapshots.get());
          transport.release();
          return true;
        });
    followsMovingShip();
    test.fixture("moving-ship");
    test.await(
        "Rejoin and find the same moving airship",
        120,
        server(
            player -> {
              ServerSubLevel ship = ship(player);
              if (ship == null) return false;
              if (player.isPassenger()) return true;
              try {
                TestShips.board(player);
                return true;
              } catch (CommandSyntaxException failure) {
                throw new IllegalStateException(failure);
              }
            }));
    test.await("Load the saved ship plot and board its seat", 90, this::boardedInClient);
    startMotion(10);
    followsMovingShip();
  }

  private void observeTransport() {
    var connection = test.game.player.connection;
    boolean hasMarker = connection.hasChannel(TRACKING_MARKER);
    ClientTest.require(
        hasMarker
            || !Boolean.parseBoolean(
                test.optionalFixtureValue("moving-ship.requireTrackingMarker")),
        "Candidate connection did not negotiate the Sable tracking marker");
    if (!hasMarker) return;
    transport = new TransportProbe();
    connection
        .getConnection()
        .channel()
        .pipeline()
        .addBefore("packet_handler", "release_ship_tracking_probe", transport);
  }

  private boolean prepareAirfield(ServerPlayer player) {
    var level = player.serverLevel();
    for (int x = 0; x <= 2; x++) {
      for (int z = -1; z <= 1; z++) {
        level.getChunk(x, z);
        level.setChunkForced(x, z, true);
      }
    }
    for (var pos : BlockPos.betweenClosed(13, 82, -13, 32, 116, 15)) {
      if (!level.isEmptyBlock(pos)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
    }
    player.stopRiding();
    player.setGameMode(GameType.SURVIVAL);
    for (int y = 63; y <= 66; y++) {
      var state = (y == 63 ? Blocks.STONE : Blocks.AIR).defaultBlockState();
      level.setBlockAndUpdate(AIRFIELD_STAND.atY(y), state);
    }
    player.teleportTo(level, 2.5, 64, 2.5, -90, 0);
    return true;
  }

  private boolean spawn(ServerPlayer player) {
    if (!player.onGround()
        || !player.blockPosition().equals(AIRFIELD_STAND)
        || player.getDirection() != Direction.EAST) return false;
    for (int x = 0; x <= 2; x++) {
      for (int z = -1; z <= 1; z++) {
        if (player.serverLevel().getChunkSource().getChunkNow(x, z) == null) return false;
      }
    }
    try {
      ServerSubLevel ship = TestShips.spawn(player);
      shipId = ship.getUniqueId();
      ClientRegression.LOG.info("Tracking regression loaded server ship {}", shipId);
      return true;
    } catch (CommandSyntaxException failure) {
      throw new IllegalStateException(failure);
    }
  }

  private boolean boardedInClient() {
    ClientSubLevel ship = clientShip();
    return ship != null
        && ship.isFinalized()
        && test.game.player.isPassenger()
        && test.game.level.getBlockEntity(
                ship.getPlot().getCenterBlock().offset(TestAirshipBlueprint.DRIVE_LEVER))
            != null;
  }

  private void startMotion(int throttle) {
    test.await(
        "Change the real ship throttle to " + throttle,
        server(
            player -> {
              ServerSubLevel ship = ship(player);
              if (ship == null || !player.isPassenger()) return false;
              var lever =
                  TestAirshipBlueprint.entity(
                      ship, TestAirshipBlueprint.DRIVE_LEVER, ThrottleLeverBlockEntity.class);
              lever.setSignal(throttle);
              start.set(ship.logicalPose().position());
              return true;
            }));
  }

  private void followsMovingShip() {
    test.await(
        "Observe actual server movement past the loaded plot",
        90,
        server(
            player -> {
              ServerSubLevel ship = ship(player);
              if (ship == null || !player.isPassenger()) return false;
              serverPosition.set(ship.logicalPose().position());
              return serverPosition.distanceSquared(start) > 9;
            }));
    test.await(
        "Client pose advances to the server movement while the pilot stays aboard",
        30,
        () -> {
          ClientSubLevel ship = clientShip();
          if (ship == null || !ship.isFinalized() || !test.game.player.isPassenger()) return false;
          var position = ship.logicalPose().position();
          if (position.distanceSquared(start) <= 4 || position.distanceSquared(serverPosition) > 36)
            return false;
          ClientRegression.LOG.info(
              "Tracking regression ship {} start={} server={} client={}",
              shipId,
              start,
              serverPosition,
              position);
          return true;
        });
  }

  private ServerSubLevel ship(ServerPlayer player) {
    return (ServerSubLevel)
        SubLevelContainer.getContainer(player.serverLevel()).getSubLevel(shipId);
  }

  private ClientSubLevel clientShip() {
    return (ClientSubLevel) SubLevelContainer.getContainer(test.game.level).getSubLevel(shipId);
  }

  private static final class TransportProbe extends ChannelDuplexHandler {
    private final AtomicInteger acknowledgments = new AtomicInteger();
    private final AtomicInteger reliableSnapshots = new AtomicInteger();
    private final List<PendingWrite> held = new ArrayList<>();
    private ChannelHandlerContext context;

    @Override
    public void handlerAdded(ChannelHandlerContext added) {
      context = added;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) {
      if (message instanceof ServerboundCustomPayloadPacket packet
          && packet.payload().type().id().equals(TRACKING_MARKER)) {
        held.add(new PendingWrite(message, promise));
        acknowledgments.incrementAndGet();
      } else ctx.write(message, promise);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object message) {
      if (message instanceof ClientboundBundlePacket bundle) {
        for (var packet : bundle.subPackets()) countSnapshot(packet);
      } else countSnapshot(message);
      ctx.fireChannelRead(message);
    }

    private void countSnapshot(Object message) {
      if (message instanceof ClientboundCustomPayloadPacket packet
          && packet.payload() instanceof ClientboundSableSnapshotDualPacket) {
        reliableSnapshots.incrementAndGet();
      }
    }

    private void release() {
      context
          .executor()
          .execute(
              () -> {
                held.forEach(write -> context.write(write.message(), write.promise()));
                held.clear();
                context.flush();
                context.pipeline().remove(this);
              });
    }

    private record PendingWrite(Object message, ChannelPromise promise) {}
  }

  private BooleanSupplier server(Predicate<ServerPlayer> operation) {
    return new BooleanSupplier() {
      private CompletableFuture<Boolean> result;

      @Override
      public boolean getAsBoolean() {
        if (result != null && !result.isDone()) return false;
        if (result != null && result.join()) return true;
        var server = test.game.getSingleplayerServer();
        UUID playerId = test.game.player.getUUID();
        result =
            server.submit(
                () -> {
                  var player = server.getPlayerList().getPlayer(playerId);
                  return player != null && operation.test(player);
                });
        return false;
      }
    };
  }
}
