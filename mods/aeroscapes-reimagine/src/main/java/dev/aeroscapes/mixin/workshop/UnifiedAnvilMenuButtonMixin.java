package dev.aeroscapes.mixin.workshop;

import dev.aeroscapes.equipment.workshop.UnifiedAnvil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
abstract class UnifiedAnvilMenuButtonMixin {
  @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$workshopTabs(
      Player player, int button, CallbackInfoReturnable<Boolean> callback) {
    if (player instanceof ServerPlayer serverPlayer
        && button >= UnifiedAnvil.FORGE_TAB
        && button <= UnifiedAnvil.REFORGE_TAB
        && (Object) this instanceof UnifiedAnvil.AttachedMenu) {
      callback.setReturnValue(
          UnifiedAnvil.switchTab(serverPlayer, (AbstractContainerMenu) (Object) this, button));
    }
  }
}
