package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import top.theillusivec4.curios.client.gui.CuriosScreen;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerSlotAnimationMixin {
  @WrapMethod(method = "renderSlotContents")
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$scopeSlotScale(
      GuiGraphics graphics, ItemStack display, Slot slot, String count, Operation<Void> render) {
    try {
      render.call(graphics, display, slot, count);
    } finally {
      TinyItemAnimationAccess.aeroscapes$setRenderingSlot(null);
    }
    // Curios calls this inherited method without calling the vanilla renderSlot cleanup.
    if ((Object) this instanceof CuriosScreen) {
      TinyItemAnimationAccess.aeroscapes$finishSlotAnimation(slot);
    }
  }
}
