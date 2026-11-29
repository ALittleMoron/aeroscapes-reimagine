package dev.aeroscapes.regression;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.worldgen.AeroscapesReimagine;
import dev.aeroscapes.worldgen.ColonyClaimSafety;
import dev.aeroscapes.worldgen.IslandTerrain;
import dev.aeroscapes.worldgen.StartingLocation;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.PlayerRespawnLogic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Exercises the initial-spawn event and the reported fresh-chunk placement sites. */
final class StartingIslandRegression {
  private StartingIslandRegression() {}

  static void register() {
    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, StartingIslandRegression::initialize);
  }

  private static void initialize(LevelEvent.CreateSpawnPosition event) {
    String mode = System.getProperty("aeroscapes.regression.startingIsland", "");
    var level = (ServerLevel) event.getLevel();
    StartingLocation choice =
        switch (mode) {
          case "docked_ship" -> StartingLocation.DOCKED_SHIP;
          case "free_ship" -> StartingLocation.FREE_SHIP;
          case "mountain" -> StartingLocation.MOUNTAIN_ISLAND;
          case "low" -> StartingLocation.LOW_ISLAND;
          case "land_village", "land_village_fallback" -> StartingLocation.LAND_VILLAGE;
          case "ruined_colony", "ruined_colony_fallback" -> StartingLocation.RUINED_COLONY;
          default -> null;
        };
    if (choice != null) {
      require(
          StartingLocation.selected(level.getGameRules()) == StartingLocation.ORDINARY_ISLAND,
          "Ordinary starting island must be the default");
      choice.select(level.getGameRules());
    } else if ("large".equals(mode)) {
      var rule = level.getGameRules().getRule(AeroscapesReimagine.LARGE_STARTING_ISLAND);
      require(!rule.get(), "Large starting island must default to off");
      rule.set(true, null);
    }
  }

  static void verify(ServerLevel level, String mode) {
    switch (mode) {
      case "docked_ship", "free_ship", "docked_ship_reload", "free_ship_reload" -> {
        StarterShipRegression.verify(level, mode.startsWith("docked"), mode.endsWith("_reload"));
        return;
      }
      default -> {}
    }
    BlockPos spawn = level.getSharedSpawnPos();
    if ("land_village".equals(mode) || "ruined_colony".equals(mode)) {
      verifySettlement(level, spawn, "ruined_colony".equals(mode));
      LogUtils.getLogger()
          .info(
              "Starting settlement regression passed: mode={} seed={} spawn={}",
              mode,
              level.getSeed(),
              spawn);
      return;
    }
    require(
        spawn.getY() >= 50
            && spawn.equals(
                PlayerRespawnLogic.getOverworldRespawnPos(level, spawn.getX(), spawn.getZ())),
        "Stored world spawn must be a real native respawn column: " + spawn);
    if (mode.endsWith("_fallback")) {
      require(
          !level.getServer().getWorldData().worldGenOptions().generateStructures(),
          "Disable Generate Structures for the settlement fallback fixture");
      require(
          StartingLocation.selected(level.getGameRules())
              == (mode.startsWith("land_")
                  ? StartingLocation.LAND_VILLAGE
                  : StartingLocation.RUINED_COLONY),
          "Keep the requested server choice when its structure is unavailable");
    }
    if ("marine".equals(mode)) MarineBasinRegression.verifyGalleon(level);
    if ("low".equals(mode)) {
      require(
          StartingLocation.selected(level.getGameRules()) == StartingLocation.LOW_ISLAND,
          "Low island setting was lost during world creation");
      require(spawn.getY() <= 112, "The low island landed above Y112: " + spawn);
    }
    if ("ordinary".equals(mode)) {
      require(
          StartingLocation.selected(level.getGameRules()) == StartingLocation.ORDINARY_ISLAND,
          "Ordinary starting island must be the default");
    }
    if ("large".equals(mode) || "mountain".equals(mode)) {
      require(
          StartingLocation.selected(level.getGameRules()) == StartingLocation.MOUNTAIN_ISLAND,
          "Large island setting was lost during world creation");
      var terrain = IslandTerrain.from(level.getChunkSource().randomState());
      if (terrain == null) throw new IllegalStateException("Expected owned island terrain");
      var island = terrain.layout().largeIsland(spawn.getX(), spawn.getZ());
      require(
          island != null
              && island.peakHeight() >= 48
              && island.radius(spawn.getX(), spawn.getZ()) < 1,
          "Spawn must be on a natural large island with a mountain: " + spawn);
    }
    if ("shore".equals(mode) || "shoreBaseline".equals(mode)) {
      require(level.getSeed() == 66065L, "Use the reported coastal structure seed");
      boolean baseline = "shoreBaseline".equals(mode);
      var galleon = start(level, -28, -21, "supplementaries:galleon");
      var ruins = start(level, -26, -22, "galosphere:forgotten_ruins");
      boolean clippedShip = galleon != null && galleon.isValid();
      var ruinRoot =
          ruins != null && ruins.isValid() ? ruins.getPieces().getFirst().getBoundingBox() : null;
      boolean hangingRuins =
          ruinRoot != null
              && ruinRoot.minX() == -426
              && ruinRoot.minY() == 172
              && ruinRoot.minZ() == -362;
      require(clippedShip == baseline, "Unexpected galleon start at the reported dry hillside");
      require(hangingRuins == baseline, "Unexpected ruin start at the reported cliff height");
      if (!baseline && ruinRoot != null) {
        require(
            hasStandingSpace(level, ruins), "Relocated ruins have no open ground at their root");
      }
    }
    LogUtils.getLogger()
        .info(
            "Starting island regression passed: mode={} seed={} spawn={}",
            mode,
            level.getSeed(),
            spawn);
  }

  private static void verifySettlement(ServerLevel level, BlockPos spawn, boolean colony) {
    var choice = colony ? StartingLocation.RUINED_COLONY : StartingLocation.LAND_VILLAGE;
    require(
        StartingLocation.selected(level.getGameRules()) == choice,
        "Village selection did not survive world creation or reload");
    var setId =
        colony
            ? ResourceLocation.parse("minecolonies:empty_colony")
            : ResourceLocation.withDefaultNamespace("villages");
    var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(setId);
    require(set != null, "Village structure set is missing: " + setId);
    var structures = set.structures().stream().map(entry -> entry.structure().value()).toList();
    var roots =
        level.structureManager().startsForStructure(new ChunkPos(spawn), structures::contains);
    require(
        roots.stream()
            .anyMatch(
                start -> {
                  var root = start.getPieces().getFirst().getBoundingBox();
                  return spawn.getX() >= root.minX()
                      && spawn.getX() <= root.maxX()
                      && spawn.getZ() >= root.minZ()
                      && spawn.getZ() <= root.maxZ();
                }),
        "Settlement spawn must be within a naturally placed root: " + spawn);
    if (colony)
      require(nearClaimableTownHall(level, spawn), "Expected a claimable Town Hall by the spawn");

    var player =
        new ServerPlayer(
            level.getServer(),
            level,
            new GameProfile(
                UUID.fromString("f1d40589-2e69-4d3a-a5da-8871ef03c9f9"), "StartingVillage"),
            ClientInformation.createDefault());
    require(
        player.blockPosition().equals(spawn),
        "Vanilla player construction did not use the safe village landing");
    require(
        new DimensionTransition(level, player, DimensionTransition.DO_NOTHING)
            .pos()
            .equals(spawn.getBottomCenter()),
        "Shared death respawn did not use the village landing");
    if (level.getServer().getWorldData().worldGenOptions().generateBonusChest()) {
      require(
          hasAdjacentBonusChest(level, spawn),
          "Expected a reachable vanilla bonus chest beside the village landing");
    }
  }

  private static boolean nearClaimableTownHall(ServerLevel level, BlockPos spawn) {
    var hall = ResourceLocation.parse("minecolonies:blockhuttownhall");
    for (BlockPos pos : BlockPos.betweenClosed(spawn.offset(-6, -3, -6), spawn.offset(6, 3, 6))) {
      if (!hall.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock())))
        continue;
      var entity = level.getBlockEntity(pos);
      if (entity != null
          && entity.saveWithoutMetadata(level.registryAccess()).getInt("colony") == 0
          && ColonyClaimSafety.canFound(level, pos, ColonyClaimSafety.foundingRadius()))
        return true;
    }
    return false;
  }

  private static boolean hasAdjacentBonusChest(ServerLevel level, BlockPos spawn) {
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      if (level.getBlockEntity(spawn.relative(direction)) instanceof ChestBlockEntity chest
          && BuiltInLootTables.SPAWN_BONUS_CHEST.equals(chest.getLootTable())) return true;
    }
    return false;
  }

  private static boolean hasStandingSpace(ServerLevel level, StructureStart start) {
    var bounds = start.getPieces().getFirst().getBoundingBox();
    for (BlockPos feet :
        BlockPos.betweenClosed(
            bounds.minX(),
            bounds.minY() + 1,
            bounds.minZ(),
            bounds.maxX(),
            bounds.maxY() - 1,
            bounds.maxZ())) {
      if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir())
        continue;
      BlockPos floor = feet.below();
      if (Block.isFaceFull(
          level.getBlockState(floor).getCollisionShape(level, floor), Direction.UP)) return true;
    }
    return false;
  }

  private static StructureStart start(ServerLevel level, int x, int z, String id) {
    var structure =
        level
            .registryAccess()
            .registryOrThrow(Registries.STRUCTURE)
            .get(ResourceLocation.parse(id));
    if (structure == null) throw new IllegalStateException("Missing structure " + id);
    ChunkAccess chunk = level.getChunk(x, z);
    return chunk.getStartForStructure(structure);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
