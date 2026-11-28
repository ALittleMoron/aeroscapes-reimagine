package dev.aeroscapes.atmosphere;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.athisworkshop.animalhusbandry.block.ChickenNestBlock;

public final class SeasonalBirdVisits {
  private static final TagKey<EntityType<?>> BIRDS =
      TagKey.create(
          Registries.ENTITY_TYPE, ResourceLocation.parse("aeroscapes_reimagine:garden_birds"));
  private static final TagKey<Block> PERCHES =
      BlockTags.create(ResourceLocation.parse("aeroscapes_reimagine:garden_bird_perches"));
  private static final int SEARCH_INTERVAL = 400;
  private static final int VISIT_DURATION = 100;
  private static final int MOVE_DURATION = 160;
  private static final int MIGRATION_COOLDOWN = 2_400;

  private SeasonalBirdVisits() {}

  public static boolean applies(Mob bird) {
    return bird.getType().is(BIRDS);
  }

  public enum Station {
    BATH,
    HOUSE,
    NEST
  }

  public static Optional<Station> station(ServerLevel level, BlockPos perch) {
    var chunk =
        level
            .getChunkSource()
            .getChunkNow(
                SectionPos.blockToSectionCoord(perch.getX()),
                SectionPos.blockToSectionCoord(perch.getZ()));
    if (chunk == null) return Optional.empty();
    var state = chunk.getBlockState(perch);
    if (!state.is(PERCHES)
        || chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, perch.getX(), perch.getZ())
            > perch.getY()
        || !chunk.getBlockState(perch.above()).isAir()
        || !chunk.getBlockState(perch.above(2)).isAir()) return Optional.empty();
    if (state.is(Blocks.WATER_CAULDRON)) {
      return state.getValue(BlockStateProperties.LEVEL_CAULDRON) >= 2
          ? Optional.of(Station.BATH)
          : Optional.empty();
    }
    if (state.is(Blocks.BARREL)) {
      return state.getValue(BarrelBlock.FACING).getAxis().isHorizontal()
              && level.getBlockState(perch.below()).is(BlockTags.WOODEN_FENCES)
          ? Optional.of(Station.HOUSE)
          : Optional.empty();
    }
    return state.getBlock() instanceof ChickenNestBlock && !state.getValue(ChickenNestBlock.HAS_EGG)
        ? Optional.of(Station.NEST)
        : Optional.empty();
  }

  static boolean openSky(ServerLevel level, BlockPos position) {
    var chunk =
        level
            .getChunkSource()
            .getChunkNow(
                SectionPos.blockToSectionCoord(position.getX()),
                SectionPos.blockToSectionCoord(position.getZ()));
    return chunk != null
        && chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, position.getX(), position.getZ())
            < position.getY();
  }

  static boolean loadedArea(ServerLevel level, BlockPos start, BlockPos end) {
    int minimumX = SectionPos.blockToSectionCoord(Math.min(start.getX(), end.getX()));
    int maximumX = SectionPos.blockToSectionCoord(Math.max(start.getX(), end.getX()));
    int minimumZ = SectionPos.blockToSectionCoord(Math.min(start.getZ(), end.getZ()));
    int maximumZ = SectionPos.blockToSectionCoord(Math.max(start.getZ(), end.getZ()));
    for (int x = minimumX; x <= maximumX; x++)
      for (int z = minimumZ; z <= maximumZ; z++)
        if (level.getChunkSource().getChunkNow(x, z) == null) return false;
    return true;
  }

  private static boolean available(Mob bird, ServerLevel level) {
    var brain = bird.getBrain();
    return bird.isAlive()
        && !bird.isBaby()
        && !bird.hasCustomName()
        && !bird.isPersistenceRequired()
        && !bird.isLeashed()
        && !bird.isPassenger()
        && !bird.isVehicle()
        && !bird.isInWaterOrBubble()
        && bird.getTarget() == null
        && bird.hurtTime == 0
        && !brain.isActive(Activity.AVOID)
        && !brain.isActive(Activity.FIGHT)
        && level.getNearestPlayer(bird, 32) != null;
  }

  private static boolean occupied(ServerLevel level, Mob bird, BlockPos perch) {
    return !level
        .getEntitiesOfClass(
            Mob.class,
            new AABB(perch).inflate(1.25),
            other -> other != bird && (applies(other) || other.getType() == EntityType.CHICKEN))
        .isEmpty();
  }

  public interface NativeSleep {
    boolean isSleeping();

    void goToSleep();

    void wakeUp();
  }

  public static final class Visit {
    private long nextSearch;
    private long nextMigration;
    private long expires;
    private BlockPos perch;
    private WalkTarget order;
    private boolean scriptedSleep;

    public boolean scriptedSleep() {
      return scriptedSleep;
    }

    public boolean holdsRest(Mob bird) {
      return scriptedSleep && bird.level() instanceof ServerLevel level && available(bird, level);
    }

    public void tick(Mob bird, NativeSleep pose, ServerLevel level) {
      long now = level.getGameTime();
      if (level.dimension() != Level.OVERWORLD || Math.floorMod(now + bird.getId(), 20) != 0)
        return;
      if (order != null || scriptedSleep) {
        update(bird, pose, level, now);
        return;
      }
      if (now < nextSearch) return;
      nextSearch = now + SEARCH_INTERVAL;
      long dayTick = Math.floorMod(level.getDayTime(), 24_000);
      if (dayTick > 11_000 || pose.isSleeping() || !available(bird, level)) return;
      if (now >= nextMigration) {
        var target = SeasonalMigration.target(level, bird);
        if (target.isPresent()) {
          begin(bird, target.orElseThrow(), 1.15F, now + MOVE_DURATION);
          nextMigration = now + MIGRATION_COOLDOWN;
          return;
        }
      }
      if (bird.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) return;
      var candidate =
          BlockPos.findClosestMatch(
              bird.blockPosition(), 7, 4, position -> station(level, position).isPresent());
      if (candidate.isEmpty()) return;
      perch = candidate.orElseThrow();
      if (!loadedArea(level, bird.blockPosition(), perch) || occupied(level, bird, perch)) {
        perch = null;
        return;
      }
      BlockPos destination =
          station(level, perch).orElseThrow() == Station.NEST ? perch : perch.above();
      begin(bird, destination, 0.9F, now + MOVE_DURATION);
    }

    private void begin(Mob bird, BlockPos destination, float speed, long until) {
      order = new WalkTarget(destination, speed, 0);
      expires = until;
      bird.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, order, MOVE_DURATION);
    }

    private void update(Mob bird, NativeSleep pose, ServerLevel level, long now) {
      if (now >= expires || !available(bird, level)) {
        clear(bird, pose);
        return;
      }
      if (perch == null) return;
      var station = station(level, perch);
      if (station.isEmpty() || occupied(level, bird, perch)) {
        clear(bird, pose);
        return;
      }
      double dx = bird.getX() - (perch.getX() + 0.5);
      double dz = bird.getZ() - (perch.getZ() + 0.5);
      double height = bird.getY() - perch.getY();
      boolean atPerch = bird.onGround() && dx * dx + dz * dz < 0.65 && height >= 0 && height <= 1.3;
      if (scriptedSleep && !atPerch) {
        clear(bird, pose);
        return;
      }
      if (!scriptedSleep && atPerch) {
        stopOrder(bird);
        expires = now + VISIT_DURATION;
        if (station.orElseThrow() == Station.NEST && !pose.isSleeping()) {
          pose.goToSleep();
          scriptedSleep = true;
        } else {
          perch = null;
        }
      }
    }

    private void clear(Mob bird, NativeSleep pose) {
      stopOrder(bird);
      if (scriptedSleep) {
        scriptedSleep = false;
        pose.wakeUp();
      }
      perch = null;
      order = null;
    }

    private void stopOrder(Mob bird) {
      var brain = bird.getBrain();
      if (brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == order) {
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        bird.getNavigation().stop();
      }
    }
  }
}
