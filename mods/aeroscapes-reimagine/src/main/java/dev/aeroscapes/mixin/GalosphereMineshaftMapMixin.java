package dev.aeroscapes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(
    targets = "net.orcinus.galosphere.util.loot_modifiers.ForgottenRuinsMapLootModifier",
    remap = false)
abstract class GalosphereMineshaftMapMixin {
  @ModifyArg(
      method = "doApply",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;findNearestMapStructure(Lnet/minecraft/tags/TagKey;Lnet/minecraft/core/BlockPos;IZ)Lnet/minecraft/core/BlockPos;"),
      index = 2)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private int aeroscapes$limitSynchronousSearch(int radius) {
    // Each ring probes 32-chunk regions and may run terrain fitting on the server thread.
    return Math.min(radius, 1);
  }
}
