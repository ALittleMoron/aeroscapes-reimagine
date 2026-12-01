package dev.aeroscapes.mixin.minecolonies;

import dev.aeroscapes.atmosphere.MineColoniesWorkPresentation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import punchy.client.state.UseActionTracker;

@Pseudo
@Mixin(targets = "punchy.client.state.UseItemStateMachine", remap = false)
public abstract class MineColoniesPunchyWorkFallbackMixin {
  @Inject(method = "shouldUseFallbackTrigger", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$waitForWork(
      Minecraft minecraft,
      UseActionTracker.Trigger trigger,
      CallbackInfoReturnable<Boolean> callback) {
    if (minecraft != null
        && minecraft.player != null
        && trigger != null
        && trigger.fallback()
        && trigger.hand() != null
        && MineColoniesWorkPresentation.awaitsServer(minecraft.player, trigger.hand())) {
      callback.setReturnValue(false);
    }
  }
}
