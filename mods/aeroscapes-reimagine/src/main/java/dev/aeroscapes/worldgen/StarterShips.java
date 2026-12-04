package dev.aeroscapes.worldgen;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.network.packets.tcp.ClientboundFreezePlayerPacket;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.tracking_points.SubLevelTrackingPointSavedData;
import dev.ryanhcode.sable.sublevel.tracking_points.TrackingPoint;
import dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Vector3d;

public final class StarterShips {
  private static final float DECK_YAW = 0;
  private static final Map<ServerPlayer, Deck> RESPAWNS = new WeakHashMap<>();

  private StarterShips() {}

  static void register() {
    Map.of(
            "aeronautics",
            "1.3.2",
            "simulated",
            "1.3.2",
            "create",
            "6.0.10",
            "sable",
            "2.0.6",
            "neoforge",
            "21.1.248")
        .forEach(
            (id, expected) -> {
              String actual =
                  ModList.get()
                      .getModContainerById(id)
                      .orElseThrow()
                      .getModInfo()
                      .getVersion()
                      .toString();
              if (!expected.equals(actual))
                throw new IllegalStateException(
                    "Review starter-airship support for " + id + " " + actual);
            });
    NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, StarterShips::createSpawn);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, StarterShips::chooseRespawn);
  }

  private static void createSpawn(LevelEvent.CreateSpawnPosition event) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || level.dimension() != Level.OVERWORLD
        || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)
        || !IslandTerrain.supports(generator)) return;
    var choice = StartingLocation.selected(level.getGameRules());
    if (choice != StartingLocation.DOCKED_SHIP && choice != StartingLocation.FREE_SHIP) return;
    BlockPos island = AeroscapesReimagine.ordinarySpawnAnchor(level, generator);
    boolean docked = choice == StartingLocation.DOCKED_SHIP;
    try {
      StarterShipSite site =
          docked
              ? StarterShipSite.docked(level, island)
              : StarterShipSite.free(
                  level, generator, island, AeroscapesReimagine.climateSpawnOrigin(level));
      if (site == null) {
        LogUtils.getLogger()
            .warn(
                "No clear site for {} starter airship near {} for seed {}; using a natural island",
                choice,
                island,
                level.getSeed());
        AeroscapesReimagine.setSpawn(event, level, generator, island);
        return;
      }
      var ship = assemble(level, site, docked);
      LogUtils.getLogger()
          .info(
              "Created {} starter airship {} at {} for seed {}",
              choice,
              ship.getUniqueId(),
              site.anchor(),
              level.getSeed());
    } catch (RuntimeException failure) {
      LogUtils.getLogger()
          .error(
              "Cannot assemble {} starter airship for seed {}; using a natural island",
              choice,
              level.getSeed(),
              failure);
      AeroscapesReimagine.setSpawn(event, level, generator, island);
      return;
    }
    // A missing or wrecked ship returns the player to vanilla's validated terrain spawn.
    event.getSettings().setSpawn(island, 0);
    event.setCanceled(true);
  }

  private static ServerSubLevel assemble(ServerLevel level, StarterShipSite site, boolean docked) {
    var container = SubLevelContainer.getContainer(level);
    var pose = new Pose3d();
    var anchor = site.anchor();
    pose.position().set(anchor.getX(), anchor.getY(), anchor.getZ());
    var ship = (ServerSubLevel) container.allocateNewSubLevel(pose);
    var pier = new ArrayList<BlockPos>();
    try {
      StarterShipBlueprint.place(ship, StarterShipBlueprint.blocks(docked));
      BlockPos plot = ship.getPlot().getCenterBlock();
      if (level.getServer().getWorldData().worldGenOptions().generateBonusChest()) {
        BlockPos chest = plot.offset(StarterShipBlueprint.BONUS_CHEST);
        if (!level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL)
            || !(level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity inventory))
          throw new IllegalStateException("Cannot place starter airship bonus chest");
        inventory.setLootTable(BuiltInLootTables.SPAWN_BONUS_CHEST, level.getRandom().nextLong());
      }

      Vector3d center =
          new Vector3d(ship.getMassTracker().getCenterOfMass())
              .sub(plot.getX(), plot.getY(), plot.getZ())
              .add(anchor.getX(), anchor.getY(), anchor.getZ());
      ship.logicalPose().position().set(center);
      container.physicsSystem().getPipeline().teleport(ship, center, pose.orientation());
      ship.updateLastPose();
      ship.updateBoundingBox();
      ship.forceUpdateGlobalBounds();
      StarterShipBlueprint.initialize(ship, docked);

      for (var entry : site.pier().entrySet()) {
        if (!level.setBlock(entry.getKey(), entry.getValue(), Block.UPDATE_ALL))
          throw new IllegalStateException("Cannot place starter airship pier at " + entry.getKey());
        pier.add(entry.getKey());
      }
      if (docked
          && (!(level.getBlockEntity(site.winch()) instanceof RopeWinchBlockEntity winch)
              || !(level.getBlockEntity(plot.offset(StarterShipBlueprint.MOORING))
                  instanceof RopeConnectorBlockEntity connector)
              || !winch.getRopeHolder().createRope(connector.getRopeHolder(), false))) {
        throw new IllegalStateException("Cannot attach the starter airship to its pier");
      }
      if (deck(level, ship) == null)
        throw new IllegalStateException("The starter airship has no safe deck landing");
      UUID location =
          SubLevelTrackingPointSavedData.getOrLoad(level)
              .generateTrackingPoint(deckAnchor(ship), ship);
      StarterShipData.remember(level, ship.getUniqueId(), location);
      return ship;
    } catch (RuntimeException failure) {
      try {
        for (BlockPos pos : pier.reversed())
          level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
      } catch (RuntimeException cleanup) {
        failure.addSuppressed(cleanup);
      }
      throw failure;
    }
  }

  public static void rememberHoldingChunk(ServerLevel level, UUID ship, ChunkPos chunk) {
    if (level.dimension() != Level.OVERWORLD) return;
    var data = StarterShipData.get(level);
    if (data != null && ship.equals(data.ship())) data.rememberHoldingChunk(chunk);
  }

  public static void rememberNativeSave(
      ServerLevel level, UUID ship, GlobalSavedSubLevelPointer pointer) {
    if (level.dimension() != Level.OVERWORLD || pointer == null) return;
    StarterShipData starter = StarterShipData.get(level);
    if (starter == null || !ship.equals(starter.ship()) || starter.trackingPoint() == null) return;
    starter.rememberHoldingChunk(pointer.chunkPos());
    var tracking = SubLevelTrackingPointSavedData.getOrLoad(level);
    var point = tracking.getTrackingPoint(starter.trackingPoint());
    if (point != null
        && point.inSubLevel()
        && ship.equals(point.subLevelID())
        && !pointer.equals(point.lastSavedSubLevelPointer())) {
      // Sable can serialize a held body after dropping its live plot.
      tracking.setTrackingPoint(
          starter.trackingPoint(),
          new TrackingPoint(true, ship, pointer, point.point(), point.globalPlaceholderPosition()));
    }
  }

  public static void firstJoin(ServerPlayer player) {
    Deck deck = currentDeck(player.serverLevel());
    if (deck == null) return;
    player
        .serverLevel()
        .getChunkSource()
        .addRegionTicket(
            TicketType.POST_TELEPORT,
            new ChunkPos(BlockPos.containing(deck.position)),
            1,
            player.getId());
    player.moveTo(deck.position.x, deck.position.y, deck.position.z, DECK_YAW, 0);
    // Sable sends the native freeze packet when PlayerList finishes registering the player.
    ((PlayerFreezeExtension) player).sable$freezeTo(deck.ship, deck.local);
  }

  private static void chooseRespawn(PlayerRespawnPositionEvent event) {
    if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)) return;
    var nativeDestination = event.getOriginalDimensionTransition();
    if (player.getRespawnPosition() != null && !nativeDestination.missingRespawnBlock()) return;
    ServerLevel level = player.getServer().overworld();
    Deck deck = currentDeck(level);
    if (deck == null) return;
    event.setDimensionTransition(
        new DimensionTransition(
            level, deck.position, Vec3.ZERO, DECK_YAW, 0, DimensionTransition.DO_NOTHING));
    RESPAWNS.put(player, deck);
  }

  public static void finishRespawn(ServerPlayer previous, ServerPlayer player) {
    Deck deck = RESPAWNS.remove(previous);
    if (deck == null || player.position().distanceToSqr(deck.position) > 0.01) return;
    ((PlayerFreezeExtension) player).sable$freezeTo(deck.ship, deck.local);
    player.connection.send(
        new ClientboundCustomPayloadPacket(
            new ClientboundFreezePlayerPacket(deck.ship, deck.local)));
  }

  private static Deck currentDeck(ServerLevel level) {
    if (level.dimension() != Level.OVERWORLD) return null;
    StarterShipData data = StarterShipData.get(level);
    if (data == null || data.ship() == null) return null;
    var container = SubLevelContainer.getContainer(level);
    var ship = container.getSubLevel(data.ship());
    if (ship == null) {
      var map = container.getHoldingChunkMap();
      var held = map.getHoldingSubLevel(data.ship());
      var point =
          data.trackingPoint() == null
              ? null
              : SubLevelTrackingPointSavedData.getOrLoad(level)
                  .getTrackingPoint(data.trackingPoint());
      var pointer =
          point != null && data.ship().equals(point.subLevelID())
              ? point.lastSavedSubLevelPointer()
              : null;
      var chunk = data.holdingChunk();
      if (held != null && chunk != null) {
        // The native UUID lookup uses only the chunk coordinate, including before a disk slot
        // exists.
        pointer = new GlobalSavedSubLevelPointer(chunk, (short) 0, (short) 0);
      }
      if (pointer != null) {
        try {
          map.snatchAndLoad(pointer, data.ship());
          ship = container.getSubLevel(data.ship());
        } catch (RuntimeException failure) {
          LogUtils.getLogger()
              .warn("Cannot load the starter airship {} for landing", data.ship(), failure);
        }
      }
    }
    return ship instanceof ServerSubLevel loaded && !loaded.isRemoved()
        ? deck(level, loaded)
        : null;
  }

  private static Vec3 deckAnchor(ServerSubLevel ship) {
    BlockPos feet = ship.getPlot().getCenterBlock().offset(StarterShipBlueprint.DECK);
    return Vec3.atBottomCenterOf(feet).add(0, 0.08, 0);
  }

  private static Deck deck(ServerLevel level, ServerSubLevel ship) {
    BlockPos feet = ship.getPlot().getCenterBlock().offset(StarterShipBlueprint.DECK);
    BlockPos support = feet.below();
    if (!StarterShipSite.clear(level, feet)
        || !StarterShipSite.clear(level, feet.above())
        || !Block.isFaceFull(
            level.getBlockState(support).getCollisionShape(level, support), Direction.UP)
        || ship.logicalPose().orientation().transform(new Vector3d(0, 1, 0)).y < 0.94) return null;
    Vec3 stand = deckAnchor(ship);
    Vec3 position = ship.logicalPose().transformPosition(stand);
    if (position.y < level.getMinBuildHeight() + 8
        || position.y > level.getMaxBuildHeight() - 3
        || !level.getWorldBorder().isWithinBounds(BlockPos.containing(position))
        || !level.noCollision(
            new AABB(
                position.x - 0.3,
                position.y + 0.25,
                position.z - 0.3,
                position.x + 0.3,
                position.y + 1.8,
                position.z + 0.3))) return null;
    return new Deck(ship.getUniqueId(), position, new Vector3d(stand.x, stand.y, stand.z));
  }

  private record Deck(UUID ship, Vec3 position, Vector3d local) {}
}
