package dev.aeroscapes.mixin.hex;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "vazkii.patchouli.client.book.BookContentsBuilder", remap = false)
abstract class HexGuidePotionIconsMixin {
  @ModifyArg(
      method = "loadEntry",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lvazkii/patchouli/client/book/BookEntry;<init>(Lcom/google/gson/JsonObject;Lnet/minecraft/resources/ResourceLocation;Lvazkii/patchouli/common/book/Book;Ljava/lang/String;Lnet/minecraft/core/HolderLookup$Provider;)V"),
      index = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static JsonObject aeroscapes$repairGuideEntry(
      JsonObject original, @Local(argsOnly = true, ordinal = 1) ResourceLocation asset) {
    if (!asset.getNamespace().equals("hexcasting")) return original;
    if (asset.getPath().equals("patchouli_books/thehexbook/en_us/entries/items/pigments.json")) {
      return aeroscapes$removeUnavailablePigmentRecipe(original);
    }
    String potion =
        switch (asset.getPath()) {
          case "patchouli_books/thehexbook/en_us/entries/patterns/great_spells/zeniths.json" ->
              "minecraft:regeneration";
          case "patchouli_books/thehexbook/en_us/entries/patterns/spells/nadirs.json" ->
              "minecraft:poison";
          default -> null;
        };
    if (potion == null
        || !new JsonPrimitive("minecraft:potion{Potion:'" + potion + "'}")
            .equals(original.get("icon"))) return original;

    // Patchouli keeps the original entry for resource reloads and other locales.
    var entry = original.deepCopy();
    entry.addProperty(
        "icon", "minecraft:potion[minecraft:potion_contents={potion:'" + potion + "'}]");
    return entry;
  }

  @Unique
  private static JsonObject aeroscapes$removeUnavailablePigmentRecipe(JsonObject original) {
    if (!(original.get("pages") instanceof JsonArray pages)) return original;
    for (int index = 0; index < pages.size(); index++) {
      JsonElement element = pages.get(index);
      if (element instanceof JsonObject page
          && new JsonPrimitive("patchouli:crafting").equals(page.get("type"))
          && new JsonPrimitive("hexcasting:pride_colorizer_nonbinary").equals(page.get("recipe"))
          && new JsonPrimitive("hexcasting:pride_colorizer_pansexual")
              .equals(page.get("recipe2"))) {
        var entry = original.deepCopy();
        entry.getAsJsonArray("pages").get(index).getAsJsonObject().remove("recipe2");
        return entry;
      }
    }
    return original;
  }
}
