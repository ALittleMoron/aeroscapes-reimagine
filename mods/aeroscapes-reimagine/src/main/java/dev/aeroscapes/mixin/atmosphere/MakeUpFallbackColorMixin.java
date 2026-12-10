package dev.aeroscapes.mixin.atmosphere;

import static java.nio.charset.StandardCharsets.ISO_8859_1;

import com.google.common.hash.Hashing;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.nio.file.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.ShaderPack", remap = false)
abstract class MakeUpFallbackColorMixin {
  private static final String ARCHIVE = "/MakeUp-UltraFast-9.6.zip!/shaders";
  private static final String PROPERTIES_HASH =
      "969cc8683af4f6c896957b4af1960a91832ebdbce0d1810b11cf9604e4bc75cb";

  @ModifyReturnValue(
      method = "readProperties(Ljava/nio/file/Path;Ljava/lang/String;)Ljava/lang/String;",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static String aeroscapes$useMakeUpSceneColor(String source, Path root, String name) {
    if (source == null
        || !"shaders.properties".equals(name)
        || !"jar".equals(root.getFileSystem().provider().getScheme())
        || !root.toUri().getSchemeSpecificPart().endsWith(ARCHIVE)
        || !PROPERTIES_HASH.equals(Hashing.sha256().hashString(source, ISO_8859_1).toString()))
      return source;
    // MakeUp reads entity and hand color from colortex1 instead of Iris's default colortex0.
    return source + "\nfallbackTex=1\n";
  }
}
