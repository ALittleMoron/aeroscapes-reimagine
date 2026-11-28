package dev.aeroscapes.mixin.season;

import dev.aeroscapes.season.client.SeasonClient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.screen.EmiScreenManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EMI handles these before NeoForge's screen events. Let the modal receive them instead. */
@Pseudo
@Mixin(targets = "dev.emi.emi.screen.EmiScreenManager", remap = false)
abstract class EmiCalendarInputMixin {
  @Inject(
      method = {
        "mouseClicked(DDI)Z",
        "mouseScrolled(DDD)Z",
        "mouseDragged(DDIDD)Z",
        "keyPressed(III)Z"
      },
      at = @At("HEAD"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$passModalInput(CallbackInfoReturnable<Boolean> info) {
    if (SeasonClient.compactOpen()) info.setReturnValue(false);
  }

  @Inject(method = "mouseReleased(DDI)Z", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$passModalRelease(
      double x, double y, int button, CallbackInfoReturnable<Boolean> info) {
    if (SeasonClient.compactOpen() || SeasonClient.pointerCaptured(button)) {
      EmiScreenManager.pressedStack = EmiStack.EMPTY;
      EmiScreenManager.draggedStack = EmiStack.EMPTY;
      info.setReturnValue(false);
    }
  }
}
