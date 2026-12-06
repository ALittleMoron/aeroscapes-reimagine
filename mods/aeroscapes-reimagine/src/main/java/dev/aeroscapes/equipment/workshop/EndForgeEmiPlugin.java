package dev.aeroscapes.equipment.workshop;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import org.betterx.bclib.recipes.AnvilRecipe;

@EmiEntrypoint
public final class EndForgeEmiPlugin implements EmiPlugin {
  @Override
  public void register(EmiRegistry registry) {
    if (!ModList.get().isLoaded("betterend") || Minecraft.getInstance().level == null) return;
    EmiStack iron = anvil("iron_smithing_anvil");
    EmiRecipeCategory category =
        new EmiRecipeCategory(
            ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "end_forge"), iron);
    registry.addCategory(category);
    registry.addWorkstation(category, iron);
    registry.addWorkstation(category, anvil("stone_smithing_anvil"));
    for (RecipeHolder<AnvilRecipe> recipe :
        registry.getRecipeManager().getAllRecipesFor(AnvilRecipe.TYPE)) {
      registry.addRecipe(new EndRecipe(category, recipe));
    }
  }

  private static EmiStack anvil(String path) {
    return EmiStack.of(
        BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("overgeared", path)));
  }

  private static final class EndRecipe extends BasicEmiRecipe {
    EndRecipe(EmiRecipeCategory category, RecipeHolder<AnvilRecipe> holder) {
      super(
          category,
          ResourceLocation.fromNamespaceAndPath(
              "aeroscapes_reimagine",
              "/" + holder.id().getNamespace() + "/" + holder.id().getPath()),
          126,
          30);
      var recipe = holder.value();
      inputs = List.of(EmiIngredient.of(recipe.getMainIngredient(), recipe.getInputCount()));
      catalysts =
          List.of(
              EmiIngredient.of(recipe.getAllowedTools()),
              EmiStack.of(EndForge.toolingForLevel(recipe.getAnvilLevel())));
      outputs =
          List.of(
              EmiStack.of(recipe.getResultItem(Minecraft.getInstance().level.registryAccess())));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
      widgets.addSlot(inputs.getFirst(), 0, 6);
      widgets.addSlot(catalysts.get(0), 23, 6).catalyst(true);
      widgets.addSlot(catalysts.get(1), 46, 6).catalyst(true);
      widgets.addTexture(EmiTexture.EMPTY_ARROW, 71, 7);
      widgets.addSlot(outputs.getFirst(), 100, 2).large(true).recipeContext(this);
    }
  }
}
