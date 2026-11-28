package dev.aeroscapes.season.client;

import dev.aeroscapes.progression.client.InventoryButtonLayout;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.resources.ResourceLocation;

final class SeasonCalendarButton extends ImageButton {
  private static final WidgetSprites SPRITES =
      new WidgetSprites(
          ResourceLocation.parse("aeroscapes_reimagine:skills/calendar"),
          ResourceLocation.parse("aeroscapes_reimagine:skills/calendar_highlighted"));
  private final AbstractContainerScreen<?> screen;

  SeasonCalendarButton(AbstractContainerScreen<?> screen) {
    super(
        InventoryButtonLayout.calendarButton().width(),
        InventoryButtonLayout.calendarButton().height(),
        SPRITES,
        ignored -> SeasonClient.toggle(screen),
        SeasonClient.text("calendar"));
    this.screen = screen;
    update();
  }

  void update() {
    var position =
        screen instanceof CreativeModeInventoryScreen
            ? InventoryButtonLayout.creativeCalendarButton(screen.getXSize())
            : InventoryButtonLayout.calendarButton();
    visible = screen instanceof InventoryScreen || !SeasonClient.recipeBookVisible(screen);
    setPosition(screen.getGuiLeft() + position.left(), screen.getGuiTop() + position.top());
  }

  @Override
  public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    update();
    super.renderWidget(graphics, mouseX, mouseY, partialTick);
    if (isHovered() && !SeasonClient.compactOpen()) {
      var font = Minecraft.getInstance().font;
      graphics.renderTooltip(
          font,
          List.of(getMessage().getVisualOrderText()),
          (width, height, mouseLeft, mouseTop, tooltipWidth, tooltipHeight) ->
              screen instanceof CreativeModeInventoryScreen || tooltipWidth > 64
                  ? DefaultTooltipPositioner.INSTANCE.positionTooltip(
                      width, height, mouseLeft, mouseTop, tooltipWidth, tooltipHeight)
                  : InventoryButtonLayout.calendarTooltipPosition(
                      screen.getGuiLeft(), screen.getGuiTop(), tooltipWidth),
          mouseX,
          mouseY);
    }
  }
}
