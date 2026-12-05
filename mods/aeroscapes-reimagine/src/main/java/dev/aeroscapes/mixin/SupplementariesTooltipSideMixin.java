package dev.aeroscapes.mixin;

import net.neoforged.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "net.mehvahdjukaar.supplementaries.integration.ShulkerBoxTooltipCompat",
    remap = false)
abstract class SupplementariesTooltipSideMixin {
  @Inject(
      method =
          "registerProviders(Lcom/misterpemodder/shulkerboxtooltip/api/provider/PreviewProviderRegistry;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/misterpemodder/shulkerboxtooltip/api/provider/PreviewProviderRegistry;register(Lnet/minecraft/resources/ResourceLocation;Lcom/misterpemodder/shulkerboxtooltip/api/provider/PreviewProvider;[Lnet/minecraft/world/item/Item;)V",
              ordinal = 0,
              shift = At.Shift.AFTER),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$keepClientPreviewProvidersOnClient(CallbackInfo callback) {
    // The safe provider is common. The sack and lunch basket providers load client renderers.
    if (FMLEnvironment.dist.isDedicatedServer()) callback.cancel();
  }
}
