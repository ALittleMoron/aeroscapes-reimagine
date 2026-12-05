package dev.aeroscapes.mixin.season;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "vazkii.patchouli.common.book.Book", remap = false)
abstract class SeasonsChronicleCoverMixin {
  @Unique
  private static final ResourceLocation aeroscapes$CHRONICLE =
      ResourceLocation.fromNamespaceAndPath("eclipticseasons", "seasons_chronicle");

  @Shadow @Final public ResourceLocation id;
  @Shadow @Final public String version;

  @Inject(
      method = "getSubtitle()Lnet/minecraft/network/chat/MutableComponent;",
      at = @At("RETURN"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$localizeChronicleEdition(
      CallbackInfoReturnable<MutableComponent> callback) {
    if (!aeroscapes$CHRONICLE.equals(id)) return;
    int edition;
    try {
      edition = Integer.parseInt(version);
    } catch (NumberFormatException exception) {
      return;
    }
    if (edition <= 0) return;
    callback.setReturnValue(
        Component.translatableWithFallback(
            "aeroscapes_reimagine.seasons_chronicle.edition",
            "%s",
            callback.getReturnValue(),
            edition));
  }
}
