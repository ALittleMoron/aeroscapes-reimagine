package dev.aeroscapes.mixin.brewing;

import com.simibubi.create.content.fluids.potion.PotionMixingRecipes;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import dev.aeroscapes.brewing.BrewingRecipes;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PotionMixingRecipes.class, remap = false)
abstract class CreatePotionMixingMixin {
  @Inject(method = "createRecipesImpl", at = @At("RETURN"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$workshopRecipes(
      Level level, CallbackInfoReturnable<List<RecipeHolder<MixingRecipe>>> callback) {
    callback.setReturnValue(
        callback.getReturnValue().stream()
            .filter(
                holder ->
                    holder.value().getFluidResults().stream()
                        .noneMatch(
                            fluid ->
                                BrewingRecipes.mastery(
                                        fluid.getOrDefault(
                                            DataComponents.POTION_CONTENTS, PotionContents.EMPTY))
                                    > 0))
            .toList());
  }
}
