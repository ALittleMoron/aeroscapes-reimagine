package dev.aeroscapes.mixin.husbandry;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.entity.CowRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cow;
import org.athisworkshop.animalhusbandry.registry.ModAttachments;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(CowRenderer.class)
abstract class CowGeneticTextureMixin {
  @Shadow @Final private static ResourceLocation COW_LOCATION;

  @WrapMethod(
      method =
          "getTextureLocation(Lnet/minecraft/world/entity/animal/Cow;)Lnet/minecraft/resources/ResourceLocation;")
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ResourceLocation aeroscapes$uninitializedGeneticTexture(
      Cow animal, Operation<ResourceLocation> original) {
    ResourceLocation texture = original.call(animal);
    // Loot previews construct animals without initializing the provider's genetics.
    return texture.getNamespace().equals("animalhusbandry")
            && !ModAttachments.getGenetics(animal).isInitialized
        ? COW_LOCATION
        : texture;
  }
}
