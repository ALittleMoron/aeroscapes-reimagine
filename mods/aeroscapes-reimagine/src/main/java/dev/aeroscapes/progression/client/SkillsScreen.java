package dev.aeroscapes.progression.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class SkillsScreen extends Screen {
  private final Screen parent;
  private int left, top, panelWidth, panelHeight;

  public SkillsScreen(Screen parent) {
    super(Component.translatable("aeroscapes_reimagine.progression.skills_button"));
    this.parent = parent;
  }

  @Override
  protected void init() {
    panelWidth = Math.min(280, width - 16);
    panelHeight = Math.min(310, height - 16);
    left = (width - panelWidth) / 2;
    top = (height - panelHeight) / 2;
    addRenderableWidget(
        new InventorySkillsPanel(left + 8, top + 27, panelWidth - 16, panelHeight - 59));
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_BACK, ignored -> onClose())
            .bounds(left + 8, top + panelHeight - 26, panelWidth - 16, 18)
            .build());
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.renderBackground(graphics, mouseX, mouseY, partialTick);
    AtlasProgressionWidgets.panel(graphics, left, top, panelWidth, panelHeight);
    graphics.drawCenteredString(font, title, width / 2, top + 11, 0xffe9c084);
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }
}
