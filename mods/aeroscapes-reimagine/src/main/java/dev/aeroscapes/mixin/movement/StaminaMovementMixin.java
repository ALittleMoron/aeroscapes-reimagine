package dev.aeroscapes.mixin.movement;

import dev.aeroscapes.movement.SharedStamina;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tictim.paraglider.impl.movement.ServerPlayerMovement;

@Mixin(value = ServerPlayerMovement.class, remap = false)
public abstract class StaminaMovementMixin {
  @Inject(method = "update", at = @At("HEAD"), require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$selectTravel(CallbackInfo callback) {
    SharedStamina.beforeUpdate(((ServerPlayerMovement) (Object) this).player());
  }

  @Inject(
      method = "update",
      at =
          @At(
              value = "INVOKE",
              target = "Ltictim/paraglider/impl/movement/ServerPlayerMovement;updateStamina()V",
              shift = At.Shift.AFTER),
      require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$applyExhaustion(CallbackInfo callback) {
    var movement = (ServerPlayerMovement) (Object) this;
    SharedStamina.afterUpdate(movement.player(), movement.state().id());
  }
}
