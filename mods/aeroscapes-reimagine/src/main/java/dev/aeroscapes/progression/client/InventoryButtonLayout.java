package dev.aeroscapes.progression.client;

import dev.aeroscapes.mixin.progression.InventoryLayoutAccess;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.joml.Vector2i;

public final class InventoryButtonLayout {
  private InventoryButtonLayout() {}

  public static ScreenRectangle rpgButton() {
    return new ScreenRectangle(63, 10, 10, 10);
  }

  public static ScreenRectangle nutrientsButton() {
    return button(0);
  }

  public static ScreenRectangle calendarButton() {
    return button(1);
  }

  public static ScreenRectangle creativeCalendarButton(int inventoryWidth) {
    return new ScreenRectangle(inventoryWidth - 18, 3, 12, 12);
  }

  public static Vector2i calendarTooltipPosition(
      int inventoryLeft, int inventoryTop, int textWidth) {
    // The text sits below the button rail and above the off-hand slot, clear of crafting.
    return new Vector2i(inventoryLeft + Math.max(29, 93 - textWidth), inventoryTop + 50);
  }

  public static void moveInventory(InventoryScreen screen, int left, AbstractWidget owner) {
    int delta = left - screen.getGuiLeft();
    if (delta == 0) return;
    ((InventoryLayoutAccess) screen).aeroscapes$leftPos(left);
    for (var child : screen.children()) {
      if (child instanceof AbstractWidget widget && widget != owner) {
        widget.setX(widget.getX() + delta);
      }
    }
  }

  public static ScreenRectangle button(int index) {
    return new ScreenRectangle(80, 8 + 13 * index, 12, 12);
  }
}
