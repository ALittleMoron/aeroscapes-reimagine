package dev.aeroscapes.mixin.atmosphere;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.common.hash.Hashing;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.nio.file.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeGraph", remap = false)
public abstract class MakeUpBlockLightMixin {
  private static final String MAKEUP_ARCHIVE = "/MakeUp-UltraFast-9.6.zip!/shaders/";

  @ModifyReturnValue(
      method = "readFile(Ljava/nio/file/Path;)Ljava/lang/String;",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Iris reads these includes before expanding them.
  private static String aeroscapes$repairMakeUpIncludes(String source, Path file) {
    if (!"jar".equals(file.getFileSystem().provider().getScheme())) return source;
    String path = file.toUri().getSchemeSpecificPart();
    int shaderRoot = path.lastIndexOf(MAKEUP_ARCHIVE);
    if (shaderRoot < 0) return source;
    String include = path.substring(shaderRoot + MAKEUP_ARCHIVE.length());
    String expectedHash =
        switch (include) {
          case "src/light_vertex.glsl" ->
              "1e3a5340d9abd96a384716f5673913fffcb4b49251a6ec9a4eb62f212d9924ff";
          case "common/deferred_fragment.glsl" ->
              "6d6dbf4e7ca8a1818776a25fcc6bd0fc9597d0724e933642741f7cdd705ca5ac";
          case "lib/water.glsl" ->
              "c20a450723aa1a604ddfc724d7c70e138b071c1bfe6d7b3282ea2e3ab7f0740f";
          case "lib/water_dh.glsl" ->
              "3b31003b00bb6a55c79e42b0f36209ed27a86ef8b9b5c2f094e512c80fe2af53";
          case "common/skytextured_fragment.glsl" ->
              "66f84f433232b5f59417e5395a096fb73e43cbe7df3de678eea7ed9179c08f05";
          case "common/skybasic_vertex.glsl" ->
              "a28921c7cc223ed5bf1232d1dc88806193dbb95d3fbd1b4f0a18dee4df53ee19";
          case "common/skybasic_fragment.glsl" ->
              "cc2311318ee03f3b8fb220b6f9b9adea711c64b92186dbe5b14e135985f8b58c";
          default -> null;
        };
    if (expectedHash == null
        || !expectedHash.equals(Hashing.sha256().hashString(source, UTF_8).toString()))
      return source;
    return switch (include) {
      case "src/light_vertex.glsl" -> aeroscapes$grassLighting(aeroscapes$weakBlockLight(source));
      case "common/deferred_fragment.glsl" -> aeroscapes$netherFog(source);
      case "lib/water.glsl" -> aeroscapes$excludeHandFromWater(source, false);
      case "lib/water_dh.glsl" -> aeroscapes$excludeHandFromWater(source, true);
      case "common/skytextured_fragment.glsl" -> aeroscapes$endSkyTextures(source);
      case "common/skybasic_vertex.glsl" -> aeroscapes$endStarTint(source);
      case "common/skybasic_fragment.glsl" -> aeroscapes$endStars(source);
      default -> source;
    };
  }

  private static String aeroscapes$weakBlockLight(String source) {
    return source.replace(
        "#ifdef DYN_HAND_LIGHT",
        """
        // Subtract Iris's lightmap texel-center offset in MakeUp's coordinate scale.
        float weakBlockLight = max(illumination.x - (0.03125 * 1.0323886639676114), 0.0);
        candleColor += CANDLE_BASELIGHT * (0.95 * weakBlockLight * max(1.0 - 2.25 * weakBlockLight, 0.0));

        #ifdef DYN_HAND_LIGHT\
        """);
  }

  private static String aeroscapes$excludeHandFromWater(String source, boolean distantWater) {
    return (distantWater ? "uniform sampler2D depthtex1;\n" : "")
        + """
            uniform sampler2D depthtex2;

            bool aeroscapesHandCovers(vec2 pos) {
                return texture2D(depthtex1, pos).r < texture2D(depthtex2, pos).r;
            }

            """
        + source
            .replace(
                "texture2D(depthtex1, screenMarchPos.xy)",
                "texture2D(depthtex2, screenMarchPos.xy)")
            .replace(
                "        pos = pos + refraction.xy * (0.075 / (1.0 + length(fragpos) * 0.4));",
                """
                    vec2 distorted = pos + refraction.xy * (0.075 / (1.0 + length(fragpos) * 0.4));
                    if (!aeroscapesHandCovers(distorted)) pos = distorted;\
                """)
            .replace(
                "    return vec4(texture2D(gaux1, pos.xy).rgb, border);",
                "    return vec4(texture2D(gaux1, pos.xy).rgb, aeroscapesHandCovers(pos.xy) ? 0.0 : border);")
            .replace(
                "    return vec4(texture2D(gaux1, pos.xy, 0.0).rgb, border);",
                "    return vec4(texture2D(gaux1, pos.xy, 0.0).rgb, aeroscapesHandCovers(pos.xy) ? 0.0 : border);");
  }

  private static String aeroscapes$grassLighting(String source) {
    return source.replace(
        "        omniStrength = 1.0;",
        """
                #if !defined SHADOW_CASTING && !defined THE_END && !defined NETHER
                    bool grass = mc_Entity.x == ENTITY_SMALLGRASS
                        || mc_Entity.x == ENTITY_LOWERGRASS || mc_Entity.x == ENTITY_UPPERGRASS;
                    if (grass) {
                        directLightStrength = clamp(astroLightStrength * (2.0 * dayNightMix - 1.0), 0.0, 1.0);
                    } else {
                        omniStrength = 1.0;
                    }
                #else
                    omniStrength = 1.0;
                #endif\
        """);
  }

  private static String aeroscapes$endSkyTextures(String source) {
    return source.replace(
        "        #else\n            vec4 blockColor = vec4(ZENITH_DAY_COLOR, 1.0);",
        """
                #elif MC_VERSION == 12101
                    vec4 blockColor = texture2D(tex, texcoord) * tintColor;
                #else
                    vec4 blockColor = vec4(ZENITH_DAY_COLOR, 1.0);\
        """);
  }

  private static String aeroscapes$endStarTint(String source) {
    return source.replace(
        "    #else\n        star_data = vec4(0.0);",
        """
            #elif MC_VERSION == 12101
                star_data = gl_Color;
            #else
                star_data = vec4(0.0);\
        """);
  }

  private static String aeroscapes$endStars(String source) {
    return source
        .replace(
            "        vec4 blockColor = vec4(0.0, 0.0, 0.0, 1.0);",
            """
                    #if MC_VERSION == 12101
                        vec4 blockColor = star_data;
                    #else
                        vec4 blockColor = vec4(0.0, 0.0, 0.0, 1.0);
                    #endif\
            """)
        .replace(
            "    #if MC_VERSION >= 11604\n        blockColor.rgba =",
            "    #if MC_VERSION >= 11604 && !(defined THE_END && MC_VERSION == 12101)\n"
                + "        blockColor.rgba =");
  }

  private static String aeroscapes$netherFog(String source) {
    return source
        .replace(
            """
                    uniform sampler2D dhDepthTex0;
                    uniform float dhNearPlane;
                    uniform float dhFarPlane;
            """,
            "")
        .replace(
            "uniform sampler2D depthtex0;",
            """
            uniform sampler2D depthtex0;
            #ifdef DISTANT_HORIZONS
                uniform sampler2D dhDepthTex0;
                uniform float dhNearPlane;
                uniform float dhFarPlane;
            #endif\
            """)
        .replace(
            """
                        #if !defined DISTANT_HORIZONS
                            if(linearDepth > 0.9999) {  // Only sky
                                blockColor = vec4(mix(fogColor * 0.1, vec3(1.0), 0.04), 1.0);
                            }
                        #endif\
            """,
            """
                        bool sky = linearDepth > 0.9999;
                        #ifdef DISTANT_HORIZONS
                            sky = sky && texture2DLod(dhDepthTex0, texcoord, 0.0).r >= 1.0;
                        #endif
                        if (sky) {
                            blockColor = vec4(mix(fogColor * 0.1, vec3(1.0), 0.04), 1.0);
                        }\
            """);
  }
}
