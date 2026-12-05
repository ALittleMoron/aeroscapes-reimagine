package dev.aeroscapes.mixin.atmosphere;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "dev.emi.emi.runtime.EmiReloadManager", remap = false)
public abstract class EmiReloadStepLanguageMixin {
  @ModifyVariable(
      method = "step(Lnet/minecraft/network/chat/Component;J)V",
      at = @At("HEAD"),
      argsOnly = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Invoked by the exact EMI reload hook.
  private static Component aeroscapes$translateProgress(Component original) {
    if (!(original.getContents() instanceof PlainTextContents literal)) return original;
    String message = literal.text();
    String key =
        switch (message) {
          case "Starting Reload" -> "aeroscapes_reimagine.emi_reload.start";
          case "Clearing data" -> "aeroscapes_reimagine.emi_reload.clear";
          case "Processing tags" -> "aeroscapes_reimagine.emi_reload.tags";
          case "Constructing index" -> "aeroscapes_reimagine.emi_reload.index_build";
          case "Baking index" -> "aeroscapes_reimagine.emi_reload.index_bake";
          case "Registering late recipes" -> "aeroscapes_reimagine.emi_reload.late_recipes";
          case "Baking recipes" -> "aeroscapes_reimagine.emi_reload.recipes";
          case "Baking search" -> "aeroscapes_reimagine.emi_reload.search";
          case "Finishing up" -> "aeroscapes_reimagine.emi_reload.finish";
          case "Waiting for JEI to finish..." -> "aeroscapes_reimagine.emi_reload.jei_wait";
          case "Loading information from JEI..." ->
              "aeroscapes_reimagine.emi_reload.jei_information";
          case "Processing JEI stacks..." -> "aeroscapes_reimagine.emi_reload.jei_stacks";
          case "Processing JEI subtypes..." -> "aeroscapes_reimagine.emi_reload.jei_subtypes";
          case "Processing JEI recipes..." -> "aeroscapes_reimagine.emi_reload.jei_recipes";
          case "Loading JEI data for " -> "aeroscapes_reimagine.emi_reload.jei_category";
          default -> null;
        };
    MutableComponent translated;
    if (key != null) {
      translated = Component.translatableWithFallback(key, message);
    } else if (message.startsWith("Initializing plugin from ")) {
      translated =
          Component.translatableWithFallback(
              "aeroscapes_reimagine.emi_reload.plugin_initializing",
              "Initializing plugin from %s",
              message.substring("Initializing plugin from ".length()));
    } else if (message.startsWith("Loading plugin from ")) {
      translated =
          Component.translatableWithFallback(
              "aeroscapes_reimagine.emi_reload.plugin_loading",
              "Loading plugin from %s",
              message.substring("Loading plugin from ".length()));
    } else {
      return original;
    }
    translated.setStyle(original.getStyle());
    original.getSiblings().forEach(translated::append);
    return translated;
  }
}
