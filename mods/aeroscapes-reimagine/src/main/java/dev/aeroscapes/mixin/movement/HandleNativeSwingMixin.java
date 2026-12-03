package dev.aeroscapes.mixin.movement;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.movement.HandleHangingPose;
import dev.simulated_team.simulated.content.blocks.handle.ClientHandleHandler;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import punchy.config.PunchyConfig;

@Mixin(value = ClientHandleHandler.class, remap = false)
abstract class HandleNativeSwingMixin {
  @WrapOperation(
      method = "activeTick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;isDetached()Z"),
      require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$skipFakeSwing(
      Camera camera, Operation<Boolean> original, @Local(argsOnly = true) LocalPlayer player) {
    return original.call(camera)
        || PunchyConfig.isModEnabled()
            && !PunchyConfig.isHandBlacklisted(player, InteractionHand.MAIN_HAND)
            && HandleHangingPose.localHold(player);
  }
}
