package dev.aeroscapes.mixin.husbandry;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.athisworkshop.animalhusbandry.item.FertilityPotionItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class HusbandryFertilityBottleMixin {
  @WrapOperation(
      method = "interactOn",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/player/Player;setItemInHand(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$keepFertilityBottle(
      Player player,
      InteractionHand hand,
      ItemStack replacement,
      Operation<Void> original,
      @Local(ordinal = 1) ItemStack before) {
    // Vanilla clears the hand after the provider consumes the potion and sets its bottle.
    if (before.getItem() instanceof FertilityPotionItem
        && replacement.isEmpty()
        && player.getItemInHand(hand).is(Items.GLASS_BOTTLE)) return;
    original.call(player, hand, replacement);
  }
}
