package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import dev.aeroscapes.atmosphere.AstronomySkyDepth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "auroras.util.AuroraRenderer", remap = false)
abstract class AuroraDistantDepthMixin {
  @WrapOperation(
      method = "renderSheet",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/mojang/blaze3d/vertex/BufferUploader;drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V"),
      require = 1,
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$maskLateAurora(MeshData mesh, Operation<Void> draw) {
    if (!AstronomySkyDepth.drawWithDistantMask(
        shader -> {
          var previousShader = RenderSystem.getShader();
          RenderSystem.setShader(() -> shader);
          try {
            draw.call(mesh);
          } finally {
            RenderSystem.setShader(() -> previousShader);
          }
        })) {
      draw.call(mesh);
    }
  }
}
