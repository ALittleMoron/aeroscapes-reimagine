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
  private static final String REFINED_EMISSIVE_ALPHA =
      "bool noLight = alpha >= 250 && alpha <= 254;";
  private static final String REFINED_EARLY_RETURN = "        return;\n    }\n\n";
  private static final String REFINED_LIGHTMAPPED_COLOR =
      "    vec4 out0 = tex * vertexColor * ColorModulator;";

  @ModifyVariable(
      method =
          "modify(Ljava/util/Map;Ljava/lang/String;Lnet/minecraft/resources/ResourceLocation;Lcom/mojang/blaze3d/vertex/VertexFormat;IILjava/lang/String;Lorg/lwjgl/opengl/GLCapabilities;)Ljava/lang/String;",
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 1,
      require = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Called by Veil’s preprocessor hook.
  private static String aeroscapes$preprocessCompatibilityShaders(
      String source, Map<?, ?> shaderData, String shaderName, ResourceLocation shaderFile) {
    if ("minecraft".equals(shaderFile.getNamespace())
        && ("shaders/core/rendertype_entity_cutout.fsh".equals(shaderFile.getPath())
            || "shaders/core/rendertype_entity_cutout_no_cull.fsh".equals(shaderFile.getPath()))) {
      return aeroscapes$keepRefinedCutoutBranchesExclusive(source);
    }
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
            "vec2 windDirection = WIND_DIRECTION;\n"
                + "    float along = -dot(world.xz, windDirection);")
        .replace(WIND_PERPENDICULAR, "vec2(-windDirection.y, windDirection.x)")
        .replace(WIND_DISPLACEMENT, "(windDirection * (lean + tug)");
  }

  private static String aeroscapes$keepRefinedCutoutBranchesExclusive(String source) {
    int earlyReturn = source.indexOf(REFINED_EARLY_RETURN);
    int litBranch = earlyReturn + REFINED_EARLY_RETURN.length();
    if (!source.contains(REFINED_EMISSIVE_ALPHA)
        || earlyReturn < 0
        || !source.startsWith(REFINED_LIGHTMAPPED_COLOR, litBranch)) {
      return source;
    }
    int mainEnd = source.indexOf("\n}", litBranch);
    if (mainEnd < 0) return source;

    // Veil's GLSL writer cannot hash a bare return when emitting a marked shader tree.
    return source.substring(0, earlyReturn)
        + "    } else {\n"
        + source.substring(litBranch, mainEnd).indent(4)
        + "    }"
        + source.substring(mainEnd);
  }
}
