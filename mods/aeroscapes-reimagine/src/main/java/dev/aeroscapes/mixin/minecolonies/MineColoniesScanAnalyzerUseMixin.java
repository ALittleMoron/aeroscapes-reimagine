package dev.aeroscapes.mixin.minecolonies;

import dev.aeroscapes.atmosphere.MineColoniesWorkPresentation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.minecolonies.core.items.ItemScanAnalyzer", remap = false)
public abstract class MineColoniesScanAnalyzerUseMixin {
  @Inject(
      method = "canAttackBlock",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/minecolonies/core/items/ItemScanAnalyzer;openAreaBox(Lnet/minecraft/world/item/ItemStack;)V",
              shift = At.Shift.AFTER))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$markFirstCorner(
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      CallbackInfoReturnable<Boolean> callback) {
    MineColoniesWorkPresentation.worked(player, InteractionHand.MAIN_HAND);
  }
}
