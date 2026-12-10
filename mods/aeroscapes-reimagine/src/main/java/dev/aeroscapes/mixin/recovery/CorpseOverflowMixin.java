package dev.aeroscapes.mixin.recovery;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
    targets = {
      "de.maxhenkel.corpse.gui.CorpseInventoryContainer",
      "de.maxhenkel.corpse.gui.CorpseAdditionalContainer"
    },
    priority = 1100,
    remap = false)
abstract class CorpseOverflowMixin {
  private static final String RESTORE = "corpse_Curios_Compat$tryTransferPreviouslyEquippedCurio";
  private static final String DROP =
      "Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;";

  @Inject(
      method = RESTORE,
      at = @At(value = "INVOKE", target = DROP, ordinal = 0),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$retainBlockedCurio(
      CallbackInfoReturnable<Boolean> result,
      @Local(index = 10) ItemStack recoveredItem,
      @Local(index = 11) ItemStack fallbackItem) {
    // After an opt-in swap, the item being dropped is the displaced piece, not the corpse's.
    if (recoveredItem == fallbackItem) result.setReturnValue(false);
  }

  @Inject(
      method = RESTORE,
      at = {
        @At(value = "INVOKE", target = DROP, ordinal = 1),
        @At(value = "INVOKE", target = DROP, ordinal = 2)
      },
      require = 2,
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$retainCurioWithoutSlot(CallbackInfoReturnable<Boolean> result) {
    // The pinned add-on removes the original stack only after a successful restoration.
    result.setReturnValue(false);
  }
}
