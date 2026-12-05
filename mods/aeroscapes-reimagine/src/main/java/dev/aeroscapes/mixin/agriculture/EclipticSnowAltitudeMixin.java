package dev.aeroscapes.mixin.agriculture;

import com.teamtea.eclipticseasons.common.core.map.MapChecker;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MapChecker.class, remap = false)
abstract class EclipticSnowAltitudeMixin {
  @Inject(
      method =
          "shouldSnowAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;J)Z",
      at = @At("HEAD"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$avoidSeasonalCoating(
      Level level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      long seed,
      CallbackInfoReturnable<Boolean> callback) {
    if (pos.getY() < 0 && level.dimension().equals(Level.OVERWORLD)) callback.setReturnValue(false);
  }

  @Inject(
      method =
          "shouldSnowAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;ILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;J)Z",
      at = @At("HEAD"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$avoidIndexedSeasonalCoating(
      Level level,
      BlockPos pos,
      int biome,
      BlockState state,
      RandomSource random,
      long seed,
      CallbackInfoReturnable<Boolean> callback) {
    if (pos.getY() < 0 && level.dimension().equals(Level.OVERWORLD)) callback.setReturnValue(false);
  }

  @Inject(method = "shouldSnowAtBiome", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$avoidBiomeSeasonalCoating(
      Level level,
      Biome biome,
      BlockState state,
      RandomSource random,
      long seed,
      BlockPos pos,
      CallbackInfoReturnable<Boolean> callback) {
    if (pos.getY() < 0 && level.dimension().equals(Level.OVERWORLD)) callback.setReturnValue(false);
  }
}
