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
  private static final String LIGHT_HASH =
      "1e3a5340d9abd96a384716f5673913fffcb4b49251a6ec9a4eb62f212d9924ff";
  private static final String DEFERRED_HASH =
      "6d6dbf4e7ca8a1818776a25fcc6bd0fc9597d0724e933642741f7cdd705ca5ac";

  @ModifyReturnValue(
      method = "readFile(Ljava/nio/file/Path;)Ljava/lang/String;",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Iris reads these includes before expanding them.
  private static String aeroscapes$repairMakeUpIncludes(String source, Path file) {
    if (!"jar".equals(file.getFileSystem().provider().getScheme())) return source;
    String path = file.toUri().getSchemeSpecificPart();
    if (path.endsWith(MAKEUP_ARCHIVE + "common/deferred_fragment.glsl")
        && DEFERRED_HASH.equals(Hashing.sha256().hashString(source, UTF_8).toString())) {
      return aeroscapes$netherFog(source);
    }
    if (!path.endsWith(MAKEUP_ARCHIVE + "src/light_vertex.glsl")
        || !LIGHT_HASH.equals(Hashing.sha256().hashString(source, UTF_8).toString())) return source;
    return source.replace(
        "#ifdef DYN_HAND_LIGHT",
        """
        // Subtract Iris's lightmap texel-center offset in MakeUp's coordinate scale.
        float weakBlockLight = max(illumination.x - (0.03125 * 1.0323886639676114), 0.0);
        candleColor += CANDLE_BASELIGHT * (0.95 * weakBlockLight * max(1.0 - 2.25 * weakBlockLight, 0.0));

        #ifdef DYN_HAND_LIGHT\
        """);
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
