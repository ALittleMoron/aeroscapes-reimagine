package io.github.alittlemorecraft.smoke_screens.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class SmokeArrowInHandMixin {
  @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void smokeScreens$hideLooseAmmo(
      LivingEntity shooter,
      ItemStack stack,
      ItemDisplayContext context,
      boolean leftHand,
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      CallbackInfo callback) {
    if (!shooter.isUsingItem()
        || !shooter.getUseItem().is(Items.BOW)
        || !SmokeArrows.isCraftedSmoke(stack)) return;
    boolean drawingWithMainHand = shooter.getUsedItemHand() == InteractionHand.MAIN_HAND;
    boolean renderingMainHand = leftHand == (shooter.getMainArm() == HumanoidArm.LEFT);
    // The bow model shows the nocked arrow. Hide the loose ammo in the opposite hand.
    if (drawingWithMainHand != renderingMainHand) callback.cancel();
  }
}
