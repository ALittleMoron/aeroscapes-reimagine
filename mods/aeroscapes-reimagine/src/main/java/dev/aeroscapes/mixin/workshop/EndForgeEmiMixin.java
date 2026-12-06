package dev.aeroscapes.mixin.workshop;

import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.betterx.bclib.integration.emi.EMIPlugin", remap = false)
abstract class EndForgeEmiMixin {
  @Inject(method = "lazyInitAnvilCategories", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$useOvergearedEndCategory(CallbackInfo callback) {
    if (ModList.get().isLoaded("betterend")) callback.cancel();
  }
}
