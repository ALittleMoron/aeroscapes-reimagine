package dev.aeroscapes.mixin.brewing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "nezerx.aspectalchemy.compat.jade.AspectAlchemyJadePlugin", remap = false)
abstract class AspectCauldronJadeConfigMixin {
  @Inject(
      method = "registerClient(Lsnownee/jade/api/IWailaClientRegistration;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lsnownee/jade/api/IWailaClientRegistration;addConfig(Lnet/minecraft/resources/ResourceLocation;Z)V"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Called by Mixin.
  private void aeroscapes$keepJadesCauldronConfig(CallbackInfo callback) {
    // Jade registers the same enabled toggle when it finalizes the component registration.
    callback.cancel();
  }
}
