package dev.aeroscapes.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.brewing.BrewingAttribution;
import dev.aeroscapes.brewing.BrewingProgression;
import dev.aeroscapes.brewing.BrewingRecipes;
import dev.aeroscapes.races.ProfessionProgression;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import nezerx.aspectalchemy.block.AspectCauldronBlock;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.item.MultiUsePotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AspectCauldronBlock.class, remap = false)
abstract class AspectBrewingPracticeMixin {
  @WrapOperation(
      method = "useItemOn",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnezerx/aspectalchemy/block/entity/AspectCauldronBlockEntity;addIngredient(Lnet/minecraft/world/item/ItemStack;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$prepareExperiment(
      AspectCauldronBlockEntity cauldron,
      ItemStack ingredient,
      Operation<Boolean> original,
      @Local(argsOnly = true) Player player) {
    if (!(player instanceof ServerPlayer actor)) return original.call(cauldron, ingredient);
    if (actor instanceof FakePlayer
        || !actor.hasInfiniteMaterials()
            && !ProfessionProgression.hasTalent(
                actor, BrewingProgression.DISCIPLINE, "brewing_experiments")) {
      player.displayClientMessage(
          Component.translatable("aeroscapes_reimagine.brewing.experiments_required"), true);
      return false;
    }
    boolean added = original.call(cauldron, ingredient);
    if (added) ((BrewingAttribution.AspectCauldron) cauldron).aeroscapes$recordExperiment(actor);
    return added;
  }

  @WrapOperation(
      method = "useItemOn",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnezerx/aspectalchemy/block/AspectCauldronBlock;giveItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$creditBottling(
      AspectCauldronBlock block,
      Player receiver,
      InteractionHand hand,
      ItemStack output,
      Operation<Void> original,
      @Local(argsOnly = true) Level level,
      @Local(argsOnly = true) BlockPos position) {
    original.call(block, receiver, hand, output);
    if (!output.isEmpty() && BrewingRecipes.isFinishedPotion(output))
      aeroscapes$credit(level, position);
  }

  @WrapOperation(
      method = "useItemOn",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnezerx/aspectalchemy/item/MultiUsePotionItem;setSipsLeft(Lnet/minecraft/world/item/ItemStack;I)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$creditRefill(
      MultiUsePotionItem bottle,
      ItemStack stack,
      int sips,
      Operation<Void> original,
      @Local(argsOnly = true) Level level,
      @Local(argsOnly = true) BlockPos position) {
    original.call(bottle, stack, sips);
    if (BrewingRecipes.isFinishedPotion(stack)) aeroscapes$credit(level, position);
  }

  @WrapOperation(
      method = "entityInside",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$creditAbsorption(
      LivingEntity receiver,
      MobEffectInstance effect,
      Operation<Boolean> original,
      @Local(argsOnly = true) Level level,
      @Local(argsOnly = true) BlockPos position) {
    boolean applied = original.call(receiver, effect);
    if (applied) aeroscapes$credit(level, position);
    return applied;
  }

  @Unique
  private static void aeroscapes$credit(Level level, BlockPos position) {
    if (level instanceof ServerLevel serverLevel
        && serverLevel.getBlockEntity(position) instanceof BrewingAttribution.AspectCauldron source)
      source.aeroscapes$creditExperiment(serverLevel);
  }
}
