package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import virtuoel.pehkui.util.ScaleUtils;

@Mixin(InventoryScreen.class)
abstract class RaceInventoryPreviewMixin {
  @Unique private static float aeroscapes$previewAspect = 1.0F;

  @WrapOperation(
      method = "renderBg",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/screens/inventory/InventoryScreen;renderEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphics;IIIIIFFFLnet/minecraft/world/entity/LivingEntity;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$captureWorldProportions(
      GuiGraphics graphics,
      int left,
      int top,
      int right,
      int bottom,
      int size,
      float offset,
      float mouseX,
      float mouseY,
      LivingEntity player,
      Operation<Void> original) {
    float previousAspect = aeroscapes$previewAspect;
    float aspect = ScaleUtils.getModelWidthScale(player) / ScaleUtils.getModelHeightScale(player);
    aeroscapes$previewAspect = Float.isFinite(aspect) && aspect > 0 ? aspect : 1.0F;
    try {
      original.call(graphics, left, top, right, bottom, size, offset, mouseX, mouseY, player);
    } finally {
      aeroscapes$previewAspect = previousAspect;
    }
  }

  @WrapOperation(
      method = "renderEntityInInventory",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$alignEquippedPreview(
      PoseStack pose, Quaternionf rotation, Operation<Void> original) {
    original.call(pose, rotation);
    // Pehkui normalizes all scales for this draw. Restore the world aspect at
    // preview height so the wearable layers and the body share its proportions.
    float aspect = aeroscapes$previewAspect;
    if (aspect != 1.0F) pose.scale(aspect, 1.0F, aspect);
  }
}
