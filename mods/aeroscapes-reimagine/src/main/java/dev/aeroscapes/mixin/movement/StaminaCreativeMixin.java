package dev.aeroscapes.mixin.movement;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.aeroscapes.survival.SurvivalTalents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import tictim.paraglider.impl.movement.PlayerMovement;
import tictim.paraglider.impl.movement.RemotePlayerMovement;
import tictim.paraglider.impl.movement.ServerPlayerMovement;

@Mixin(
    value = {ServerPlayerMovement.class, RemotePlayerMovement.class},
    remap = false)
abstract class StaminaCreativeMixin {
  @ModifyReturnValue(method = "staminaDelta", at = @At("RETURN"), require = 1, allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private double aeroscapes$staminaExpenditure(double delta) {
    if (delta >= 0) return delta;
    var player = ((PlayerMovement) (Object) this).player();
    return player.isCreative() ? 0 : delta * SurvivalTalents.staminaCost(player);
  }
}
