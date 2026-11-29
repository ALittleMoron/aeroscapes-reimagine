package dev.aeroscapes.worldgen;

import com.mojang.serialization.DataResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class VillageStartingSpawn {
  record Site(BlockPos landing, @Nullable BlockPos bonusChest, ResourceLocation structure) {}

  private static final ResourceLocation LAND_SET =
      ResourceLocation.withDefaultNamespace("villages");
  private static final ResourceLocation COLONY_SET =
      ResourceLocation.fromNamespaceAndPath("minecolonies", "empty_colony");
  private static final ResourceLocation SPRUCE_COLONY =
      ResourceLocation.fromNamespaceAndPath("minecolonies", "medieval_spruce_colony");
  private static final ResourceLocation TOWN_HALL =
      ResourceLocation.fromNamespaceAndPath("minecolonies", "blockhuttownhall");
  // Town Hall block offset in MineColonies 1.1.1403's medieval spruce root.
  private static final BlockPos SPRUCE_HALL_OFFSET = new BlockPos(9, 2, 13);
  private static final int MAX_VILLAGE_START_PROBES = 160;
  private static final int MAX_COLONY_START_PROBES = 240;
  private static final int MAX_FULL_PROBES = 8;
  private static final int PLAZA_SEARCH_RADIUS = 12;
  private static final int HALL_SEARCH_RADIUS = 6;
  private static final int[] FLOOR_OFFSETS = {0, 1, -1, 2, -2, 3, -3};

  private VillageStartingSpawn() {}

  static DataResult<Site> find(ServerLevel level, BlockPos origin, StartingLocation location) {
    boolean colony = location == StartingLocation.RUINED_COLONY;
    var options = level.getServer().getWorldData().worldGenOptions();
    if (!options.generateStructures()) {
      return DataResult.error(() -> "Generate Structures is disabled");
    }
    var state = level.getChunkSource().getGeneratorState();
    ResourceLocation setId = colony ? COLONY_SET : LAND_SET;
    var holder =
        state.possibleStructureSets().stream()
            .filter(candidate -> candidate.is(setId))
            .findFirst()
            .orElse(null);
    if (holder == null) {
      return DataResult.error(() -> "no active settlement placement for " + setId);
    }
    var set = holder.value();
    if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
      return DataResult.error(() -> setId + " does not use random-spread placement");
    }
    boolean bonusChest = options.generateBonusChest();
    int radius = colony ? 24_576 : 8_192;
    int maxStarts = colony ? MAX_COLONY_START_PROBES : MAX_VILLAGE_START_PROBES;
    int starts = 0;
    int full = 0;
    for (ChunkPos candidate : candidates(state.getLevelSeed(), spread, origin, radius)) {
      if (starts == maxStarts || full == MAX_FULL_PROBES) break;
      if (!spread.isStructureChunk(state, candidate.x, candidate.z)) continue;
      starts++;
      var chunk = level.getChunk(candidate.x, candidate.z, ChunkStatus.STRUCTURE_STARTS);
      for (var entry : set.structures()) {
        var start = chunk.getStartForStructure(entry.structure().value());
        if (start == null
            || !start.isValid()
            || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece root)) continue;
        full++;
        ResourceLocation structure = entry.structure().unwrapKey().orElseThrow().location();
        Site site =
            colony
                ? ruinedColony(level, root, structure, bonusChest)
                : plaza(level, root, structure, bonusChest);
        if (site != null) return DataResult.success(site);
        break; // Native random-spread generation selects one start from this set.
      }
    }
    String failure =
        "no safe settlement landing in "
            + setId
            + " within "
            + radius
            + " blocks ("
            + starts
            + " native start probes, "
            + full
            + " landing probes)";
    return DataResult.error(() -> failure);
  }

  private static List<ChunkPos> candidates(
      long seed, RandomSpreadStructurePlacement placement, BlockPos origin, int radius) {
    int spacing = placement.spacing();
    int minX = Math.floorDiv((origin.getX() - radius) >> 4, spacing);
    int minZ = Math.floorDiv((origin.getZ() - radius) >> 4, spacing);
    int maxX = Math.floorDiv((origin.getX() + radius) >> 4, spacing);
    int maxZ = Math.floorDiv((origin.getZ() + radius) >> 4, spacing);
    List<ChunkPos> result = new ArrayList<>();
    for (int x = minX; x <= maxX; x++) {
      for (int z = minZ; z <= maxZ; z++) {
        ChunkPos chunk = placement.getPotentialStructureChunk(seed, x * spacing, z * spacing);
        if (distanceSquared(chunk, origin) <= (long) radius * radius) result.add(chunk);
      }
    }
    result.sort(
        Comparator.<ChunkPos>comparingLong(chunk -> distanceSquared(chunk, origin))
            .thenComparingInt(chunk -> chunk.x)
            .thenComparingInt(chunk -> chunk.z));
    return result;
  }

  private static long distanceSquared(ChunkPos chunk, BlockPos origin) {
    long dx = (long) chunk.getMiddleBlockX() - origin.getX();
    long dz = (long) chunk.getMiddleBlockZ() - origin.getZ();
    return dx * dx + dz * dz;
  }

  private static Site plaza(
      ServerLevel level,
      PoolElementStructurePiece root,
      ResourceLocation structure,
      boolean bonusChest) {
    var bounds = root.getBoundingBox();
    int floorY = bounds.minY() + root.getGroundLevelDelta();
    return findLanding(
        level, root, structure, bounds.getCenter().atY(floorY), PLAZA_SEARCH_RADIUS, 4, bonusChest);
  }

  private static Site ruinedColony(
      ServerLevel level,
      PoolElementStructurePiece root,
      ResourceLocation structure,
      boolean bonusChest) {
    if (!SPRUCE_COLONY.equals(structure)) return null;
    var settings = new StructurePlaceSettings().setRotation(root.getRotation());
    var hall =
        StructureTemplate.calculateRelativePosition(settings, SPRUCE_HALL_OFFSET)
            .offset(root.getPosition());
    level.getChunk(hall.getX() >> 4, hall.getZ() >> 4);
    var block = level.getBlockState(hall).getBlock();
    var entity = level.getBlockEntity(hall);
    if (!TOWN_HALL.equals(BuiltInRegistries.BLOCK.getKey(block))
        || entity == null
        || entity.saveWithoutMetadata(level.registryAccess()).getInt("colony") != 0) return null;
    var landing = findLanding(level, root, structure, hall, HALL_SEARCH_RADIUS, 2, bonusChest);
    return landing != null
            && ColonyClaimSafety.canFound(level, hall, ColonyClaimSafety.foundingRadius())
        ? landing
        : null;
  }

  private static Site findLanding(
      ServerLevel level,
      PoolElementStructurePiece root,
      ResourceLocation structure,
      BlockPos origin,
      int radius,
      int standingNeighbors,
      boolean bonusChest) {
    var bounds = root.getBoundingBox();
    // Leave two walkable exits after placing the chest on one of the adjacent tiles.
    int requiredNeighbors = bonusChest ? Math.max(3, standingNeighbors) : standingNeighbors;
    for (int offset : FLOOR_OFFSETS) {
      BlockPos center = origin.offset(0, offset, 0);
      for (BlockPos candidate :
          BlockPos.spiralAround(center, radius, Direction.EAST, Direction.SOUTH)) {
        if (candidate.getX() < bounds.minX()
            || candidate.getX() > bounds.maxX()
            || candidate.getZ() < bounds.minZ()
            || candidate.getZ() > bounds.maxZ()
            || !walkableLanding(level, candidate, requiredNeighbors)) continue;
        BlockPos chest = bonusChest ? adjacentChest(level, candidate) : null;
        if (!bonusChest || chest != null) return new Site(candidate.immutable(), chest, structure);
      }
    }
    return null;
  }

  private static boolean walkableLanding(ServerLevel level, BlockPos feet, int requiredNeighbors) {
    if (!safeStanding(level, feet)) return false;
    int neighbors = 0;
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      if (safeStanding(level, feet.relative(direction))) neighbors++;
    }
    return neighbors >= requiredNeighbors;
  }

  private static boolean safeStanding(ServerLevel level, BlockPos feet) {
    return safeStanding(level, feet, EntityType.PLAYER.getDimensions());
  }

  static boolean safeStanding(ServerLevel level, BlockPos feet, EntityDimensions dimensions) {
    if (feet.getY() < 50
        || level.isOutsideBuildHeight(feet.above())
        || !level.getWorldBorder().isWithinBounds(feet)) return false;
    BlockPos support = feet.below();
    // The structure start exists at STRUCTURE_STARTS; the actual landing needs placed blocks.
    level.getChunk(feet.getX() >> 4, feet.getZ() >> 4);
    BlockState floor = level.getBlockState(support);
    return dryAndSafe(floor)
        && dryAndSafe(level.getBlockState(feet))
        && dryAndSafe(level.getBlockState(feet.above()))
        && Block.isFaceFull(floor.getCollisionShape(level, support), Direction.UP)
        && level.noBlockCollision(
            null, dimensions.makeBoundingBox(Vec3.ZERO).move(feet.getBottomCenter()));
  }

  private static boolean dryAndSafe(BlockState state) {
    return state.getFluidState().isEmpty()
        && !state.is(BlockTags.FIRE)
        && !state.is(BlockTags.CAMPFIRES)
        && !state.is(Blocks.POWDER_SNOW)
        && !state.is(Blocks.MAGMA_BLOCK)
        && !state.is(Blocks.CACTUS)
        && !state.is(Blocks.SWEET_BERRY_BUSH)
        && !state.is(Blocks.WITHER_ROSE);
  }

  private static BlockPos adjacentChest(ServerLevel level, BlockPos feet) {
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      BlockPos chest = feet.relative(direction);
      if (level.isEmptyBlock(chest) && safeStanding(level, chest)) return chest;
    }
    return null;
  }

  static boolean placeBonusChest(ServerLevel level, BlockPos chest) {
    if (!level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS))
      return false;
    RandomizableContainer.setBlockEntityLootTable(
        level, level.getRandom(), chest, BuiltInLootTables.SPAWN_BONUS_CHEST);
    return true;
  }
}
