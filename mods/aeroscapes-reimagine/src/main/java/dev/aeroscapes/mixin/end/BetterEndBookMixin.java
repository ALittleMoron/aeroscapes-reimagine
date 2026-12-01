package dev.aeroscapes.mixin.end;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "vazkii.patchouli.common.book.BookRegistry", remap = false)
abstract class BetterEndBookMixin {
  @ModifyExpressionValue(
      method = "loadBook",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/google/gson/Gson;fromJson(Ljava/io/Reader;Ljava/lang/Class;)Ljava/lang/Object;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private Object aeroscapes$readBetterEndPagesFromAssets(
      Object parsed, @Local(argsOnly = true) ResourceLocation book) {
    if (parsed instanceof JsonObject object
        && book.getNamespace().equals("betterend")
        && book.getPath().equals("guidebook")) {
      object.addProperty("use_resource_pack", true);
    }
    return parsed;
  }
}
