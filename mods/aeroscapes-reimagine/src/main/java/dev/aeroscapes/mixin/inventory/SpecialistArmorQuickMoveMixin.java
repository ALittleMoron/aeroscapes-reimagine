package dev.aeroscapes.mixin.inventory;

import dev.aeroscapes.equipment.armor.SpecialistArmor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;

@Mixin({InventoryMenu.class, CuriosContainer.class})
abstract class SpecialistArmorQuickMoveMixin {
  @Inject(method = "quickMoveStack", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$explainArmorDenial(
      Player player, int index, CallbackInfoReturnable<ItemStack> callback) {
    // Both equipment menus reserve 9 through 44 for carried inventory.
    if (player.level().isClientSide() || index < 9 || index >= 45) return;
    var menu = (AbstractContainerMenu) (Object) this;
    var stack = menu.getSlot(index).getItem();
    var destination = player.getEquipmentSlotForItem(stack);
    if (destination.getType() == EquipmentSlot.Type.HUMANOID_ARMOR
        && player.getItemBySlot(destination).isEmpty()) {
      SpecialistArmor.explainBlockedEquip(player, stack);
    }
  }
}
