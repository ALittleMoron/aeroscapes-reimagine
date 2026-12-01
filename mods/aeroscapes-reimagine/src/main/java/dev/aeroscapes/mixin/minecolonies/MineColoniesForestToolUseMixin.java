package dev.aeroscapes.mixin.minecolonies;

import dev.aeroscapes.atmosphere.MineColoniesWorkPresentation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.minecolonies.core.items.ItemScepterLumberjack", remap = false)
public abstract class MineColoniesForestToolUseMixin {
  private static final String STORE_AREA =
      "Lcom/minecolonies/core/items/ItemScepterLumberjack;storeRestrictedArea(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)V";

  @Inject(method = "useOn", at = @At(value = "INVOKE", target = STORE_AREA, shift = At.Shift.AFTER))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$markSecondCorner(
      UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
    MineColoniesWorkPresentation.worked(context.getPlayer(), context.getHand());
  }

  @Inject(
      method = "canAttackBlock",
      at = @At(value = "INVOKE", target = STORE_AREA, shift = At.Shift.AFTER))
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
