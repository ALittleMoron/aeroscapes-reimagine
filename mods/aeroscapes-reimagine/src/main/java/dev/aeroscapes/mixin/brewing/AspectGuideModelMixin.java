package dev.aeroscapes.mixin.brewing;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "vazkii.patchouli.common.book.BookRegistry", remap = false)
abstract class AspectGuideModelMixin {
  @ModifyExpressionValue(
      method =
          "loadBook(Lvazkii/patchouli/xplat/XplatModContainer;Lnet/minecraft/resources/ResourceLocation;Ljava/io/InputStream;Z)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/google/gson/Gson;fromJson(Ljava/io/Reader;Ljava/lang/Class;)Ljava/lang/Object;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private Object aeroscapes$selectAlchemistsGuideCover(
      Object parsed, @Local(argsOnly = true) ResourceLocation book) {
    if (!(parsed instanceof JsonObject descriptor)
        || book == null
        || !book.getNamespace().equals("aspectalchemy")
        || !book.getPath().equals("alchemists_guide")
        || descriptor.has("model")) return parsed;
    var result = descriptor.deepCopy();
    result.addProperty("model", "aspectalchemy:alchemists_guide_patchouli");
    return result;
  }
}
