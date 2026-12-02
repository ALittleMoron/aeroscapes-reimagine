package dev.aeroscapes.mixin.tailoring;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "vazkii.patchouli.client.book.BookContentsBuilder", remap = false)
abstract class WeaversManualRecipesMixin {
  @Unique
  private static final Map<String, String> aeroscapes$recipePaths =
      Map.ofEntries(
          Map.entry("button_recipe", "misc/button_recipe"),
          Map.entry("cape_cotton_recipe", "quality/clothing/craft/cape_cotton_recipe"),
          Map.entry("cape_silk_recipe", "quality/clothing/craft/cape_silk_recipe"),
          Map.entry("cape_wool_recipe", "quality/clothing/craft/cape_wool_recipe"),
          Map.entry("choker_recipe", "quality/clothing/craft/choker_recipe"),
          Map.entry("clothcrafting_table_recipe", "misc/clothcrafting_table_recipe"),
          Map.entry("dyeing_barrel_recipe", "misc/dyeing_barrel_recipe"),
          Map.entry("dyemaking_table_recipe", "misc/dyemaking_table_recipe"),
          Map.entry("flag_agender_recipe", "misc/flag/flag_agender_recipe"),
          Map.entry("flag_aroace_recipe", "misc/flag/flag_aroace_recipe"),
          Map.entry("flag_aromantic_recipe", "misc/flag/flag_aromantic_recipe"),
          Map.entry("flag_asexual_recipe", "misc/flag/flag_asexual_recipe"),
          Map.entry("flag_base_recipe", "misc/flag/flag_base_recipe"),
          Map.entry("flag_bisexual_recipe", "misc/flag/flag_bisexual_recipe"),
          Map.entry("flag_demiboy_recipe", "misc/flag/flag_demiboy_recipe"),
          Map.entry("flag_demigender_recipe", "misc/flag/flag_demigender_recipe"),
          Map.entry("flag_demigirl_recipe", "misc/flag/flag_demigirl_recipe"),
          Map.entry("flag_gay_recipe", "misc/flag/flag_gay_recipe"),
          Map.entry("flag_genderfluid_recipe", "misc/flag/flag_genderfluid_recipe"),
          Map.entry("flag_genderqueer_recipe", "misc/flag/flag_genderqueer_recipe"),
          Map.entry("flag_intersex_recipe", "misc/flag/flag_intersex_recipe"),
          Map.entry("flag_lesbian_recipe", "misc/flag/flag_lesbian_recipe"),
          Map.entry("flag_nonbinary_recipe", "misc/flag/flag_nonbinary_recipe"),
          Map.entry("flag_pansexual_recipe", "misc/flag/flag_pansexual_recipe"),
          Map.entry("flag_pride_recipe", "misc/flag/flag_pride_recipe"),
          Map.entry("flag_trans_recipe", "misc/flag/flag_trans_recipe"),
          Map.entry(
              "hand_warmers_cotton_recipe", "quality/clothing/craft/hand_warmers_cotton_recipe"),
          Map.entry("hand_warmers_silk_recipe", "quality/clothing/craft/hand_warmers_silk_recipe"),
          Map.entry("hand_warmers_wool_recipe", "quality/clothing/craft/hand_warmers_wool_recipe"),
          Map.entry("mortar_and_pestle_recipe", "misc/mortar_and_pestle_recipe"),
          Map.entry("needle_recipe", "misc/needle_recipe"),
          Map.entry("needle_threading_recipe", "misc/needle_threading_recipe"),
          Map.entry("pant_leg_cotton_recipe", "quality/materials/craft/pant_leg_cotton_recipe"),
          Map.entry("pant_leg_jeans_recipe", "quality/materials/craft/pant_leg_jeans_recipe"),
          Map.entry("pant_leg_silk_recipe", "quality/materials/craft/pant_leg_silk_recipe"),
          Map.entry("pants_cotton_recipe", "quality/clothing/craft/pants_cotton_recipe"),
          Map.entry("pants_jeans_recipe", "quality/clothing/craft/pants_jeans_recipe"),
          Map.entry("pants_silk_recipe", "quality/clothing/craft/pants_silk_recipe"),
          Map.entry("pestle_recipe", "misc/pestle_recipe"),
          Map.entry(
              "player_plushie_rename_token_recipe", "misc/player_plushie_rename_token_recipe"),
          Map.entry("plushie_renaming_recipe", "misc/plushie_renaming_recipe"),
          Map.entry("shirt_cotton_recipe", "quality/clothing/craft/shirt_cotton_recipe"),
          Map.entry("shirt_silk_recipe", "quality/clothing/craft/shirt_silk_recipe"),
          Map.entry(
              "sleeve_long_cotton_recipe", "quality/materials/craft/sleeve_long_cotton_recipe"),
          Map.entry("sleeve_long_silk_recipe", "quality/materials/craft/sleeve_long_silk_recipe"),
          Map.entry("sleeve_long_wool_recipe", "quality/materials/craft/sleeve_long_wool_recipe"),
          Map.entry(
              "sleeve_short_cotton_recipe", "quality/materials/craft/sleeve_short_cotton_recipe"),
          Map.entry("sleeve_short_silk_recipe", "quality/materials/craft/sleeve_short_silk_recipe"),
          Map.entry("sleeve_short_wool_recipe", "quality/materials/craft/sleeve_short_wool_recipe"),
          Map.entry("spinning_jenny_recipe", "misc/spinning_jenny_recipe"),
          Map.entry("sweater_wool_recipe", "quality/clothing/craft/sweater_wool_recipe"),
          Map.entry(
              "thigh_highs_cotton_recipe", "quality/clothing/craft/thigh_highs_cotton_recipe"),
          Map.entry("thigh_highs_silk_recipe", "quality/clothing/craft/thigh_highs_silk_recipe"),
          Map.entry("thigh_highs_wool_recipe", "quality/clothing/craft/thigh_highs_wool_recipe"),
          Map.entry(
              "upperwear_base_buttons_cotton_recipe",
              "quality/materials/craft/upperwear_base_buttons_cotton_recipe"),
          Map.entry(
              "upperwear_base_buttons_silk_recipe",
              "quality/materials/craft/upperwear_base_buttons_silk_recipe"),
          Map.entry(
              "upperwear_base_buttons_wool_recipe",
              "quality/materials/craft/upperwear_base_buttons_wool_recipe"),
          Map.entry(
              "upperwear_base_cotton_recipe",
              "quality/materials/craft/upperwear_base_cotton_recipe"),
          Map.entry(
              "upperwear_base_silk_recipe", "quality/materials/craft/upperwear_base_silk_recipe"),
          Map.entry(
              "upperwear_base_wool_recipe", "quality/materials/craft/upperwear_base_wool_recipe"));

  @ModifyArg(
      method = "loadEntry",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lvazkii/patchouli/client/book/BookEntry;<init>(Lcom/google/gson/JsonObject;Lnet/minecraft/resources/ResourceLocation;Lvazkii/patchouli/common/book/Book;Ljava/lang/String;Lnet/minecraft/core/HolderLookup$Provider;)V"),
      index = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static JsonObject aeroscapes$resolveManualRecipes(
      JsonObject original, @Local(argsOnly = true, ordinal = 1) ResourceLocation asset) {
    if (!asset.getNamespace().equals("weaversparadise")
        || !asset.getPath().startsWith("patchouli_books/weavers_manual/en_us/entries/")
        || !original.has("pages")) {
      return original;
    }

    // Patchouli retains the resource JSON across reloads.
    JsonObject entry = original.deepCopy();
    for (JsonElement element : entry.getAsJsonArray("pages")) {
      if (element instanceof JsonObject page) {
        aeroscapes$resolveRecipe(page, "recipe");
        aeroscapes$resolveRecipe(page, "recipe2");
      }
    }
    return entry;
  }

  @Unique
  private static void aeroscapes$resolveRecipe(JsonObject page, String field) {
    JsonElement value = page.get(field);
    if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
      return;
    }
    ResourceLocation oldId = ResourceLocation.tryParse(value.getAsString());
    if (oldId == null || !oldId.getNamespace().equals("weaversparadise")) {
      return;
    }
    String path = aeroscapes$recipePaths.get(oldId.getPath());
    if (path != null) {
      page.addProperty(field, oldId.withPath(path).toString());
    }
  }
}
