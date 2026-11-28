package dev.aeroscapes.regression;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.worldgen.StarterShips;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.rope.RopeHolderBlock;
import dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorBlock;
import dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.PlayerRespawnLogic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/** Dedicated fixture for native ship creation, controls, moving deck and safe fallback land. */
public final class StarterShipRegression {
  private static final BlockPos DECK = new BlockPos(0, 1, -2);
  private static final BlockPos GANGWAY = new BlockPos(3, 1, -2);
  private static final BlockPos MOORING = new BlockPos(3, 1, -3);
  private static final BlockPos MOORING_TOOLS = new BlockPos(2, 1, -3);
  private static final BlockPos BONUS_CHEST = new BlockPos(-2, 1, -3);

  private StarterShipRegression() {}

  public static void verify(ServerLevel level, boolean docked, boolean reload) {
    BlockPos spawn = level.getSharedSpawnPos();
    require(
        spawn.equals(PlayerRespawnLogic.getOverworldRespawnPos(level, spawn.getX(), spawn.getZ())),
        "Ship world must retain an independently safe land spawn");
    var player = player(level, "StarterPilot");
    StarterShips.firstJoin(player);
    UUID starter = ((PlayerFreezeExtension) player).sable$getFrozenToSubLevel();
    require(starter != null, "A fresh spawn waits on the actual native deck");
    var container = SubLevelContainer.getContainer(level);
    require(
        container.getSubLevel(starter) instanceof ServerSubLevel,
        "Landing can resolve the saved native starter ship");
    var ship = (ServerSubLevel) container.getSubLevel(starter);
    BlockPos plot = ship.getPlot().getCenterBlock();
    require(player.position().distanceTo(landOn(ship)) < 0.1, "Spawn on supported center deck");
    if (level.getServer().getWorldData().worldGenOptions().generateBonusChest()) {
      require(
          level.getBlockEntity(plot.offset(BONUS_CHEST)) instanceof ChestBlockEntity chest
              && BuiltInLootTables.SPAWN_BONUS_CHEST.equals(chest.getLootTable()),
          "World bonus chest on deck retains the native loot table");
    }
    if (!reload && docked) verifyDock(level, ship, plot);
    if (!reload && !docked) verifyFreeLaunch(level, ship, plot);
    if (reload) {
      require(
          respawn(player(level, "ReloadPilot"))
                  .getDimensionTransition()
                  .pos()
                  .distanceTo(landOn(ship))
              < 0.1,
          "The restarted world still respawns on the ship");
      LogUtils.getLogger()
          .info(
              "Starting ship regression passed: mode={} seed={} ship={}",
              (docked ? "docked_ship" : "free_ship") + "_reload",
              level.getSeed(),
              starter);
      return;
    }

    BlockPos burner = plot.offset(0, 1, 0);
    require(
        level.getBlockEntity(burner) instanceof HotAirBurnerBlockEntity heater
            && heater.getBalloon() instanceof ServerBalloon balloon
            && balloon.getTotalFilledVolume() > 1,
        "The native starter airship is inflated at creation");
    var position = new Vector3d(ship.logicalPose().position());
    var pilot =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "FlightPilot", landOn(ship), null);
    StarterShips.firstJoin(pilot.player);
    var flight = new Flight(level, ship, docked, position, pilot);
    NeoForge.EVENT_BUS.addListener(flight::tick);
    NeoForge.EVENT_BUS.addListener(flight::stop);
  }

  private static void verifyTransitionThroughHolding(
      ServerLevel level,
      dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer container,
      ServerSubLevel ship) {
    UUID id = ship.getUniqueId();
    Vec3 deck = landOn(ship);
    var holding = container.getHoldingChunkMap();
    holding.moveToUnloaded(ship, new ChunkPos(BlockPos.containing(deck)));
    require(container.getSubLevel(id) == null, "The free ship is in native holding, outside spawn");
    require(holding.getHoldingSubLevel(id) != null, "The starter exists in native holding");
    var player = player(level, "LateStarterPilot");
    StarterShips.firstJoin(player);
    require(
        id.equals(((PlayerFreezeExtension) player).sable$getFrozenToSubLevel())
            && player.position().distanceTo(deck) < 0.1,
        "First arrival retrieves an unloaded free ship before its native save pointer updates");
    require(container.getSubLevel(id) instanceof ServerSubLevel, "Sable restores the starter plot");
  }

  private static void verifyFreeLaunch(ServerLevel level, ServerSubLevel ship, BlockPos plot) {
    require(
        !(level.getBlockEntity(plot.offset(MOORING)) instanceof RopeConnectorBlockEntity),
        "Free flight begins independent of a native mooring");
    var center = BlockPos.containing(ship.logicalPose().transformPosition(Vec3.atCenterOf(plot)));
    boolean openVoid = true;
    for (int dx = -4; dx <= 4 && openVoid; dx++) {
      for (int dz = -7; dz <= 7; dz++) {
        int x = center.getX() + dx;
        int z = center.getZ() + dz;
        int surface =
            level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15)
                + 1;
        if (surface != level.getMinBuildHeight()) {
          openVoid = false;
          break;
        }
      }
    }
    LogUtils.getLogger()
        .info(
            "Starter free ship launch: seed={} center={} openVoid={}",
            level.getSeed(),
            center,
            openVoid);
    if (Boolean.getBoolean("aeroscapes.regression.freeShipVoid"))
      require(openVoid, "The selected seed must launch above open void");
  }

  private static void verifyDock(ServerLevel level, ServerSubLevel ship, BlockPos plot) {
    var connector = level.getBlockEntity(plot.offset(MOORING));
    require(
        connector instanceof RopeConnectorBlockEntity rope && rope.getRopeHolder().isAttached(),
        "Docked deck initially attaches through the actual rope connector");
    require(
        level.getBlockEntity(plot.offset(MOORING_TOOLS)) instanceof BarrelBlockEntity tools
            && tools.getItem(0).is(Items.SHEARS),
        "The starter can release the mooring without crafting equipment first");
    Vec3 gangway =
        ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(plot.offset(GANGWAY)));
    BlockPos pier = BlockPos.containing(gangway).east().below();
    require(
        level.getBlockState(pier).is(Blocks.SPRUCE_PLANKS),
        "The gangway joins a world-supported pier at deck height");
    int stairs = 0;
    while (level.getBlockState(pier.east()).is(Blocks.SPRUCE_STAIRS)) {
      pier = pier.east().below();
      stairs++;
      require(stairs <= 6, "Expected a bounded approach to island land");
    }
    BlockPos nativeLanding = pier.east().above();
    require(
        stairs > 0
            && nativeLanding.equals(
                PlayerRespawnLogic.getOverworldRespawnPos(
                    level, nativeLanding.getX(), nativeLanding.getZ())),
        "Pier stairs reach safe native land");
  }

  private static final class Flight {
    private final ServerLevel level;
    private final ServerSubLevel ship;
    private final boolean docked;
    private final Vector3d initial;
    private final TestShipPlayerSession pilot;
    private int ticks;
    private Vector3d departure;
    private double turnStart;

    Flight(
        ServerLevel level,
        ServerSubLevel ship,
        boolean docked,
        Vector3d initial,
        TestShipPlayerSession pilot) {
      this.level = level;
      this.ship = ship;
      this.docked = docked;
      this.initial = initial;
      this.pilot = pilot;
    }

    void stop(ServerStoppingEvent event) {
      if (event.getServer() == level.getServer()) pilot.close();
    }

    void tick(ServerTickEvent.Post event) {
      if (event.getServer() != level.getServer() || ++ticks > 240) return;
      pilot.tick();
      if (ticks == 20) startDrive();
      if (ticks == 80) {
        flightSample();
        var lift =
            (ThrottleLeverBlockEntity)
                level.getBlockEntity(ship.getPlot().getCenterBlock().offset(0, 1, -1));
        lift.setSignal(9);
      }
      if (ticks == 240) {
        verifyTurn();
        return;
      }
      if (ticks != 160) return;
      flightSample();
      var plot = ship.getPlot().getCenterBlock();
      for (int side : new int[] {-2, 2}) {
        require(
            level.getBlockEntity(plot.offset(side * 2, 1, 6))
                    instanceof BasePropellerBlockEntity propeller
                && Math.abs(propeller.getSpeed()) >= 120
                && Math.abs(propeller.getScaledThrust()) > 1,
            "Each starter throttle independently drives a propeller delivering native thrust");
      }
      var motion = new Vector3d(ship.logicalPose().position()).sub(departure);
      require(Math.hypot(motion.x, motion.z) >= 1.0, "Starter ship can depart");
      require(motion.y > 0.75, "Native lift lever can raise the vessel clear of its launch height");
      var player = player(level, "MovingPilot");
      Vec3 movingDeck = landOn(ship);
      require(
          respawn(player).getDimensionTransition().pos().distanceTo(movingDeck) < 0.1,
          "Respawn follows a departed ship's deck");
      BlockPos feet = plot.offset(DECK);
      var air = level.getBlockState(feet);
      level.setBlockAndUpdate(feet, Blocks.STONE.defaultBlockState());
      try {
        var fallback = respawn(player(level, "RescuePilot"));
        require(
            fallback.getDimensionTransition() == fallback.getOriginalDimensionTransition(),
            "An unsafe deck keeps the native fallback on real land");
        var fallbackPos = BlockPos.containing(fallback.getDimensionTransition().pos());
        var support = fallbackPos.below();
        var floor = level.getBlockState(support);
        require(
            fallback.getDimensionTransition().newLevel() == level
                && fallbackPos.getY() >= 50
                && floor.getFluidState().isEmpty()
                && Block.isFaceFull(floor.getCollisionShape(level, support), Direction.UP)
                && level.noCollision(
                    EntityType.PLAYER
                        .getDimensions()
                        .makeBoundingBox(fallback.getDimensionTransition().pos())),
            "Native fallback has a walkable floor: " + fallbackPos + " " + floor);
      } finally {
        level.setBlockAndUpdate(feet, air);
      }
      turnStart = yaw();
      toggleDrive(-2);
    }

    private void verifyTurn() {
      var plot = ship.getPlot().getCenterBlock();
      var left = (BasePropellerBlockEntity) level.getBlockEntity(plot.offset(-4, 1, 6));
      var right = (BasePropellerBlockEntity) level.getBlockEntity(plot.offset(4, 1, 6));
      double rotation = yaw() - turnStart;
      double turn = Math.abs(Math.atan2(Math.sin(rotation), Math.cos(rotation)));
      flightSample();
      LogUtils.getLogger().info("Starter ship differential yaw radians={}", turn);
      require(
          Math.abs(left.getScaledThrust()) < 0.1 && Math.abs(right.getScaledThrust()) > 1,
          "One drive lever stops only its own native propeller");
      require(turn > 0.06, "Independent thrust can turn the moving airship");
      pilot.close();
      if (!docked)
        verifyTransitionThroughHolding(level, SubLevelContainer.getContainer(level), ship);
      LogUtils.getLogger()
          .info(
              "Starting ship regression passed: mode={} seed={} ship={}",
              docked ? "docked_ship" : "free_ship",
              level.getSeed(),
              ship.getUniqueId());
    }

    private double yaw() {
      var forward = new Vector3d(0, 0, -1).rotate(ship.logicalPose().orientation());
      return Math.atan2(forward.x, forward.z);
    }

    private void flightSample() {
      var container = SubLevelContainer.getContainer(level);
      var plot = ship.getPlot().getCenterBlock();
      var left = (BasePropellerBlockEntity) level.getBlockEntity(plot.offset(-4, 1, 6));
      var right = (BasePropellerBlockEntity) level.getBlockEntity(plot.offset(4, 1, 6));
      var burner = (HotAirBurnerBlockEntity) level.getBlockEntity(plot.offset(0, 1, 0));
      double volume =
          burner.getBalloon() instanceof ServerBalloon balloon ? balloon.getTotalFilledVolume() : 0;
      LogUtils.getLogger()
          .info(
              "Starter flight: docked={} tick={} delta={} velocity={} rpm=({}, {}) thrust=({}, {})"
                  + " gas={} liftSignal={}",
              docked,
              ticks,
              new Vector3d(ship.logicalPose().position()).sub(departure),
              container.physicsSystem().getPipeline().getLinearVelocity(ship, new Vector3d()),
              left.getSpeed(),
              right.getSpeed(),
              left.getScaledThrust(),
              right.getScaledThrust(),
              volume,
              burner.getSignalStrength());
    }

    private void startDrive() {
      require(
          SubLevelContainer.getContainer(level).getSubLevel(ship.getUniqueId()) == ship
              && !ship.isRemoved(),
          "The deck player's active native plot remains loaded");
      require(
          ship.logicalPose().position().distance(initial) < 2.0,
          "Undriven airship remains near the starter dock or launch position");
      departure = new Vector3d(ship.logicalPose().position());
      var plot = ship.getPlot().getCenterBlock();
      if (docked) {
        var mooring = plot.offset(MOORING);
        var connector = (RopeConnectorBlockEntity) level.getBlockEntity(mooring);
        var block = (RopeConnectorBlock) level.getBlockState(mooring).getBlock();
        RopeHolderBlock.shearRope(block, level, mooring, pilot.player);
        require(!connector.getRopeHolder().isAttached(), "Use the native release at the dock");
      }
      toggleDrive(-2);
      toggleDrive(2);
    }

    private void toggleDrive(int side) {
      BlockPos lever = ship.getPlot().getCenterBlock().offset(side, 2, 3);
      var state = level.getBlockState(lever);
      ((LeverBlock) state.getBlock()).pull(state, level, lever, pilot.player);
    }
  }

  private static ServerPlayer player(ServerLevel level, String name) {
    return new ServerPlayer(
        level.getServer(),
        level,
        new GameProfile(UUID.randomUUID(), name),
        ClientInformation.createDefault());
  }

  private static Vec3 landOn(ServerSubLevel ship) {
    var feet = ship.getPlot().getCenterBlock().offset(DECK);
    return ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(feet).add(0, 0.08, 0));
  }

  private static PlayerRespawnPositionEvent respawn(ServerPlayer player) {
    var nativeDestination =
        player.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
    return NeoForge.EVENT_BUS.post(
        new PlayerRespawnPositionEvent(player, nativeDestination, false));
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
