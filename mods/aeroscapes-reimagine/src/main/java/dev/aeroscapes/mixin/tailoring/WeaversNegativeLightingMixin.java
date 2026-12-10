package dev.aeroscapes.mixin.tailoring;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.common.hash.Hashing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.Program;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShaderInstance.class)
abstract class WeaversNegativeLightingMixin {
  private static final String NEGATIVE_FRAGMENT = "vortylib:entity_negative";
  private static final String VORTYLIB_1_2_6_2_FRAGMENT_HASH =
      "5dae375d90abe278cd60d85a7a65cc72e9de73ddbede713c4cf32d196cd59e8c";

  @WrapOperation(
      method = "getOrCreate",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/mojang/blaze3d/shaders/Program;compileShader(Lcom/mojang/blaze3d/shaders/Program$Type;Ljava/lang/String;Ljava/io/InputStream;Ljava/lang/String;Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;)Lcom/mojang/blaze3d/shaders/Program;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Program aeroscapes$lightNegativeAfterInversion(
      Program.Type type,
      String name,
      InputStream source,
      String pack,
      GlslPreprocessor preprocessor,
      Operation<Program> compile)
      throws IOException {
    if (type != Program.Type.FRAGMENT || !NEGATIVE_FRAGMENT.equals(name))
      return compile.call(type, name, source, pack, preprocessor);
    byte[] shader = source.readAllBytes();
    if (VORTYLIB_1_2_6_2_FRAGMENT_HASH.equals(Hashing.sha256().hashBytes(shader).toString())) {
      // Invert the shaded material rather than the light, which turned the dye white in darkness.
      shader =
          new String(shader, UTF_8)
              .replace(
                  "color *= lightMapColor;\r\n    color.rgb = vec3(1.0) - color.rgb;",
                  "color.rgb = vec3(1.0) - color.rgb;\r\n    color *= lightMapColor;")
              .getBytes(UTF_8);
    }
    return compile.call(type, name, new ByteArrayInputStream(shader), pack, preprocessor);
  }
}
