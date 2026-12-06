package dev.aeroscapes.mixin.workshop;

import dev.aeroscapes.equipment.workshop.UnifiedAnvil;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.herobrot.tieredneo.reforge.ReforgeMenu", remap = false)
abstract class UnifiedAnvilValidMixin implements UnifiedAnvil.AttachedMenu {
  @Unique private BlockEntity aeroscapes$anchor;

  @Inject(
      method =
          "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
      at = @At("RETURN"),
      remap = false)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$rememberAnvil(
      int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo callback) {
    access.execute(
        (level, pos) -> {
          if (UnifiedAnvil.isIronAnvil(level.getBlockState(pos))) {
            aeroscapes$anchor = level.getBlockEntity(pos);
          }
        });
  }

  @Override
  @Nullable
  public BlockEntity aeroscapes$anvil() {
    return aeroscapes$anchor;
  }

  @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$workshopValidity(
      Player player, CallbackInfoReturnable<Boolean> callback) {
    if (UnifiedAnvil.workshopAvailable() && !player.level().isClientSide) {
      callback.setReturnValue(
          aeroscapes$anchor != null
              && UnifiedAnvil.canUse(player, aeroscapes$anchor)
              && UnifiedAnvil.isIronAnvil(aeroscapes$anchor.getBlockState()));
    }
  }
}
