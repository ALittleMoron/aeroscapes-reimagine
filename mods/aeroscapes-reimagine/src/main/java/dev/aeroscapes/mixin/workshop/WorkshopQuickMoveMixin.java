package dev.aeroscapes.mixin.workshop;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.equipment.workshop.WorkshopManufacture;
import dev.aeroscapes.equipment.workshop.WorkshopQuality;
import dev.aeroscapes.mixin.progression.CraftingResultPlayerAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractContainerMenu.class)
abstract class WorkshopQuickMoveMixin {
  @WrapOperation(
      method = "moveItemStackTo",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/inventory/Slot;setByPlayer(Lnet/minecraft/world/item/ItemStack;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$finishQuickMovedCraft(
      Slot destination,
      ItemStack result,
      Operation<Void> original,
      @Local(argsOnly = true) ItemStack source) {
    var menu = (AbstractContainerMenu) (Object) this;
    if (menu instanceof SmithingMenu smithing
        && smithing.getSlot(SmithingMenu.RESULT_SLOT).getItem() == source
        && destination.container instanceof Inventory inventory) {
      WorkshopQuality.finishBetterEndSmithing(
          inventory.player, result, smithing.getSlot(SmithingMenu.BASE_SLOT).getItem());
    } else if (WorkshopManufacture.finishedEquipment(result)) {
      for (var slot : menu.slots) {
        if (!(slot instanceof ResultSlot output) || output.getItem() != source) continue;
        var inputs = ((CraftingResultInputAccess) output).aeroscapes$craftInput().getItems();
        if (inputs.stream().noneMatch(input -> input.is(result.getItem())))
          WorkshopQuality.finishQuickMove(
              ((CraftingResultPlayerAccess) output).aeroscapes$craftingPlayer(), result);
        break;
      }
    }
    original.call(destination, result);
  }
}
