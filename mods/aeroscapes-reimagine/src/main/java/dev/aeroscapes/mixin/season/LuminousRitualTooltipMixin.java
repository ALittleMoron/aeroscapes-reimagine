package dev.aeroscapes.mixin.season;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.mcreator.luminousnether.client.gui.RitualGUIScreen", remap = false)
abstract class LuminousRitualTooltipMixin {
  @Redirect(
      method = "render",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // The client screen invokes this callback.
  private MutableComponent aeroscapes$localizeRitualTooltip(String source) {
    String ritual =
        switch (source) {
          case "Cast Ritual!" -> "cast";
          case "Ritual of Chance" -> "chance";
          case "Ritual of Cleansing" -> "cleansing";
          case "Ritual of Experience" -> "experience";
          case "Ritual of Health" -> "health";
          case "Ritual of Luck" -> "luck";
          case "Ritual of Mending" -> "mending";
          case "Ritual of Night" -> "night";
          case "Ritual of Perception" -> "perception";
          case "Ritual of Sanctuary" -> "sanctuary";
          case "Ritual of Saturation" -> "saturation";
          default -> null;
        };
    return ritual == null
        ? Component.literal(source)
        : Component.translatableWithFallback(
            "aeroscapes_reimagine.luminous.ritual." + ritual, source);
  }
}
