package dev.aeroscapes.mixin.workshop;

import dev.aeroscapes.equipment.workshop.AnvilTabs;
import dev.aeroscapes.equipment.workshop.UnifiedAnvil;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(
    targets = "fuzs.easyanvils.client.gui.screens.inventory.ModAnvilScreen",
    priority = 900,
    remap = false)
abstract class UnifiedAnvilRepairScreenMixin {
  @Inject(
      method = "heroslib$getParentScreenClass",
      at = @At("HEAD"),
      cancellable = true,
      require = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$replaceProviderTabs(
      CallbackInfoReturnable<Class<? extends Screen>> callback) {
    Screen screen = (Screen) (Object) this;
    if (AnvilTabs.hasTitle(screen, UnifiedAnvil.REPAIR_TITLE)) {
      callback.setReturnValue(screen.getClass());
    }
  }
}
