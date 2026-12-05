package dev.aeroscapes.mixin;

import com.google.gson.JsonObject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.compat.GeckoLibAnimationRepair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "software.bernie.geckolib.loading.FileLoader", remap = false)
public abstract class GeckoLibAnimationFileMixin {
  @WrapOperation(
      method = "loadAnimationsFile",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lsoftware/bernie/geckolib/loading/FileLoader;loadFile(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/server/packs/resources/ResourceManager;)Lcom/google/gson/JsonObject;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Invoked by the wrapped GeckoLib loader.
  private static JsonObject aeroscapesReimagine$repairAnimationVectors(
      ResourceLocation id, ResourceManager resources, Operation<JsonObject> original) {
    return GeckoLibAnimationRepair.repair(id, original.call(id, resources));
  }
}
