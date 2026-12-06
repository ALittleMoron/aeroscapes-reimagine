package dev.aeroscapes.mixin.husbandry;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.husbandry.GroomingReforges;
import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.races.ProfessionEffects;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;
import org.athisworkshop.animalhusbandry.item.BrushItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = BrushItem.class, remap = false)
abstract class HusbandryBrushMixin {
  @ModifyVariable(
      method = "interactLivingEntity",
      at = @At(value = "STORE", ordinal = 0),
      ordinal = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin invokes this pinned provider callback.
  private int aeroscapes$groomingGain(
      int nativeGain,
      @Local(argsOnly = true) ItemStack brush,
      @Local(argsOnly = true) Player player) {
    if (ModList.get().isLoaded("pmmo")) PracticeActions.groom(player);
    int trainedBonus = ProfessionEffects.learned(player, "select_stock") ? 5 : 0;
    return GroomingReforges.happiness(brush, nativeGain) + trainedBonus;
  }

  @WrapOperation(
      method = "interactLivingEntity",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/animal/Rabbit;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ItemEntity aeroscapes$trainedFluff(
      Rabbit rabbit,
      ItemLike fluff,
      int height,
      Operation<ItemEntity> original,
      @Local(argsOnly = true) Player player) {
    if (!ProfessionEffects.learned(player, "select_stock"))
      return original.call(rabbit, fluff, height);
    // The native integer argument offsets spawn height; the stack carries the quantity.
    return rabbit.spawnAtLocation(new ItemStack(fluff, 2), height);
  }
}
