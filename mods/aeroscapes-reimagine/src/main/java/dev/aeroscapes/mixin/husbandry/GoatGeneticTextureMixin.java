package dev.aeroscapes.mixin.husbandry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.GoatRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.goat.Goat;
import org.athisworkshop.animalhusbandry.registry.ModAttachments;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GoatRenderer.class)
abstract class GoatGeneticTextureMixin {
  @Shadow @Final private static ResourceLocation GOAT_LOCATION;

  @WrapMethod(
      method =
          "getTextureLocation(Lnet/minecraft/world/entity/animal/goat/Goat;)Lnet/minecraft/resources/ResourceLocation;")
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ResourceLocation aeroscapes$uninitializedGeneticTexture(
      Goat animal, Operation<ResourceLocation> original) {
    ResourceLocation texture = original.call(animal);
    // Loot previews construct animals without initializing the provider's genetics.
    return texture.getNamespace().equals("animalhusbandry")
            && !ModAttachments.getGenetics(animal).isInitialized
        ? GOAT_LOCATION
        : texture;
  }
}
