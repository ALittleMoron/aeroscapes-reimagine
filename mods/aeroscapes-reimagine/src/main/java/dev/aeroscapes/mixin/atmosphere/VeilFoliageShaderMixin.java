package dev.aeroscapes.mixin.atmosphere;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(
    targets = "foundry.veil.impl.client.render.shader.processor.VanillaShaderProcessor",
    remap = false)
abstract class VeilFoliageShaderMixin {
  private static final String WIND_PROJECTION = "float along = -dot(world.xz, WIND_DIRECTION);";
  private static final String WIND_PERPENDICULAR = "vec2(-WIND_DIRECTION.y, WIND_DIRECTION.x)";
  private static final String WIND_DISPLACEMENT = "(WIND_DIRECTION * (lean + tug)";

  @ModifyVariable(
      method =
          "modify(Ljava/util/Map;Ljava/lang/String;Lnet/minecraft/resources/ResourceLocation;Lcom/mojang/blaze3d/vertex/VertexFormat;IILjava/lang/String;Lorg/lwjgl/opengl/GLCapabilities;)Ljava/lang/String;",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 1,
      require = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Called by Veil’s preprocessor hook.
  private static String aeroscapes$preserveFoliageWindGrouping(
      String source, Map<?, ?> shaderData, String shaderName, ResourceLocation shaderFile) {
    if (!"mc2_interactivefoliage".equals(shaderFile.getNamespace())
        || !"shaders/core/foliage_legacy.vsh".equals(shaderFile.getPath())
        || !source.contains(WIND_PROJECTION)
        || !source.contains(WIND_PERPENDICULAR)
        || !source.contains(WIND_DISPLACEMENT)) {
      return source;
    }
    // Veil's GLSL serializer loses parentheses around the expanded ternary before a swizzle.
    return source
        .replace(
            WIND_PROJECTION,
            "vec2 windDirection = WIND_DIRECTION;\n    float along = -dot(world.xz, windDirection);")
        .replace(WIND_PERPENDICULAR, "vec2(-windDirection.y, windDirection.x)")
        .replace(WIND_DISPLACEMENT, "(windDirection * (lean + tug)");
  }
}
