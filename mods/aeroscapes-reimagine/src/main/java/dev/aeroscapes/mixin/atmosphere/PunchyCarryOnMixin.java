package dev.aeroscapes.mixin.atmosphere;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aeroscapes.atmosphere.CarryOnPresentation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import punchy.client.render.PunchyArmRenderer;

@Mixin(value = PunchyArmRenderer.class, remap = false)
abstract class PunchyCarryOnMixin {
  @Inject(method = "renderFirstPerson", at = @At("HEAD"), cancellable = true, require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // The native cargo event draws the support grip.
  private static void aeroscapes$useCarryGrip(
      ItemInHandRenderer renderer,
      LocalPlayer player,
      float delta,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo callback) {
    if (player != null && CarryOnPresentation.firstPersonArms(player)) callback.cancel();
  }
}
