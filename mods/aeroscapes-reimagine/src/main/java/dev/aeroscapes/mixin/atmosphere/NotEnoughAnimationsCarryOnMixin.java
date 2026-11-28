package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.aeroscapes.atmosphere.CarryOnPresentation;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.tr7zw.notenoughanimations.logic.PlayerTransformer", remap = false)
abstract class NotEnoughAnimationsCarryOnMixin {
  @WrapMethod(method = "updateModel", require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // The other parts still use NEA's animator.
  private void aeroscapes$preserveCarryGrip(
      AbstractClientPlayer player,
      PlayerModel<?> model,
      float swing,
      CallbackInfo callback,
      Operation<Void> original) {
    if (!CarryOnPresentation.thirdPersonArms(player)) {
      original.call(player, model, swing, callback);
      return;
    }
    var right = model.rightArm.storePose();
    var left = model.leftArm.storePose();
    original.call(player, model, swing, callback);
    aeroscapes$restoreAngles(model.rightArm, right);
    aeroscapes$restoreAngles(model.rightSleeve, right);
    aeroscapes$restoreAngles(model.leftArm, left);
    aeroscapes$restoreAngles(model.leftSleeve, left);
  }

  @Unique
  private static void aeroscapes$restoreAngles(ModelPart part, PartPose pose) {
    part.setRotation(pose.xRot, pose.yRot, pose.zRot);
  }
}
