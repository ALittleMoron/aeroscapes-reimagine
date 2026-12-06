package dev.aeroscapes.mixin.workshop;

import dev.aeroscapes.equipment.workshop.UnifiedAnvil.NativeForgingMenu;
import javax.annotation.Nullable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.stirdrem.overgeared.screen.AbstractSmithingAnvilMenu", remap = false)
abstract class UnifiedAnvilForgeMenuMixin implements NativeForgingMenu {
  @Unique private BlockEntity aeroscapes$anchor;

  @Inject(method = "<init>", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$rememberAnvil(
      MenuType<?> type,
      int id,
      Inventory inventory,
      @Coerce BlockEntity blockEntity,
      ContainerData data,
      CallbackInfo callback) {
    aeroscapes$anchor = blockEntity;
  }

  @Override
  @Nullable
  public BlockEntity aeroscapes$anvil() {
    return aeroscapes$anchor;
  }
}
