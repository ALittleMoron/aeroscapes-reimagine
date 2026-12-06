package dev.aeroscapes.mixin.progression;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.races.ProfessionEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "org.violetmoon.quark.content.tweaks.module.SimpleHarvestModule", remap = false)
abstract class ProfessionQuarkHarvestMixin {
  @Inject(method = "harvestAndReplant", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$requireReplantTalent(
      Level level,
      BlockPos pos,
      BlockState state,
      LivingEntity actor,
      InteractionHand hand,
      CallbackInfoReturnable<Boolean> callback) {
    if (level.isClientSide()
        || !PracticeActions.personal(actor)
        || ProfessionEffects.learned(actor, "replant_crops")) return;
    if (actor instanceof Player player) {
      player.displayClientMessage(
          Component.translatable("aeroscapes_reimagine.farming.replant_required"), true);
    }
    callback.setReturnValue(false);
  }

  @ModifyReturnValue(method = "harvestAndReplant", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$practiceReplant(
      boolean harvested, Level level, BlockPos pos, BlockState state, LivingEntity actor) {
    if (harvested && !level.isClientSide()) PracticeActions.harvest(actor);
    return harvested;
  }
}
