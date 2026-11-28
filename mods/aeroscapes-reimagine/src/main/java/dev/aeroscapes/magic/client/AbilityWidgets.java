package dev.aeroscapes.magic.client;

import net.minecraft.client.gui.GuiGraphics;

final class AbilityWidgets {
  static final int TEXT = 0xffd6e0eb;
  static final int MUTED = 0xff92a9c3;
  static final int GOLD = 0xffe9c084;

  private AbilityWidgets() {}

  static void cooldownRing(
      GuiGraphics graphics, int centerX, int centerY, int radius, double progress) {
    int inside = (radius - 2) * (radius - 2);
    for (int y = -radius; y <= radius; y++) {
      for (int x = -radius; x <= radius; x++) {
        int squared = x * x + y * y;
        if (squared < inside || squared > radius * radius) continue;
        int color = AbilityWheelGeometry.clockwiseFraction(x, y) < progress ? GOLD : 0xff5a6d84;
        graphics.fill(centerX + x, centerY + y, centerX + x + 1, centerY + y + 1, color);
      }
    }
  }

  static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
    graphics.fill(x, y, x + width, y + height, 0xff111b29);
    graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xff3d536d);
    graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, 0xff1b2b3d);
    graphics.hLine(x + 7, x + Math.min(width - 7, 28), y + 4, 0xffb99a6c);
    graphics.hLine(x + Math.max(7, width - 28), x + width - 7, y + height - 5, 0xffb99a6c);
  }
}
