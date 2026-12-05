package dev.aeroscapes.equipment.emi;

import dev.aeroscapes.equipment.SurvivalAvailability;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

@EmiEntrypoint
public final class SurvivalAcquisitionEmiPlugin implements EmiPlugin {
  @Override
  public void register(EmiRegistry registry) {
    weaversSource(registry, "surface_plants", "wild_cotton", "starbloom", "chroma_flower");
    weaversSource(registry, "cotton_crop", "cotton_seeds", "cotton_boll");
    weaversSource(registry, "cave_bloom", "chromatic_bloom");
    weaversSource(registry, "witchroot", "witchroot");
    weaversSource(registry, "dyeing", "dyeing_barrel");
    weaversSource(registry, "chest_loot", "armor_lootbox", "player_plushie", "blahaj");
    BuiltInRegistries.ITEM
        .getTag(SurvivalAvailability.UNAVAILABLE)
        .ifPresent(
            items ->
                items.forEach(
                    item -> classified(registry, item, SurvivalAvailability.unavailable())));
    BuiltInRegistries.ITEM
        .getTag(SurvivalAvailability.OPERATOR_TOOLS)
        .ifPresent(
            items ->
                items.forEach(
                    item -> classified(registry, item, SurvivalAvailability.operatorTool())));
    ResourceLocation sigil = id("waystone_sigil");
    BuiltInRegistries.ITEM
        .getHolder(sigil)
        .ifPresent(
            item ->
                registry.addRecipe(
                    new EmiInfoRecipe(
                        List.of(EmiStack.of(item.value())),
                        List.of(
                            Component.translatable("tooltip.aeroscapes_reimagine.waystone_sigil")),
                        id("/info/waystone_sigil"))));
  }

  private static void weaversSource(EmiRegistry registry, String source, String... paths) {
    var stacks =
        Arrays.stream(paths)
            .map(path -> ResourceLocation.fromNamespaceAndPath("weaversparadise", path))
            .map(BuiltInRegistries.ITEM::getHolder)
            .flatMap(Optional::stream)
            .<EmiIngredient>map(item -> EmiStack.of(item.value()))
            .toList();
    if (!stacks.isEmpty()) {
      registry.addRecipe(
          new EmiInfoRecipe(
              stacks,
              List.of(Component.translatable("aeroscapes_reimagine.acquisition.weavers." + source)),
              id("/info/weavers/" + source)));
    }
  }

  private static void classified(EmiRegistry registry, Holder<Item> item, Component label) {
    ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item.value());
    var stack = EmiStack.of(item.value());
    registry.addEmiStack(stack);
    registry.addAlias(stack, label);
    registry.addRecipe(
        new EmiInfoRecipe(
            List.of(stack),
            List.of(label),
            id("/info/unavailable/" + itemId.getNamespace() + "/" + itemId.getPath())));
  }

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", path);
  }
}
