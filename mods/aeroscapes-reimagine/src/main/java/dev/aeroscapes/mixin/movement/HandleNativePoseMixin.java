package dev.aeroscapes.mixin.movement;

import dev.aeroscapes.movement.HandleHangingPose;
import dev.simulated_team.simulated.content.blocks.handle.PlayerHoldingHandleRenderer;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerHoldingHandleRenderer.class, remap = false)
abstract class HandleNativePoseMixin {
  @Inject(method = "updatePlayerList", at = @At("RETURN"), require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$syncObservedGrips(
      Collection<UUID> holders, CallbackInfo callback) {
    HandleHangingPose.updateHolders(holders);
  }

  @Inject(method = "afterSetupAnim", at = @At("HEAD"), cancellable = true, require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$deferGrip(
      Player player, HumanoidModel<?> model, CallbackInfo callback) {
    // The shared post-EMF render scope blends the selected arm after the animation pack.
    callback.cancel();
  }
}
