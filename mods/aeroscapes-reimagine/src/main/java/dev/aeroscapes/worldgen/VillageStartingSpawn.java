package dev.aeroscapes.worldgen;

import com.mojang.serialization.DataResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

final class VillageStartingSpawn {
  record Site(BlockPos landing, @Nullable BlockPos bonusChest, ResourceLocation structure) {}

  private static final ResourceLocation LAND_SET =
      ResourceLocation.withDefaultNamespace("villages");
  private static final ResourceLocation SKY_SET =
      ResourceLocation.fromNamespaceAndPath("skyvillages", "skyvillage");
  private static final int MAX_LAND_START_PROBES = 160;
  private static final int MAX_SKY_START_PROBES = 48;
  private static final int MAX_FULL_VILLAGE_PROBES = 8;
  private static final int PLAZA_SEARCH_RADIUS = 12;
  // The pinned 15x40x15 Sky Villages fountain has its walkable plaza at template Y26.
  private static final int SKY_FOUNTAIN_FEET = 26;
  private static final int[] LAND_FLOOR_OFFSETS = {0, 1, -1, 2, -2, 3, -3};

  private VillageStartingSpawn() {}

  static DataResult<Site> find(ServerLevel level, BlockPos origin, StartingLocation location) {
    boolean sky = location == StartingLocation.SKY_VILLAGE;
    var options = level.getServer().getWorldData().worldGenOptions();
    if (!options.generateStructures()) {
      return DataResult.error(() -> "Generate Structures is disabled");
    }
    var state = level.getChunkSource().getGeneratorState();
    ResourceLocation setId = sky ? SKY_SET : LAND_SET;
    var holder =
        state.possibleStructureSets().stream()
            .filter(candidate -> candidate.is(setId))
            .findFirst()
            .orElse(null);
    if (holder == null) {
      return DataResult.error(() -> "no active village placement for " + setId);
    }
    var set = holder.value();
    if (!(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
      return DataResult.error(() -> setId + " does not use random-spread placement");
    }
    boolean bonusChest = options.generateBonusChest();
    int radius = sky ? 24_576 : 8_192;
    int maxStarts = sky ? MAX_SKY_START_PROBES : MAX_LAND_START_PROBES;
    int starts = 0;
    int full = 0;
    for (ChunkPos candidate : candidates(state.getLevelSeed(), spread, origin, radius)) {
      if (starts == maxStarts || full == MAX_FULL_VILLAGE_PROBES) break;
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
        Site site = plaza(level, root, structure, sky, bonusChest);
        if (site != null) return DataResult.success(site);
        break; // Native random-spread generation selects one start from this set.
      }
    }
    String failure =
        "no safe plaza in "
            + setId
            + " plaza within "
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
      boolean sky,
      boolean bonusChest) {
    var bounds = root.getBoundingBox();
    int floorY = bounds.minY() + (sky ? SKY_FOUNTAIN_FEET : root.getGroundLevelDelta());
    int[] offsets = sky ? new int[] {0} : LAND_FLOOR_OFFSETS;
    for (int offset : offsets) {
      BlockPos center = bounds.getCenter().atY(floorY + offset);
      for (BlockPos candidate :
          BlockPos.spiralAround(center, PLAZA_SEARCH_RADIUS, Direction.EAST, Direction.SOUTH)) {
        if (candidate.getX() < bounds.minX()
            || candidate.getX() > bounds.maxX()
            || candidate.getZ() < bounds.minZ()
            || candidate.getZ() > bounds.maxZ()
            || !walkablePlaza(level, candidate)) continue;
        BlockPos chest = bonusChest ? adjacentChest(level, candidate) : null;
        if (!bonusChest || chest != null) return new Site(candidate.immutable(), chest, structure);
      }
    }
    return null;
  }

  private static boolean walkablePlaza(ServerLevel level, BlockPos feet) {
    if (!safeStanding(level, feet)) return false;
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      if (!safeStanding(level, feet.relative(direction))) return false;
    }
    return true;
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
      if (level.isEmptyBlock(chest)) return chest;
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
