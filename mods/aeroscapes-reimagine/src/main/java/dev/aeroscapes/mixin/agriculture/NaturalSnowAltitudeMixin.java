package dev.aeroscapes.mixin.agriculture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
abstract class NaturalSnowAltitudeMixin {
  @Inject(method = "shouldSnow", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$limitSnowBelowIslands(
      LevelReader reader, BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
    if (pos.getY() >= 0) return;
    Level level =
        reader instanceof Level world
            ? world
            : reader instanceof WorldGenLevel generation ? generation.getLevel() : null;
    if (level != null && level.dimension().equals(Level.OVERWORLD)) callback.setReturnValue(false);
  }
}
