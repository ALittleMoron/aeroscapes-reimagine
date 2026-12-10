package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "snownee.jade.overlay.OverlayRenderer", remap = false)
abstract class SmokeJadeOverlayMixin {
  // A different Jade build may use another name for this synthetic method.
  @Inject(method = "renderOverlay478757", at = @At("HEAD"), cancellable = true, require = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Called by Mixin.
  private static void aeroscapes$hideObscuredTarget(CallbackInfo callback) {
    if (SmokeCloudRenderer.hidesTarget()) callback.cancel();
  }
}
