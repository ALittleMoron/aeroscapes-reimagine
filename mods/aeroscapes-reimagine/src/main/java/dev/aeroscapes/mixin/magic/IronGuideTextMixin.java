package dev.aeroscapes.mixin.magic;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.magic.client.IronGuideText;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "vazkii.patchouli.client.book.BookContentsBuilder", remap = false)
abstract class IronGuideTextMixin {
  @ModifyArg(
      method = "loadEntry",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lvazkii/patchouli/client/book/BookEntry;<init>(Lcom/google/gson/JsonObject;Lnet/minecraft/resources/ResourceLocation;Lvazkii/patchouli/common/book/Book;Ljava/lang/String;Lnet/minecraft/core/HolderLookup$Provider;)V"),
      index = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static JsonObject aeroscapes$guideEntry(
      JsonObject original, @Local(argsOnly = true, ordinal = 1) ResourceLocation asset) {
    return IronGuideText.apply(
        original, asset, Minecraft.getInstance().getLanguageManager().getSelected());
  }

  @ModifyArg(
      method = "loadCategory",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lvazkii/patchouli/client/book/BookCategory;<init>(Lcom/google/gson/JsonObject;Lnet/minecraft/resources/ResourceLocation;Lvazkii/patchouli/common/book/Book;Lnet/minecraft/core/HolderLookup$Provider;)V"),
      index = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static JsonObject aeroscapes$guideCategory(
      JsonObject original, @Local(argsOnly = true, ordinal = 1) ResourceLocation asset) {
    return IronGuideText.apply(
        original, asset, Minecraft.getInstance().getLanguageManager().getSelected());
  }
}
