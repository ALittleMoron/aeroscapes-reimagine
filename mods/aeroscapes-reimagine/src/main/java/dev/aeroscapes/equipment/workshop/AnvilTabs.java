package dev.aeroscapes.equipment.workshop;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class AnvilTabs {
  private static final int WIDTH = 24;
  private static final int HEIGHT = 20;
  static final ResourceLocation FORGE_ICON =
      ResourceLocation.fromNamespaceAndPath("overgeared", "textures/item/smithing_hammer.png");
  private static final ResourceLocation REPAIR_ICON =
      ResourceLocation.fromNamespaceAndPath("tieredneo", "textures/gui/anvil_tab_icon.png");
  private static final ResourceLocation REFORGE_ICON =
      ResourceLocation.fromNamespaceAndPath("tieredneo", "textures/gui/reforge_tab_icon.png");

  private AnvilTabs() {}

  public static boolean hasTitle(Screen screen, String key) {
    return screen.getTitle().getContents() instanceof TranslatableContents title
        && title.getKey().equals(key);
  }

  @SubscribeEvent
  public static void onScreenInit(ScreenEvent.Init.Post event) {
    if (!UnifiedAnvil.workshopAvailable()
        || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
    int current;
    boolean stone = false;
    if (hasTitle(screen, UnifiedAnvil.REPAIR_TITLE)) {
      current = UnifiedAnvil.REPAIR_TAB;
    } else if (hasTitle(screen, UnifiedAnvil.REFORGE_TITLE)) {
      current = UnifiedAnvil.REFORGE_TAB;
    } else {
      var anchor = UnifiedAnvil.forgingAnchor(screen.getMenu());
      if (anchor == null) return;
      current = UnifiedAnvil.FORGE_TAB;
      stone = !UnifiedAnvil.isIronAnvil(anchor.getBlockState());
    }

    event.addListener(
        workshopTab(screen, 0, UnifiedAnvil.FORGE_TAB, current, "forge", FORGE_ICON, 16, false));
    event.addListener(
        workshopTab(screen, 1, UnifiedAnvil.REPAIR_TAB, current, "repair", REPAIR_ICON, 14, stone));
    event.addListener(
        workshopTab(
            screen, 2, UnifiedAnvil.REFORGE_TAB, current, "reforge", REFORGE_ICON, 14, stone));
  }

  private static IconTab workshopTab(
      AbstractContainerScreen<?> screen,
      int index,
      int id,
      int current,
      String label,
      ResourceLocation icon,
      int iconSize,
      boolean locked) {
    var name = Component.translatable("aeroscapes_reimagine.anvil.tab." + label);
    var tab =
        new IconTab(
            screen,
            index,
            name,
            icon,
            iconSize,
            id == current,
            ignored -> {
              var controller = Minecraft.getInstance().gameMode;
              if (controller != null)
                controller.handleInventoryButtonClick(screen.getMenu().containerId, id);
            });
    if (locked) {
      tab.active = false;
      tab.setTooltip(
          Tooltip.create(
              name.copy()
                  .append("\n")
                  .append(Component.translatable("aeroscapes_reimagine.anvil.iron_required"))));
    }
    return tab;
  }

  static final class IconTab extends Button {
    private final AbstractContainerScreen<?> screen;
    private final int index;
    private final ResourceLocation icon;
    private final int iconSize;
    private final boolean selected;

    IconTab(
        AbstractContainerScreen<?> screen,
        int index,
        Component name,
        ResourceLocation icon,
        int iconSize,
        boolean selected,
        OnPress onPress) {
      super(0, 0, WIDTH, HEIGHT, name, onPress, DEFAULT_NARRATION);
      this.screen = screen;
      this.index = index;
      this.icon = icon;
      this.iconSize = iconSize;
      this.selected = selected;
      setTooltip(Tooltip.create(name));
      updatePosition();
    }

    private void updatePosition() {
      setPosition(
          screen.getGuiLeft() + index * (WIDTH + 1), Math.max(0, screen.getGuiTop() - HEIGHT - 1));
    }

    @Override
    public boolean isHoveredOrFocused() {
      return selected || super.isHoveredOrFocused();
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      updatePosition();
      super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderString(GuiGraphics graphics, Font font, int color) {
      if (!active) graphics.setColor(0.6F, 0.6F, 0.6F, 1.0F);
      graphics.blit(
          icon,
          getX() + (WIDTH - iconSize) / 2,
          getY() + (HEIGHT - iconSize) / 2,
          0,
          0,
          iconSize,
          iconSize,
          iconSize,
          iconSize);
      if (!active) graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
  }
}
