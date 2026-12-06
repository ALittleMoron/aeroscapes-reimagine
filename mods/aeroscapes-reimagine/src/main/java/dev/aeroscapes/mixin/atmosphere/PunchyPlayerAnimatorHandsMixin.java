package dev.aeroscapes.mixin.atmosphere;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.impl.IAnimatedPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import punchy.client.render.PunchyArmRenderer;

@Mixin(value = PunchyArmRenderer.class, remap = false)
abstract class PunchyPlayerAnimatorHandsMixin {
  @Inject(method = "renderFirstPerson", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$deferToAnimatedPlayer(
      ItemInHandRenderer renderer,
      LocalPlayer player,
      float delta,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo callback) {
    if (player instanceof IAnimatedPlayer animated
        && animated.playerAnimator_getAnimation().getFirstPersonMode()
            == FirstPersonMode.THIRD_PERSON_MODEL) {
      callback.cancel();
    }
  }
}
