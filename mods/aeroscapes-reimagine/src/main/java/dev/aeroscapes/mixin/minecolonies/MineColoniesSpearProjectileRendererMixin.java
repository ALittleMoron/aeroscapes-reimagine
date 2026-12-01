package dev.aeroscapes.mixin.minecolonies;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.minecolonies.core.client.render.projectile.RendererSpear", remap = false)
public abstract class MineColoniesSpearProjectileRendererMixin {
  @Redirect(
      method = "<init>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;bakeLayer(Lnet/minecraft/client/model/geom/ModelLayerLocation;)Lnet/minecraft/client/model/geom/ModelPart;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ModelPart aeroscapes$bakeSpear(
      EntityRendererProvider.Context context, ModelLayerLocation trident) {
    return MineColoniesSpearModelAccess.aeroscapes$createLayer().bakeRoot();
  }
}
