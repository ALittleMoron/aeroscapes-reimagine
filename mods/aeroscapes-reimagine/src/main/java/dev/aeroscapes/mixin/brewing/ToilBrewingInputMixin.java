package dev.aeroscapes.mixin.brewing;

import cc.cassian.cauldrons.blocks.entity.CauldronBlockEntity;
import cc.cassian.cauldrons.core.CauldronModEvents;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.brewing.BrewingAttribution;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import oshi.util.tuples.Pair;

@Mixin(value = CauldronModEvents.class, remap = false)
abstract class ToilBrewingInputMixin {
  @WrapOperation(
      method = "tryHardcodedRecipe",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcc/cassian/cauldrons/blocks/entity/CauldronBlockEntity;insert(Lnet/minecraft/world/item/ItemStack;)Loshi/util/tuples/Pair;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Pair<ItemInteractionResult, ItemStack> aeroscapes$recordIngredient(
      CauldronBlockEntity cauldron,
      ItemStack ingredient,
      Operation<Pair<ItemInteractionResult, ItemStack>> original,
      @Local(argsOnly = true) Player player) {
    int count = cauldron.getItems().size();
    var result = original.call(cauldron, ingredient);
    if (player instanceof ServerPlayer actor && cauldron.getItems().size() > count) {
      ((BrewingAttribution.ToilCauldron) cauldron).aeroscapes$recordBrewActor(actor);
    }
    return result;
  }
}
