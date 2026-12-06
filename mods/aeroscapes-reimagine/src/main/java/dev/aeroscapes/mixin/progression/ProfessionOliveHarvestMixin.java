package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.progression.PracticeActions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.hibiscus.naturespirit.blocks.OliveBranchBlock", remap = false)
abstract class ProfessionOliveHarvestMixin {
  @Inject(
      method = "useWithoutItem",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$practiceOliveHarvest(
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      BlockHitResult hit,
      CallbackInfoReturnable<InteractionResult> callback) {
    if (!level.isClientSide()) PracticeActions.harvest(player);
  }
}
