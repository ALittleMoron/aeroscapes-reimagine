package dev.aeroscapes.mixin.interfaceart;

import dev.aeroscapes.interfaceart.AtlasPanelPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.mcreator.luminousnether.client.gui.PottergeistGUIScreen", remap = false)
abstract class PottergeistInventoryArtworkMixin {
  @Inject(
      method = "renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V",
      at = @At("TAIL"),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$drawInventoryLabel(
      GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo callback) {
    if (!AtlasPanelPalette.pottergeistInventoryLabelReplaced()) return;
    // The native inventory inset starts at container-local y=66.
    graphics.drawString(
        Minecraft.getInstance().font,
        Component.translatable("container.inventory"),
        8,
        72,
        0xff303844,
        false);
  }
}
