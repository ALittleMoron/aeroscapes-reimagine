package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

final class NetherDiscoveryRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final String LUMINOUS = "luminous_nether:";
  private static final Map<String, List<String>> LUMINOUS_SITES =
      Map.of(
          LUMINOUS + "ash_forest",
          List.of("ashvases", "graveyard"),
          LUMINOUS + "fungal_plains",
          List.of(
              "fungalvases", "fungal_base", "fungal_pedestal", "fungal_portal", "fungal_shrine"),
          "minecraft:nether_wastes",
          List.of("nether_vases", "piglin_bank"),
          "minecraft:soul_sand_valley",
          List.of("soul_vases"));
  private static final Map<String, String> VASES =
      Map.of(
          LUMINOUS + "ash_forest",
          LUMINOUS + "ghostly_loot_vase",
          LUMINOUS + "fungal_plains",
          LUMINOUS + "mushlin_loot_vase",
          "minecraft:nether_wastes",
          LUMINOUS + "nether_loot_vase",
          "minecraft:soul_sand_valley",
          LUMINOUS + "soul_loot_vase");
  private static final List<String> TAVERNS =
      List.of(
          "skeleton_camp_crimson",
          "skeleton_camp_warped",
          "skeleton_camp_waste",
          "skeleton_camp_soul",
          "piglin_camp",
          "nether_skeleton_tower_crimson",
          "nether_skeleton_tower_warped",
          "nether_skeleton_tower_waste",
          "nether_skeleton_tower_soul",
          "nether_port",
          "nether_keep",
          "hamlet",
          "piglin_outstation",
          "piglin_donjon");
  private static final List<String> BETTER_NETHER =
      List.of(
          "altars",
          "gardens",
          "ghast_hive",
          "jungle_temples",
          "mega_lava_lake",
          "nether_city",
          "pillars",
          "portals",
          "pyramid",
          "respawn_points",
          "spawn_altar_ladder");
  private static final Set<String> CORE_SITES =
      Set.of("minecraft:fortress", "minecraft:bastion_remnant", "nova_structures:piglin_camp");
  private static final int MAX_CHUNKS_PER_VASE = 30;

  private NetherDiscoveryRegression() {}

  static void verify(ServerLevel level) {
    verifyBetterNetherCityTemplates(level);
    var generator = level.getChunkSource().getGenerator();
    var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var roster = new ArrayList<>(CORE_SITES);
    roster.addAll(TAVERNS.stream().map(path -> "nova_structures:" + path).toList());
    roster.addAll(BETTER_NETHER.stream().map(path -> "betternether:" + path).toList());
    var placed = new LinkedHashMap<String, StructureStart>();
    var unseen = new ArrayList<String>();
    var possible = generator.getBiomeSource().possibleBiomes();
    var habitatsWithSites = new HashSet<ResourceLocation>();

    for (var name : new LinkedHashSet<>(roster)) {
      var key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.parse(name));
      var holder = structures.getHolderOrThrow(key);
      var eligible =
          possible.stream()
              .filter(holder.value().biomes()::contains)
              .map(biome -> biome.unwrapKey().orElseThrow().location())
              .sorted()
              .toList();
      require(!eligible.isEmpty(), "No Nether biome selects " + name);
      habitatsWithSites.addAll(eligible);
      var located =
          generator.findNearestMapStructure(
              level, HolderSet.direct(holder), BlockPos.ZERO, 12, false);
      if (located == null) {
        unseen.add(name);
        LOGGER.info("Nether site {} has eligible biomes={}, outside locate sample", name, eligible);
        continue;
      }
      var chunk = new ChunkPos(located.getFirst());
      var start =
          level
              .getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS)
              .getStartForStructure(holder.value());
      if (start == null || !start.isValid()) {
        unseen.add(name);
        LOGGER.info(
            "Nether site {} has eligible biomes={}, locate position {} has no live start",
            name,
            eligible,
            located.getFirst());
        continue;
      }
      placed.put(name, start);
      LOGGER.info(
          "Nether site {} has eligible biomes={}, located={}, pieces={}, bounds={}",
          name,
          eligible,
          located.getFirst(),
          start.getPieces().size(),
          start.getBoundingBox());
    }
    for (var site : CORE_SITES) require(placed.containsKey(site), "No naturally located " + site);
    require(placed.size() >= 12, "Too few distinct Nether site types in locate sample");
    verifyLarge(level, placed.get("minecraft:fortress"), true);
    verifyLarge(level, placed.get("minecraft:bastion_remnant"), false);
    verifyPiglinCamp(level, placed.get("nova_structures:piglin_camp"));
    auditPlacedFeatures(level);
    int observedVases = 0;
    for (var group : VASES.entrySet()) {
      if (verifyNaturalVase(level, group.getKey(), group.getValue())) observedVases++;
      habitatsWithSites.add(ResourceLocation.parse(group.getKey()));
    }
    require(observedVases > 0, "No native vase family appeared in the generated sample");
    var noSite =
        possible.stream()
            .map(biome -> biome.unwrapKey().orElseThrow().location())
            .filter(biome -> !habitatsWithSites.contains(biome))
            .sorted()
            .toList();
    LOGGER.info(
        "Nether discovery distribution: {} site families located; outside sample={}; habitats"
            + " without an assigned site={}",
        placed.size(),
        unseen,
        noSite);
    LOGGER.info("Nether discovery regression passed: seed={}", level.getSeed());
  }

  private static void verifyBetterNetherCityTemplates(ServerLevel level) {
    var chairsByTemplate =
        Map.of(
            "city_building_05", 4,
            "city_building_06", 6,
            "city_building_07", 1,
            "city_building_10", 1,
            "city_library_03", 8);
    try {
      var bclib = Class.forName("org.betterx.bclib.api.v2.levelgen.structures.StructureNBT");
      var nativeReader = bclib.getDeclaredMethod("readStructureFromJar", ResourceLocation.class);
      nativeReader.setAccessible(true);
      int removed = 0;
      for (var entry : chairsByTemplate.entrySet()) {
        String path = "city/" + entry.getKey();
        var id = ResourceLocation.fromNamespaceAndPath("betternether", path);
        var source =
            ResourceLocation.fromNamespaceAndPath("betternether", "structure/" + path + ".nbt");
        CompoundTag original;
        try (var input = level.getServer().getResourceManager().open(source)) {
          original = NbtIo.readCompressed(input, NbtAccounter.unlimitedHeap());
        }
        var originalEntities = original.getList("entities", Tag.TAG_COMPOUND);
        long oldChairs =
            originalEntities.stream()
                .filter(
                    entity ->
                        ((CompoundTag) entity)
                            .getCompound("nbt")
                            .getString("id")
                            .equals("betternether:chair"))
                .count();
        require(oldChairs == entry.getValue(), "Unexpected original seat count for " + id);
        removed += entry.getValue();
        var loaded = (StructureTemplate) nativeReader.invoke(null, id);
        var repaired = loaded.save(new CompoundTag());
        require(
            repaired.getList("blocks", Tag.TAG_COMPOUND).size()
                == original.getList("blocks", Tag.TAG_COMPOUND).size(),
            "BCLib retains all BetterNether furniture blocks in " + id);
        var entities = repaired.getList("entities", Tag.TAG_COMPOUND);
        require(
            entities.size() == originalEntities.size() - oldChairs,
            "BCLib removes only obsolete seat entities in " + id);
        for (var entity : entities) {
          var info = (CompoundTag) entity;
          require(
              info.getCompound("nbt").getString("id").equals("minecraft:item_frame"),
              "The only retained city entity is the native bowl frame");
          verifyPlacedBowlFrame(level, info);
        }
      }
      LOGGER.info(
          "BetterNether city templates retain the bowl frame and remove {} obsolete seats",
          removed);
    } catch (ReflectiveOperationException | IOException failure) {
      throw new IllegalStateException("Could not inspect BetterNether city templates", failure);
    }
  }

  private static void verifyPlacedBowlFrame(ServerLevel level, CompoundTag info)
      throws ReflectiveOperationException {
    var create =
        StructureTemplate.class.getDeclaredMethod(
            "createEntityIgnoreException", ServerLevelAccessor.class, CompoundTag.class);
    create.setAccessible(true);
    var localPosition = info.getList("pos", Tag.TAG_DOUBLE);
    var localBlock = info.getList("blockPos", Tag.TAG_INT);
    var point =
        new Vec3(
            localPosition.getDouble(0), localPosition.getDouble(1), localPosition.getDouble(2));
    var block = new BlockPos(localBlock.getInt(0), localBlock.getInt(1), localBlock.getInt(2));
    var origin = new BlockPos(-193, 80, 251);
    for (Mirror mirror : Mirror.values()) {
      for (Rotation rotation : Rotation.values()) {
        var settings = new StructurePlaceSettings().setMirror(mirror).setRotation(rotation);
        var expected = StructureTemplate.calculateRelativePosition(settings, block).offset(origin);
        var transformed =
            StructureTemplate.transformedVec3d(settings, point).add(Vec3.atLowerCornerOf(origin));
        var position = new ListTag();
        position.addAll(
            List.of(
                DoubleTag.valueOf(transformed.x),
                DoubleTag.valueOf(transformed.y),
                DoubleTag.valueOf(transformed.z)));
        var data = info.getCompound("nbt").copy();
        data.put("Pos", position);
        data.remove("UUID");
        var placed = (Optional<?>) create.invoke(null, level, data);
        require(
            placed.orElse(null) instanceof ItemFrame frame
                && frame.getPos().equals(expected)
                && frame.getDirection() == Direction.UP
                && frame.getItem().is(Items.BOWL),
            "Bowl frame keeps its transformed attachment and contents for "
                + mirror
                + "/"
                + rotation);
        require(
            data.getInt("TileX") == expected.getX()
                && data.getInt("TileY") == expected.getY()
                && data.getInt("TileZ") == expected.getZ(),
            "Native entity load receives transformed attachment coordinates");
      }
    }
  }

  private static void verifyLarge(ServerLevel level, StructureStart start, boolean fortress) {
    require(start.getPieces().size() > 8, "Large sites retain generated wings and rooms");
    var loot = new HashSet<ResourceKey<LootTable>>();
    int spawners = 0;
    int wart = 0;
    var bounds = start.getBoundingBox();
    for (var piece : start.getPieces()) {
      var chunkPos = new ChunkPos(piece.getBoundingBox().getCenter());
      var fullChunk = level.getChunk(chunkPos.x, chunkPos.z);
      for (var position : fullChunk.getBlockEntitiesPos()) {
        if (!bounds.isInside(position)) continue;
        if (fullChunk.getBlockEntity(position) instanceof RandomizableContainerBlockEntity container
            && container.getLootTable() != null) {
          loot.add(container.getLootTable());
        }
        if (fullChunk.getBlockState(position).is(Blocks.SPAWNER)) spawners++;
      }
      if (fortress) {
        var box = piece.getBoundingBox();
        for (var position :
            BlockPos.betweenClosed(
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
          if (new ChunkPos(position).equals(chunkPos)
              && fullChunk.getBlockState(position).is(Blocks.NETHER_WART)) wart++;
        }
      }
      if (!loot.isEmpty() && (!fortress || (spawners > 0 && wart > 0))) break;
    }
    require(!loot.isEmpty(), "Naturally generated large site has a container with a loot table");
    if (fortress)
      require(spawners > 0 && wart > 0, "Fortress retains spawners and reachable Nether wart");
    require(
        loot.stream()
            .noneMatch(
                key ->
                    level.getServer().reloadableRegistries().getLootTable(key) == LootTable.EMPTY),
        "Large site loot resolves");
    LOGGER.info(
        "Nether large site {}: loot={} spawners={} wart={}",
        start.getChunkPos(),
        loot,
        spawners,
        wart);
  }

  private static void verifyPiglinCamp(ServerLevel level, StructureStart start) {
    var bounds = start.getBoundingBox();
    int maxY = Math.min(bounds.maxY() + 2, 126);
    var minimum = new BlockPos(bounds.minX() - 1, Math.max(10, bounds.minY()), bounds.minZ() - 1);
    var maximum = new BlockPos(bounds.maxX() + 1, maxY - 1, bounds.maxZ() + 1);
    BlockPos footpath = null;
    BlockPos chest = null;
    for (var position : BlockPos.betweenClosed(minimum, maximum)) {
      if (footpath == null && walkable(level, position) && !bounds.isInside(position)) {
        footpath = position.immutable();
      }
      if (chest == null
          && level.getBlockEntity(position) instanceof RandomizableContainerBlockEntity container
          && container.getLootTable() != null
          && container.getLootTable().location().getPath().contains("piglin_camp")) {
        chest = position.immutable();
      }
      if (footpath != null && chest != null) break;
    }
    require(
        footpath != null && chest != null,
        "Natural piglin camp provides walkable approach and a loot container");
    LOGGER.info("Nether piglin camp: approach={} loot={}", footpath, chest);
  }

  private static boolean walkable(ServerLevel level, BlockPos position) {
    return level.getBlockState(position).isAir()
        && level.getBlockState(position.above()).isAir()
        && level.getBlockState(position.below()).isSolidRender(level, position.below());
  }

  private static void auditPlacedFeatures(ServerLevel level) {
    var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
    LUMINOUS_SITES.forEach(
        (biomeName, required) -> {
          var key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biomeName));
          var biome = biomes.getHolderOrThrow(key).value();
          var features =
              biome.getGenerationSettings().features().stream()
                  .flatMap(HolderSet::stream)
                  .flatMap(holder -> holder.unwrapKey().stream())
                  .map(resource -> resource.location().toString())
                  .collect(java.util.stream.Collectors.toSet());
          var missing =
              required.stream()
                  .map(path -> LUMINOUS + path)
                  .filter(path -> !features.contains(path))
                  .toList();
          require(
              missing.isEmpty(),
              "Missing native discovery features in " + biomeName + ": " + missing);
          LOGGER.info("Nether native discoveries in {}: {}", biomeName, required);
        });
  }

  private static boolean verifyNaturalVase(ServerLevel level, String biomeName, String vaseName) {
    var key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biomeName));
    var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(vaseName)).orElseThrow();
    var source = level.getChunkSource().getGenerator().getBiomeSource();
    var sampler = level.getChunkSource().randomState().sampler();
    var candidates = new ArrayList<ChunkPos>();
    collect:
    for (int radius = 0; radius <= 8192; radius += 128) {
      for (int x = -radius; x <= radius; x += 128) {
        for (int z = -radius; z <= radius; z += 128) {
          if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
          for (int y : new int[] {32, 52, 72, 96}) {
            if (!source.getNoiseBiome((x + 8) >> 2, y >> 2, (z + 8) >> 2, sampler).is(key))
              continue;
            candidates.add(new ChunkPos(new BlockPos(x + 8, y, z + 8)));
            if (candidates.size() == MAX_CHUNKS_PER_VASE) break collect;
            break;
          }
        }
      }
    }
    int generated = 0;
    for (var chunkPosition : candidates) {
      var chunk = level.getChunk(chunkPosition.x, chunkPosition.z);
      for (var position :
          BlockPos.betweenClosed(
              chunkPosition.getMinBlockX(),
              16,
              chunkPosition.getMinBlockZ(),
              chunkPosition.getMaxBlockX(),
              119,
              chunkPosition.getMaxBlockZ())) {
        if (!chunk.getBlockState(position).is(block)) continue;
        generated++;
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
          var adjacent = position.relative(direction);
          if (!new ChunkPos(adjacent).equals(chunkPosition) || !walkable(level, adjacent)) continue;
          require(
              level.getServer().reloadableRegistries().getLootTable(block.getLootTable())
                  != LootTable.EMPTY,
              "Native vase has block loot");
          LOGGER.info(
              "Nether natural {} in {}: vase={}, approach={}",
              vaseName,
              biomeName,
              position,
              adjacent);
          return true;
        }
      }
    }
    LOGGER.info(
        "Nether natural {} in {}: scanned {} chunks, {} vases, no adjacent walking space",
        vaseName,
        biomeName,
        candidates.size(),
        generated);
    return false;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
