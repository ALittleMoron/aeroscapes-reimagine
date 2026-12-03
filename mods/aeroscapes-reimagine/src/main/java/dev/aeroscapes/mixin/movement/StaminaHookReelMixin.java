package dev.aeroscapes.mixin.movement;

import com.yori3o.yo_hooks.common.network.PlayerClimbPayload;
import com.yori3o.yo_hooks.common.network.ServerReceiver;
import dev.aeroscapes.movement.SharedStamina;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerReceiver.class, remap = false)
public abstract class StaminaHookReelMixin {
  @Inject(method = "climb", at = @At("HEAD"), cancellable = true, require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$staminaRequiredToReel(
      Player player, PlayerClimbPayload payload, CallbackInfo callback) {
    if (player != null && payload.up() && SharedStamina.blocksHookReel(player)) {
      callback.cancel();
    }
  }
}
