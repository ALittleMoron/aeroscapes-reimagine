package dev.aeroscapes.mixin.technique;

import dev.aeroscapes.equipment.combat.client.SmokeCloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "snownee.jade.overlay.OverlayRenderer", remap = false)
abstract class SmokeJadeOverlayMixin {
  @Inject(method = "renderOverlay478757", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Called by Mixin.
  private static void aeroscapes$hideObscuredTarget(CallbackInfo callback) {
    if (SmokeCloudRenderer.hidesTarget()) callback.cancel();
  }
}
