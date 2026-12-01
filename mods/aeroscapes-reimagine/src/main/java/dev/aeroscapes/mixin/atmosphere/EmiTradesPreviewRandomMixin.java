package dev.aeroscapes.mixin.atmosphere;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "moe.prwk.emitrades.EMITradesPlugin", remap = false)
abstract class EmiTradesPreviewRandomMixin {
  @Redirect(
      method = {"lambda$register$3", "lambda$register$5"},
      at =
          @At(
              value = "FIELD",
              target =
                  "Lnet/minecraft/client/multiplayer/ClientLevel;random:Lnet/minecraft/util/RandomSource;"),
      require = 2)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static RandomSource aeroscapes$previewRandom(ClientLevel level) {
    // EMI builds previews on its reload worker; the level's RNG belongs to the render thread.
    return RandomSource.create();
  }
}
