package dev.aeroscapes.mixin.movement;

import dev.aeroscapes.movement.StaminaShipTravel;
import dev.simulated_team.simulated.content.blocks.handle.HandleBlockEntity;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HandleBlockEntity.class, remap = false)
public abstract class StaminaHandleMixin {
  @Inject(method = "startGrabbingServer", at = @At("HEAD"), cancellable = true, require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$trackGrip(UUID playerId, float desiredRange, CallbackInfo callback) {
    if (!StaminaShipTravel.handleStarted((HandleBlockEntity) (Object) this, playerId)) {
      callback.cancel();
    }
  }

  @Inject(method = "stopGrabbingServer", at = @At("RETURN"), require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$stopGrip(UUID playerId, CallbackInfo callback) {
    StaminaShipTravel.handleStopped((HandleBlockEntity) (Object) this, playerId);
  }
}
