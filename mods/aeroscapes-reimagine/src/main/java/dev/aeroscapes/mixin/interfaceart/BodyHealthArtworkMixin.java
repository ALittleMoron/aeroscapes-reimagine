package dev.aeroscapes.mixin.interfaceart;

import dev.aeroscapes.interfaceart.AtlasPanelPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "sfiomn.legendarysurvivaloverhaul.client.screens.BodyHealthScreen", remap = false)
abstract class BodyHealthArtworkMixin {
  @Shadow private int leftPos;
  @Shadow private int topPos;
  @Shadow private int currentTutorialPage;

  @Inject(
      method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V",
              shift = At.Shift.AFTER),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$drawLabels(
      GuiGraphics graphics, int mouseX, int mouseY, float tickDelta, CallbackInfo callback) {
    if (!AtlasPanelPalette.bodyHealthLabelsReplaced()) return;
    aeroscapes$drawLabel(graphics, "title", 88, 12, 118);
    aeroscapes$drawLabel(graphics, "head", 87, 37, 38);
    aeroscapes$drawLabel(graphics, "arm", 42, 71, 34);
    aeroscapes$drawLabel(graphics, "arm", 133, 71, 34);
    aeroscapes$drawLabel(graphics, "leg", 54, 125, 36);
    aeroscapes$drawLabel(graphics, "leg", 121, 125, 36);
    aeroscapes$drawLabel(graphics, "foot", 54, 147, 36);
    aeroscapes$drawLabel(graphics, "foot", 121, 147, 36);
  }

  private void aeroscapes$drawLabel(GuiGraphics graphics, String key, int x, int y, int maxWidth) {
    var label = Component.translatable("aeroscapes_reimagine.body_health." + key);
    var font = Minecraft.getInstance().font;
    int width = font.width(label);
    float scale = Math.min(1, maxWidth / (float) Math.max(1, width));
    var pose = graphics.pose();
    pose.pushPose();
    pose.translate(leftPos + x, topPos + y, 0);
    pose.scale(scale, scale, 1);
    graphics.drawString(font, label, -width / 2, 0, 0xff30271e, false);
    pose.popPose();
  }

  @Inject(
      method = "renderTutorial(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V",
              ordinal = 0,
              shift = At.Shift.AFTER),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$drawTutorial(
      GuiGraphics graphics, int mouseX, int mouseY, float tickDelta, CallbackInfo callback) {
    if (!AtlasPanelPalette.bodyHealthTutorialReplaced()) return;
    int body = 0xffe0d8cd;
    int accent = 0xffefc56f;
    int heading = 0xfff4e5d2;
    switch (currentTutorialPage) {
      case 0 -> {
        aeroscapes$paragraph(graphics, "sleep", 10, 9, 98, 30, body);
        aeroscapes$paragraph(graphics, "treatment", 10, 44, 98, 30, body);
        aeroscapes$paragraph(graphics, "armor", 10, 111, 98, 32, body);
      }
      case 1 -> {
        aeroscapes$paragraph(graphics, "vulnerability", 42, 15, 68, 18, heading);
        aeroscapes$paragraph(graphics, "vulnerability_desc", 10, 38, 100, 30, body);
        aeroscapes$paragraph(graphics, "hard_falling", 42, 73, 68, 18, heading);
        aeroscapes$paragraph(graphics, "hard_falling_desc", 10, 95, 100, 22, body);
        aeroscapes$paragraph(graphics, "headache", 42, 120, 68, 18, heading);
        aeroscapes$paragraph(graphics, "headache_desc", 10, 141, 100, 18, body);
      }
      case 2 -> {
        aeroscapes$paragraph(graphics, "breakage", 10, 14, 98, 42, body);
        aeroscapes$paragraph(graphics, "broken_hearts", 10, 74, 98, 31, accent);
        aeroscapes$paragraph(graphics, "containers", 10, 132, 98, 27, body);
      }
      case 3 -> {
        aeroscapes$paragraph(graphics, "head_hits", 10, 28, 98, 41, body);
        aeroscapes$paragraph(graphics, "absorption", 10, 103, 98, 49, body);
      }
      case 4 -> {
        aeroscapes$paragraph(graphics, "full", 6, 38, 30, 10, heading);
        aeroscapes$paragraph(graphics, "hurt", 43, 38, 30, 10, heading);
        aeroscapes$paragraph(graphics, "dying", 77, 38, 37, 10, heading);
        aeroscapes$paragraph(graphics, "limb_recovery", 5, 55, 108, 27, body);
        aeroscapes$paragraph(graphics, "threshold", 32, 81, 80, 10, body);
        aeroscapes$paragraph(graphics, "configurable", 5, 92, 108, 9, heading);
        aeroscapes$paragraph(graphics, "heart_recovery", 5, 102, 108, 28, body);
        aeroscapes$paragraph(graphics, "balance", 5, 131, 108, 27, accent);
      }
      default -> {}
    }
  }

  private void aeroscapes$paragraph(
      GuiGraphics graphics, String key, int x, int y, int width, int height, int color) {
    var font = Minecraft.getInstance().font;
    var text = Component.translatable("aeroscapes_reimagine.body_health.tutorial." + key);
    var lines = font.split(text, width);
    if (lines.isEmpty()) return;
    float scale = Math.min(1, height / (float) (lines.size() * font.lineHeight));
    var pose = graphics.pose();
    pose.pushPose();
    pose.translate(leftPos + 176 + x, topPos + 3 + y, 0);
    pose.scale(scale, scale, 1);
    int baseline = 0;
    for (var line : lines) {
      graphics.drawString(font, line, 0, baseline, color, false);
      baseline += font.lineHeight;
    }
    pose.popPose();
  }
}
