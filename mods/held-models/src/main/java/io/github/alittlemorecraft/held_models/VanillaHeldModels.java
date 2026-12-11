package io.github.alittlemorecraft.held_models;

import io.github.alittlemorecraft.held_models.HeldModelsConfig.Category;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

final class VanillaHeldModels {
  private static final Map<ResourceLocation, Category> REFINED = refinedItems();
  private static final Map<ResourceLocation, Category> SUPPORTED = supported();

  private VanillaHeldModels() {}

  private static Map<ResourceLocation, Category> refinedItems() {
    var items = new LinkedHashMap<ResourceLocation, Category>();
    for (var material : List.of("wooden", "stone", "iron", "golden", "diamond", "netherite")) {
      for (var tool : List.of("axe", "hoe", "pickaxe", "shovel"))
        items.put(vanilla(material + "_" + tool), Category.TOOLS);
      items.put(vanilla(material + "_sword"), Category.WEAPONS_AND_AMMUNITION);
    }
    for (var path : List.of("brush", "flint_and_steel", "fishing_rod", "shears")) {
      items.put(vanilla(path), Category.TOOLS);
    }
    for (var path :
        List.of(
            "arrow",
            "bow",
            "crossbow",
            "firework_rocket",
            "mace",
            "spectral_arrow",
            "tipped_arrow",
            "trident")) {
      items.put(vanilla(path), Category.WEAPONS_AND_AMMUNITION);
    }
    for (var path :
        List.of(
            "carrot_on_a_stick",
            "flint",
            "name_tag",
            "totem_of_undying",
            "warped_fungus_on_a_stick")) {
      items.put(vanilla(path), Category.INSTRUMENTS_AND_OTHER_ITEMS);
    }
    return Map.copyOf(items);
  }

  private static Map<ResourceLocation, Category> supported() {
    var items = new LinkedHashMap<>(REFINED);
    for (var path : List.of("clock", "compass", "recovery_compass", "goat_horn", "lead"))
      items.put(vanilla(path), Category.INSTRUMENTS_AND_OTHER_ITEMS);
    for (var path :
        List.of(
            "bucket",
            "water_bucket",
            "lava_bucket",
            "milk_bucket",
            "powder_snow_bucket",
            "axolotl_bucket",
            "cod_bucket",
            "pufferfish_bucket",
            "salmon_bucket",
            "tadpole_bucket",
            "tropical_fish_bucket")) {
      items.put(vanilla(path), Category.BUCKETS);
    }
    return Map.copyOf(items);
  }

  static Map<ResourceLocation, Category> supportedItems() {
    return SUPPORTED;
  }

  static @Nullable ResourceLocation builtInOwner(ResourceLocation resource) {
    String path = resource.getPath();
    if (!resource.getNamespace().equals("minecraft")
        || !path.startsWith("models/item/")
        || !path.endsWith(".json")) return null;
    String stem = path.substring("models/item/".length(), path.length() - 5);
    if (stem.contains("/")) return null;
    for (var item : List.of("clock", "compass", "recovery_compass")) {
      if (stem.startsWith(item + "_")) return vanilla(item);
    }
    if (stem.equals("tooting_goat_horn")) return vanilla("goat_horn");
    var id = vanilla(stem);
    return SUPPORTED.containsKey(id) ? id : null;
  }

  private static ResourceLocation vanilla(String path) {
    return ResourceLocation.withDefaultNamespace(path);
  }

  static @Nullable ResourceLocation refinedOwner(ResourceLocation resource) {
    if (!resource.getNamespace().equals("minecraft")) return null;
    String path = resource.getPath();
    if (path.equals("punchy/model_parts_items/definitions/held_flint_steel.json"))
      return vanilla("flint_and_steel");
    if (path.equals("punchy/compat/totem.json") || path.equals("punchy/compat/totem.json.rpo"))
      return vanilla("totem_of_undying");
    if (!path.startsWith("items/")) return null;
    String item = path.substring("items/".length());
    if (item.startsWith("alt/")) item = item.substring("alt/".length());
    if (item.endsWith(".rpo")) item = item.substring(0, item.length() - ".rpo".length());
    if (item.contains("/") || !item.endsWith(".json")) return null;
    var id = vanilla(item.substring(0, item.length() - ".json".length()));
    return REFINED.containsKey(id) ? id : null;
  }
}
