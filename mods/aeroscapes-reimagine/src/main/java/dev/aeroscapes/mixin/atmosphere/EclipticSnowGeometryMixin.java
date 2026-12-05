package dev.aeroscapes.mixin.atmosphere;

import com.teamtea.eclipticseasons.client.model.bakequad.BakedQuadRetexturedAndReUV;
import dev.aeroscapes.atmosphere.SeasonalSnowGeometry;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BakedQuadRetexturedAndReUV.class, remap = false)
abstract class EclipticSnowGeometryMixin {
  @Inject(
      method =
          "<init>(Lnet/minecraft/client/renderer/block/model/BakedQuad;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;ZF)V",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Seasonal side overlays are copied from the block.
  private void aeroscapes$liftRetexturedSnow(
      BakedQuad base,
      TextureAtlasSprite texture,
      boolean lowerSlab,
      float uvOffset,
      CallbackInfo callback) {
    var snow = (BakedQuad) (Object) this;
    SeasonalSnowGeometry.liftSurface(snow.getVertices(), snow.getDirection());
  }
}
