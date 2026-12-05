package dev.aeroscapes.mixin.agriculture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "bl4ckscor3.mod.snowundertrees.SnowUnderTrees", remap = false)
abstract class SnowUnderTreesAltitudeMixin {
  @Inject(method = "canSnow", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$limitUnderTreeSnow(
      WorldGenLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
    if (pos.getY() < 0 && level.getLevel().dimension().equals(Level.OVERWORLD))
      callback.setReturnValue(false);
  }
}
