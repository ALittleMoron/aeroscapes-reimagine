package dev.aeroscapes.mixin;

import net.neoforged.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.aetherianartificer.townstead.Townstead", remap = false)
abstract class TownsteadDedicatedServerMixin {
  @Inject(
      method = {
        "townstead$registerClientConfigScreen",
        "townstead$registerEmotePlaybackClear",
        "townstead$registerKeybinds",
        "townstead$registerHudOverlays",
        "townstead$registerScarfColor",
        "townstead$registerClientTooltipFactory",
        "townstead$registerBlockEntityRenderers",
        "townstead$registerAnimationReloadListener"
      },
      at = @At("HEAD"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$skipClientRegistration(CallbackInfo callback) {
    if (FMLEnvironment.dist.isDedicatedServer()) callback.cancel();
  }
}
