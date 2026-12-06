package dev.aeroscapes.mixin.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractFurnaceMenu.class)
abstract class CoalFurnaceQuickMoveMixin {
  @WrapOperation(
      method = "quickMoveStack",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/inventory/AbstractFurnaceMenu;canSmelt(Lnet/minecraft/world/item/ItemStack;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$preferCoalAsFuel(
      AbstractFurnaceMenu menu, ItemStack stack, Operation<Boolean> canSmelt) {
    var fuel = menu.getSlot(1);
    var current = fuel.getItem();
    if (stack.is(Items.COAL)
        && fuel.mayPlace(stack)
        && (current.isEmpty()
            || ItemStack.isSameItemSameComponents(current, stack)
                && current.getCount() < fuel.getMaxStackSize(stack))) {
      return false;
    }
    return canSmelt.call(menu, stack);
  }
}
