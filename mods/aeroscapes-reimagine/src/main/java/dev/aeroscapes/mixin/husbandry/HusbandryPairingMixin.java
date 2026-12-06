package dev.aeroscapes.mixin.husbandry;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.races.ProfessionEffects;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.athisworkshop.animalhusbandry.item.FertilityPotionItem;
import org.athisworkshop.animalhusbandry.registry.ModAttachments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FertilityPotionItem.class, remap = false)
abstract class HusbandryPairingMixin {
  @Inject(
      method = "interactLivingEntity",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/animal/Animal;getBoundingBox()Lnet/minecraft/world/phys/AABB;"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$requirePairingTalent(
      ItemStack stack,
      Player player,
      LivingEntity target,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResult> callback) {
    if (player.isCreative() || ProfessionEffects.learned(player, "select_stock")) return;
    player.displayClientMessage(
        Component.translatable("aeroscapes_reimagine.farming.select_stock_required"), true);
    callback.setReturnValue(InteractionResult.SUCCESS);
  }

  @WrapOperation(
      method = "interactLivingEntity",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private <T extends Entity> List<T> aeroscapes$ownedPartners(
      Level level,
      Class<T> type,
      AABB area,
      Predicate<? super T> predicate,
      Operation<List<T>> original,
      @Local(argsOnly = true) Player player) {
    return original.call(
        level,
        type,
        area,
        (Predicate<T>)
            candidate ->
                predicate.test(candidate)
                    && candidate instanceof Animal animal
                    && ModAttachments.getCareData(animal).canInteract(player));
  }
}
