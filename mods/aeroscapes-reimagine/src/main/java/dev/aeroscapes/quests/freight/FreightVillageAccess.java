package dev.aeroscapes.quests.freight;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.fml.ModList;

/** Certifies a short walk to a living resident in a generated public village. */
public final class FreightVillageAccess {
  private static final TagKey<Structure> VILLAGES =
      TagKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace("village"));
  private static final ResourceLocation SKY_VILLAGE =
      ResourceLocation.parse("skyvillages:skyvillage");
  private static final int MAX_WALK = 48;
  private static final int MAX_VISITED = 1536;
  private static final int MAX_RESIDENT_PROBES = 4;
  private static final int[] STEP_HEIGHTS = {0, 1, -1};

  private FreightVillageAccess() {}

  static @Nullable String namedVillage(
      ServerLevel level, BlockPos pad, @Nullable BoundingBox directVillage) {
    if (!ModList.get().isLoaded("mca")) return null;
    var arrivals = new ArrayList<Arrival>();
    for (Object village : (Iterable<?>) call(VillageApi.MANAGER, null, level)) {
      if (!(boolean) call(VillageApi.IS_VILLAGE, village)) continue;
      var box = (BoundingBox) call(VillageApi.BOUNDS, village);
      if (!intersectsWalk(box, pad)) continue;
      var name = (String) call(VillageApi.NAME, village);
      if (name.isBlank()) continue;
      for (Object member : (List<?>) call(VillageApi.RESIDENTS, village, level)) {
        if (!(member instanceof LivingEntity resident) || !resident.isAlive()) continue;
        var position = resident.blockPosition();
        int distance = pad.distManhattan(position);
        if (distance > MAX_WALK) continue;
        arrivals.add(new Arrival(name, position, distance));
      }
    }
    arrivals.sort(Comparator.comparingInt(Arrival::distance));
    int probes = 0;
    for (var arrival : arrivals) {
      boolean inVillage =
          directVillage == null
              ? inGeneratedVillage(level, arrival.position())
              : contains(directVillage, arrival.position());
      if (!inVillage) continue;
      if (hasWalk(level, pad, arrival.position())) return arrival.name();
      if (++probes == MAX_RESIDENT_PROBES) break;
    }
    return null;
  }

  private static boolean intersectsWalk(BoundingBox box, BlockPos pad) {
    return box.maxX() >= pad.getX() - MAX_WALK
        && box.minX() <= pad.getX() + MAX_WALK
        && box.maxY() >= pad.getY() - MAX_WALK
        && box.minY() <= pad.getY() + MAX_WALK
        && box.maxZ() >= pad.getZ() - MAX_WALK
        && box.minZ() <= pad.getZ() + MAX_WALK;
  }

  private static boolean contains(BoundingBox box, BlockPos pos) {
    return box.isInside(pos.getX(), pos.getY(), pos.getZ());
  }

  private static boolean inGeneratedVillage(ServerLevel level, BlockPos position) {
    var chunkPos = new ChunkPos(position);
    var chunks = level.getChunkSource();
    var chunk = chunks.getChunkNow(chunkPos.x, chunkPos.z);
    if (chunk == null) return false;
    var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
    for (var entry : chunk.getAllReferences().entrySet()) {
      var key = registry.getResourceKey(entry.getKey());
      var holder = key.flatMap(registry::getHolder).orElse(null);
      if (holder == null || !(holder.is(VILLAGES) || holder.is(SKY_VILLAGE))) continue;
      for (long reference : entry.getValue()) {
        var startPos = new ChunkPos(reference);
        var startChunk = chunks.getChunkNow(startPos.x, startPos.z);
        if (startChunk == null) continue;
        var start = startChunk.getStartForStructure(entry.getKey());
        if (start != null && start.isValid() && contains(start.getBoundingBox(), position))
          return true;
      }
    }
    return false;
  }

  private record Arrival(String name, BlockPos position, int distance) {}

  private record Step(BlockPos position, int steps, int estimatedTotal) {}

  /** A bounded affirmative check over already loaded chunks. An unknown block closes the walk. */
  public static boolean hasWalk(ServerLevel level, BlockPos from, BlockPos to) {
    if (from.distManhattan(to) > MAX_WALK || !standing(level, from) || !standing(level, to))
      return false;
    var pending = new PriorityQueue<Step>(Comparator.comparingInt(Step::estimatedTotal));
    var visited = new HashSet<BlockPos>();
    pending.add(new Step(from, 0, from.distManhattan(to)));
    while (!pending.isEmpty() && visited.size() < MAX_VISITED) {
      var step = pending.remove();
      var position = step.position();
      if (!visited.add(position)) continue;
      if (position.equals(to)) return true;
      int nextSteps = step.steps() + 1;
      for (Direction direction : Direction.Plane.HORIZONTAL) {
        var neighbor = position.relative(direction);
        for (int height : STEP_HEIGHTS) {
          var next = neighbor.above(height);
          // Each move can gain one block of height as well as a horizontal block.
          int distance =
              Math.max(
                  Math.abs(next.getY() - to.getY()),
                  Math.abs(next.getX() - to.getX()) + Math.abs(next.getZ() - to.getZ()));
          if (nextSteps + distance > MAX_WALK || visited.contains(next) || !standing(level, next))
            continue;
          if (height > 0 && !empty(level, position.above(2))
              || height < 0 && !empty(level, neighbor.above())) continue;
          pending.add(new Step(next, nextSteps, nextSteps + distance));
        }
      }
    }
    return false;
  }

  private static boolean standing(ServerLevel level, BlockPos pos) {
    var base = pos.below();
    var floor = loadedState(level, base);
    return floor != null
        && floor.getFluidState().isEmpty()
        && !floor.is(BlockTags.LEAVES)
        && !floor.is(Blocks.MAGMA_BLOCK)
        && (floor.isFaceSturdy(level, base, Direction.UP) || floor.is(Blocks.DIRT_PATH))
        && empty(level, pos)
        && empty(level, pos.above());
  }

  private static boolean empty(ServerLevel level, BlockPos pos) {
    var state = loadedState(level, pos);
    return state != null
        && state.getFluidState().isEmpty()
        && !state.is(BlockTags.FIRE)
        && !state.is(Blocks.POWDER_SNOW)
        && !state.is(Blocks.SWEET_BERRY_BUSH)
        && !state.is(Blocks.WITHER_ROSE)
        && state.getCollisionShape(level, pos).isEmpty();
  }

  private static @Nullable BlockState loadedState(ServerLevel level, BlockPos pos) {
    if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return null;
    var chunkPos = new ChunkPos(pos);
    var chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
    return chunk == null ? null : chunk.getBlockState(pos);
  }

  private static Object call(Method method, Object receiver, Object... args) {
    try {
      return method.invoke(receiver, args);
    } catch (IllegalAccessException | InvocationTargetException failure) {
      throw new IllegalStateException(
          "Cannot read MCA freight destinations through " + method, failure);
    }
  }

  private static Method method(String owner, String name, Class<?>... args) {
    try {
      return Class.forName(owner).getMethod(name, args);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException(
          "Cannot find MCA freight method " + owner + "." + name, failure);
    }
  }

  private static final class VillageApi {
    private static final String VILLAGE = "net.conczin.mca.server.world.data.Village";
    private static final Method MANAGER =
        method("net.conczin.mca.server.world.data.VillageManager", "get", ServerLevel.class);
    private static final Method IS_VILLAGE = method(VILLAGE, "isVillage");
    private static final Method BOUNDS = method(VILLAGE, "getBox");
    private static final Method NAME = method(VILLAGE, "getName");
    private static final Method RESIDENTS = method(VILLAGE, "getResidents", ServerLevel.class);
  }
}
