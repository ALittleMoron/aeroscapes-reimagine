package dev.aeroscapes.equipment.emi;

import dev.aeroscapes.equipment.combat.PoisonCoating;
import dev.aeroscapes.equipment.combat.Poisoner;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

@EmiEntrypoint
public final class PoisonerEmiPlugin implements EmiPlugin {
  @Override
  public void register(EmiRegistry registry) {
    var daggers =
        BuiltInRegistries.ITEM.getTag(PoisonCoating.DAGGERS).stream()
            .flatMap(net.minecraft.core.HolderSet.Named::stream)
            .<EmiIngredient>map(item -> EmiStack.of(item.value()))
            .toList();
    if (!daggers.isEmpty()) {
      registry.addRecipe(
          new EmiInfoRecipe(
              daggers,
              List.of(text("coat_tip"), text("rinse_tip")),
              ResourceLocation.fromNamespaceAndPath(Poisoner.NAMESPACE, "/info/poison_coating")));
    }
    var input = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.STRONG_POISON);
    var output = PotionContents.createItemStack(Items.SPLASH_POTION, Poisoner.LONG_SPLASH_POTION);
    registry.addRecipe(
        new EmiInfoRecipe(
            List.of(EmiStack.of(input), EmiStack.of(output)),
            List.of(text("splash_tip")),
            ResourceLocation.fromNamespaceAndPath(Poisoner.NAMESPACE, "/info/long_splash_poison")));
  }

  private static Component text(String id) {
    return Component.translatable("aeroscapes_reimagine.poisoner." + id);
  }
}
