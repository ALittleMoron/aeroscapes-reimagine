package dev.aeroscapes.races.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.network.chat.Component;

final class CharacterDescriptionWidget extends FittingMultiLineTextWidget {
  CharacterDescriptionWidget(
      int x, int y, int width, int height, Component description, Font font) {
    super(x, y, width, height, description, font);
  }

  @Override
  protected void renderBorder(GuiGraphics graphics, int x, int y, int width, int height) {
    if (isFocused()) graphics.renderOutline(x, y, width, height, 0xff627b96);
  }
}
