package dev.aeroscapes.mixin.pickup;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import team.creative.itemphysic.ItemPhysic;

@Mixin(ItemEntity.class)
abstract class ItemContactPickupMixin {
  @WrapOperation(
      method = "playerTouch",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$mergeCarriedStack(
      Inventory inventory, ItemStack stack, Operation<Boolean> original) {
    var settings = ItemPhysic.CONFIG.pickup;
    if (!settings.canPickup(inventory.player)
        || settings.pickupNormally
        || (settings.pickupWhenSneaking && inventory.player.isCrouching())
        || settings.alwaysPickup.canPass(stack)) return original.call(inventory, stack);

    // Keep NeoForge's native pickup notifications and leave any excess on the ground.
    int before = stack.getCount();
    while (!stack.isEmpty()) {
      int slot = inventory.getSlotWithRemainingSpace(stack);
      if (slot < 0) break;
      var carried = inventory.getItem(slot);
      int count =
          Math.min(stack.getCount(), inventory.getMaxStackSize(carried) - carried.getCount());
      carried.grow(count);
      carried.setPopTime(5);
      stack.shrink(count);
    }
    if (stack.getCount() == before) return false;
    inventory.setChanged();
    return true;
  }
}
