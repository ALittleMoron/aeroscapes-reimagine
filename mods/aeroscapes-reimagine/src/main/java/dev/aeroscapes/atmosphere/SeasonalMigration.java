package dev.aeroscapes.atmosphere;

import dev.aeroscapes.season.SeasonRules;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SeasonalMigration {
  private static final ResourceLocation ROBIN = ResourceLocation.parse("fowlplay:robin");
  private static final int LEG_LENGTH = 24;

  private SeasonalMigration() {}

  public static Optional<Direction> heading(SeasonRules.CalendarDate date) {
    int term = date.dayOfYear() / date.daysPerTerm();
    if (term < 2) return Optional.of(Direction.NORTH);
    if (term >= 16 && term < 18) return Optional.of(Direction.SOUTH);
    return Optional.empty();
  }

  static Optional<BlockPos> target(ServerLevel level, Mob bird) {
    if (!BuiltInRegistries.ENTITY_TYPE.getKey(bird.getType()).equals(ROBIN)
        || bird.onGround()
        || !bird.isNoGravity()) return Optional.empty();
    BlockPos start = bird.blockPosition();
    return SeasonRules.calendar(level)
        .flatMap(SeasonalMigration::heading)
        .map(direction -> start.relative(direction, LEG_LENGTH))
        .filter(position -> openLeg(level, bird, position));
  }

  private static boolean openLeg(ServerLevel level, Mob bird, BlockPos end) {
    BlockPos start = bird.blockPosition();
    if (!SeasonalBirdVisits.loadedArea(level, start, end)) return false;
    if (!SeasonalBirdVisits.openSky(level, start)
        || !SeasonalBirdVisits.openSky(level, end)
        || !level.getBlockState(end).isAir()
        || !level.getBlockState(end.above()).isAir()) return false;
    return level
            .clip(
                new ClipContext(
                    bird.getEyePosition(),
                    Vec3.atCenterOf(end),
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.ANY,
                    bird))
            .getType()
        == HitResult.Type.MISS;
  }
}
