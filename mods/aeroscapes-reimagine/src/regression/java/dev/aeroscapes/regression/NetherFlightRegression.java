package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.aeroscapes.testship.TestAirshipBlueprint;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineBlockEntity;
import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.joml.Vector3d;
import org.slf4j.Logger;

/** Native player portal, carried-component assembly and powered Nether ship lifecycle. */
final class NetherFlightRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final UUID PILOT = UUID.fromString("9482c1b6-caea-4bac-a169-663242218f91");
  private static final BlockPos NETHER_PORTAL = new BlockPos(644, 57, 514);
  private static final BlockPos OVERWORLD_PORTAL = new BlockPos(5152, 185, 4112);
  private static final BlockPos ASSEMBLY = NETHER_PORTAL.offset(7, 2, 5);
  private static final BlockPos HULL = NETHER_PORTAL.offset(5, 7, 25);
  private static final BlockPos BARREL = new BlockPos(4, 1, 2);
  private static final BlockPos TANK = new BlockPos(5, 1, 2);
  private static final int CARGO = 7;
  private static final int FLUID = 750;
  private static final List<String> PARTS =
      List.of(
          "simulated:red_portable_engine",
          "create:shaft",
          "minecraft:gold_block",
          "minecraft:diamond_block",
          "simulated:physics_assembler",
          "create:super_glue",
          "minecraft:coal");

  private enum Phase {
    PORTAL,
    ASSEMBLY,
    HULL,
    THRUST,
    STEER,
    LIFT,
    RESTORE,
    RESTORED_FLIGHT,
    FINISHED
  }

  private final MinecraftServer server;
  private final ServerLevel nether;
  private final String mode;
  private final Path checkpoint;
  private Phase phase;
  private long elapsed;
  private TestShipPlayerSession session;
  private ServerSubLevel hull;
  private UUID hullId;
  private UUID steeringId;
  private Vector3d initial;
  private double initialGas;

  private NetherFlightRegression(MinecraftServer server, String mode) throws IOException {
    this.server = server;
    this.nether = server.getLevel(Level.NETHER);
    this.mode = mode;
    checkpoint = server.getWorldPath(LevelResource.ROOT).resolve("nether-flight-fixture.dat");
    require(server.isDedicatedServer() && nether != null, "Use a disposable dedicated Nether");
    switch (mode) {
      case "prepare" -> prepare();
      case "reload" -> restore();
      default -> throw new IllegalArgumentException("Unknown Nether flight mode: " + mode);
    }
  }

  static void start(MinecraftServer server, String mode) {
    try {
      var fixture = new NetherFlightRegression(server, mode);
      NeoForge.EVENT_BUS.addListener(fixture::tick);
      NeoForge.EVENT_BUS.addListener(fixture::stop);
    } catch (IOException exception) {
      throw new IllegalStateException("Could not prepare the Nether flight fixture", exception);
    }
  }

  private void prepare() {
    require(!nether.getBlockState(NETHER_PORTAL.below()).is(Blocks.OBSIDIAN), "Use a fresh world");
    LOGGER.info(
        "Nether launch terrain seed={} biome={} floor={} roof={}",
        nether.getSeed(),
        nether.getBiome(NETHER_PORTAL).unwrapKey(),
        nether.getBlockState(NETHER_PORTAL.below()),
        nether.getBlockState(NETHER_PORTAL.above(28)));
    clearRoom(nether, NETHER_PORTAL.offset(-8, -2, -5), NETHER_PORTAL.offset(18, 16, 14));
    clearRoom(nether, HULL.offset(-14, -9, -13), HULL.offset(15, 27, 29));
    portal(nether, NETHER_PORTAL, 2, 3);
    var overworld = server.overworld();
    clearRoom(overworld, OVERWORLD_PORTAL.offset(-2, -2, -2), OVERWORLD_PORTAL.offset(5, 5, 2));
    portal(overworld, OVERWORLD_PORTAL, 2, 3);
    session =
        TestShipPlayerSession.create(
            overworld, PILOT, "NetherFlightPilot", Vec3.atBottomCenterOf(OVERWORLD_PORTAL), null);
    require(!session.player.getAbilities().instabuild, "Portal carrier must use survival");
    for (int index = 0; index < PARTS.size(); index++) {
      session
          .player
          .getInventory()
          .setItem(
              index + 1,
              new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(PARTS.get(index)))));
    }
    session.player.getInventory().setItem(9, new ItemStack(Items.COAL));
    phase = Phase.PORTAL;
  }

  private void restore() throws IOException {
    var tag = NbtIo.readCompressed(checkpoint, NbtAccounter.create(16384));
    hullId = tag.getUUID("hull");
    steeringId = tag.getUUID("steering");
    var position = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    force(nether, BlockPos.containing(position), 1);
    session = TestShipPlayerSession.create(nether, PILOT, "NetherFlightPilot", position, null);
    phase = Phase.RESTORE;
  }

  private void tick(ServerTickEvent.Post event) {
    if (event.getServer() != server || phase == Phase.FINISHED) return;
    require(++elapsed <= 500, "Nether flight timed out in phase " + phase);
    try {
      if (phase == Phase.PORTAL) {
        footTrip();
        return;
      }
      session.tick();
      switch (phase) {
        case PORTAL, ASSEMBLY -> {}
        case HULL -> launch();
        case THRUST -> thrust();
        case STEER -> steering();
        case LIFT -> lift();
        case RESTORE -> resume();
        case RESTORED_FLIGHT -> {
          if (elapsed >= 80) {
            require(
                propellerSpeed() > 0 && horizontalTravel() > 1, "Thrust failed after JVM restart");
            inspectCargo();
            finish();
          }
        }
        case FINISHED -> {}
      }
    } catch (IOException exception) {
      throw new IllegalStateException("Nether flight phase " + phase, exception);
    }
  }

  private void footTrip() {
    var player = session.player;
    if (player.serverLevel() != nether) {
      require(player.serverLevel() == server.overworld(), "Unexpected foot-portal dimension");
      var state = server.overworld().getBlockState(OVERWORLD_PORTAL);
      require(state.is(Blocks.NETHER_PORTAL), "Source frame extinguished");
      state.entityInside(server.overworld(), OVERWORLD_PORTAL, player);
      player.baseTick();
      if (elapsed == 1 || elapsed == 80) {
        LOGGER.info(
            "Ordinary foot portal contact tick={} progress={} cooldown={} destination={}",
            elapsed,
            player.portalProcess == null ? null : player.portalProcess.getPortalTime(),
            player.isOnPortalCooldown(),
            player.serverLevel().dimension().location());
      }
      return;
    }
    for (int index = 0; index < PARTS.size(); index++) {
      var found = player.getInventory().getItem(index + 1);
      require(
          found.getCount() == 1
              && BuiltInRegistries.ITEM.getKey(found.getItem()).toString().equals(PARTS.get(index)),
          "Ordinary portal lost component " + PARTS.get(index));
    }
    require(
        player.position().distanceToSqr(Vec3.atCenterOf(NETHER_PORTAL)) < 64,
        "Ordinary portal failed to find the prepared foot exit");
    LOGGER.info(
        "Ordinary Nether foot portal carried {} ship components to {}",
        PARTS.size(),
        player.position());
    next(Phase.ASSEMBLY);
    ShipAssemblyRegression.startNether(
        player,
        ASSEMBLY,
        ship -> {
          LOGGER.info(
              "Nether native assembly retained engine burn time and glued hull id={}",
              ship.getUniqueId());
          SubLevelContainer.getContainer(nether)
              .removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
          try {
            hull = TestShipRegression.prepareFlightHull(nether, HULL, PILOT);
          } catch (IOException exception) {
            throw new IllegalStateException("Could not load full control fixture", exception);
          }
          hullId = hull.getUniqueId();
          steeringId = bearing().getSubLevelID();
          installCargo();
          next(Phase.HULL);
        });
  }

  private void launch() {
    if (elapsed < 20) return;
    var player = session.player;
    var engine = engine();
    engine.inventory.clearContent();
    var coal = player.getInventory().removeItem(9, 1);
    require(coal.is(Items.COAL), "Carrier lacks the refuelling item");
    player.setItemInHand(InteractionHand.MAIN_HAND, coal);
    nether
        .getBlockState(engine.getBlockPos())
        .useItemOn(
            coal,
            nether,
            player,
            InteractionHand.MAIN_HAND,
            new BlockHitResult(
                Vec3.atCenterOf(engine.getBlockPos()), Direction.UP, engine.getBlockPos(), false));
    require(
        player.getMainHandItem().isEmpty() && !engine.inventory.getItem(0).isEmpty(),
        "Portable engine rejected the carried refuelling item");
    board();
    initial = pose();
    drive().setSignal(13);
    next(Phase.THRUST);
  }

  private void thrust() {
    if (elapsed < 120) return;
    require(
        propellerSpeed() > 0 && horizontalTravel() > 1,
        "Native throttle produced no horizontal flight");
    TestShipRegression.steer(session.player, wheel(), 30);
    next(Phase.STEER);
  }

  private void steering() {
    if (elapsed < 80) return;
    require(
        Math.abs(wheel().getAngle()) > 20 && Math.abs(bearing().getTargetAngleDegrees()) > 20,
        "Steering input did not move the native steering mechanism");
    TestShipRegression.steer(session.player, wheel(), 0);
    drive().setSignal(15);
    initial = pose();
    initialGas = balloon().getTotalFilledVolume();
    entity(TestAirshipBlueprint.LIFT_LEVER, ThrottleLeverBlockEntity.class).setSignal(10);
    next(Phase.LIFT);
  }

  private void lift() throws IOException {
    if (elapsed < 160) return;
    require(
        balloon().getTotalFilledVolume() > initialGas + .5 && pose().y > initial.y + .2,
        "Native hot-air control produced no lift");
    require(
        pose().y > HULL.getY() - 8 && pose().y < HULL.getY() + 25,
        "Flight ran out of clearance in the prepared cavern lane");
    entity(TestAirshipBlueprint.LIFT_LEVER, ThrottleLeverBlockEntity.class).setSignal(8);
    inspectCargo();
    var position = pose();
    force(nether, BlockPos.containing(position.x, position.y, position.z), 1);
    var tag = new CompoundTag();
    tag.putUUID("hull", hullId);
    tag.putUUID("steering", steeringId);
    tag.putDouble("x", position.x);
    tag.putDouble("y", position.y);
    tag.putDouble("z", position.z);
    NbtIo.writeCompressed(tag, checkpoint);
    finish();
  }

  private void resume() {
    var container = SubLevelContainer.getContainer(nether);
    if (!(container.getSubLevel(hullId) instanceof ServerSubLevel restored)
        || !(container.getSubLevel(steeringId) instanceof ServerSubLevel)) return;
    hull = restored;
    if (!(entity(TestAirshipBlueprint.BURNER, HotAirBurnerBlockEntity.class).getBalloon()
        instanceof ServerBalloon)) return;
    require(
        steeringId.equals(bearing().getSubLevelID()) && balloon().getTotalFilledVolume() > 1,
        "The same steering child or hot air failed to survive restart");
    require(
        engine().getCurrentBurnTime() > 0 || !engine().inventory.getItem(0).isEmpty(),
        "Refuelled engine did not survive restart");
    inspectCargo();
    board();
    initial = pose();
    drive().setSignal(13);
    next(Phase.RESTORED_FLIGHT);
  }

  private void installCargo() {
    var center = hull.getPlot().getCenterBlock();
    for (int x = 1; x <= 5; x++) {
      var support = center.offset(x, 0, 2);
      if (nether.getBlockState(support).isAir())
        nether.setBlockAndUpdate(support, Blocks.SPRUCE_PLANKS.defaultBlockState());
    }
    nether.setBlockAndUpdate(center.offset(BARREL), Blocks.BARREL.defaultBlockState());
    nether.setBlockAndUpdate(
        center.offset(TANK),
        BuiltInRegistries.BLOCK
            .get(ResourceLocation.parse("create:fluid_tank"))
            .defaultBlockState());
    entity(BARREL, BarrelBlockEntity.class).setItem(0, new ItemStack(Items.DIAMOND, CARGO));
    require(
        entity(TANK, FluidTankBlockEntity.class)
                .getTankInventory()
                .fill(new FluidStack(Fluids.LAVA, FLUID), FluidAction.EXECUTE)
            == FLUID,
        "Create tank rejected test cargo");
  }

  private void inspectCargo() {
    var item = entity(BARREL, BarrelBlockEntity.class).getItem(0);
    var fluid = entity(TANK, FluidTankBlockEntity.class).getTankInventory().getFluid();
    require(item.is(Items.DIAMOND) && item.getCount() == CARGO, "Packed item cargo changed");
    require(
        fluid.getFluid() == Fluids.LAVA && fluid.getAmount() == FLUID,
        "Packed fluid cargo changed");
  }

  private void board() {
    var player = session.player;
    var seat = hull.getPlot().getCenterBlock().offset(TestAirshipBlueprint.SEAT);
    var world = hull.logicalPose().transformPosition(Vec3.atCenterOf(seat).add(0, .5, 0));
    player.teleportTo(nether, world.x, world.y, world.z, 0, 15);
    session.acknowledgeTeleport();
    SeatBlock.sitDown(nether, seat, player);
    require(player.isPassenger(), "Native seat did not accept the rider");
  }

  private static void portal(ServerLevel level, BlockPos origin, int width, int height) {
    for (int x = -1; x <= width; x++) {
      for (int y = -1; y <= height; y++) {
        if (x == -1 || x == width || y == -1 || y == height) {
          level.setBlockAndUpdate(origin.offset(x, y, 0), Blocks.OBSIDIAN.defaultBlockState());
        }
      }
    }
    PortalShape.findEmptyPortalShape(level, origin, Direction.Axis.X)
        .orElseThrow()
        .createPortalBlocks();
    require(
        level.getBlockState(origin).is(Blocks.NETHER_PORTAL), "Could not light ordinary portal");
  }

  private static void clearRoom(ServerLevel level, BlockPos min, BlockPos max) {
    for (var pos : BlockPos.betweenClosed(min, max)) {
      level.setBlock(
          pos,
          pos.getY() == min.getY()
              ? Blocks.STONE.defaultBlockState()
              : Blocks.AIR.defaultBlockState(),
          Block.UPDATE_CLIENTS);
    }
    force(level, min, 0);
    force(level, max, 0);
  }

  private static void force(ServerLevel level, BlockPos position, int radius) {
    ChunkPos.rangeClosed(new ChunkPos(position), radius)
        .forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
  }

  private void next(Phase next) {
    phase = next;
    elapsed = 0;
  }

  private Vector3d pose() {
    return new Vector3d(hull.logicalPose().position());
  }

  private double horizontalTravel() {
    var delta = pose().sub(initial);
    return Math.hypot(delta.x, delta.z);
  }

  private float propellerSpeed() {
    return Math.abs(
        entity(TestAirshipBlueprint.FORWARD_PROPELLER, KineticBlockEntity.class).getSpeed());
  }

  private ServerBalloon balloon() {
    return (ServerBalloon)
        entity(TestAirshipBlueprint.BURNER, HotAirBurnerBlockEntity.class).getBalloon();
  }

  private SwivelBearingBlockEntity bearing() {
    return entity(TestAirshipBlueprint.BEARING, SwivelBearingBlockEntity.class);
  }

  private SteeringWheelBlockEntity wheel() {
    return entity(TestAirshipBlueprint.WHEEL, SteeringWheelBlockEntity.class);
  }

  private PortableEngineBlockEntity engine() {
    return entity(TestAirshipBlueprint.ENGINE, PortableEngineBlockEntity.class);
  }

  private ThrottleLeverBlockEntity drive() {
    return entity(TestAirshipBlueprint.DRIVE_LEVER, ThrottleLeverBlockEntity.class);
  }

  private <T extends net.minecraft.world.level.block.entity.BlockEntity> T entity(
      BlockPos offset, Class<T> type) {
    return TestAirshipBlueprint.entity(hull, offset, type);
  }

  private void finish() {
    closePilot();
    next(Phase.FINISHED);
    server.saveEverything(false, true, true);
    LOGGER.info(
        "Nether flight regression passed: mode={} hull={} steering={} pose={}",
        mode,
        hullId,
        steeringId,
        pose());
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == server) closePilot();
  }

  private void closePilot() {
    if (session != null) {
      session.close();
      session = null;
    }
  }

  private static void require(boolean passed, String failure) {
    if (!passed) throw new IllegalStateException(failure);
  }
}
