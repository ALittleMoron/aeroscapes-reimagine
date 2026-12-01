package dev.aeroscapes.mixin.minecolonies;

import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.minecolonies.core.client.render.SpearItemTileEntityRenderer", remap = false)
public abstract class MineColoniesSpearItemRendererMixin {
  @Redirect(
      method = {"<init>", "onResourceManagerReload"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/model/geom/EntityModelSet;bakeLayer(Lnet/minecraft/client/model/geom/ModelLayerLocation;)Lnet/minecraft/client/model/geom/ModelPart;"),
      require = 2,
      expect = 2)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ModelPart aeroscapes$bakeSpear(EntityModelSet models, ModelLayerLocation trident) {
    return MineColoniesSpearModelAccess.aeroscapes$createLayer().bakeRoot();
  }
}
