package dev.aeroscapes.progression.client;

import com.dannyandson.nutritionalbalance.Config;
import com.dannyandson.nutritionalbalance.gui.NutrientButton;
import com.dannyandson.nutritionalbalance.network.GUITrigger;
import com.dannyandson.nutritionalbalance.network.ModNetworkHandler;
import dev.aeroscapes.inventory.InventoryNavigation;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import top.theillusivec4.curios.client.gui.CuriosScreen;

/** A stable inventory rail shared by the vanilla and Curios screens. */
@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class SkillsPanelButton extends ImageButton {
  private final AbstractContainerScreen<?> screen;
  private final ScreenRectangle placement;

  private SkillsPanelButton(
      AbstractContainerScreen<?> screen,
      ScreenRectangle placement,
      String sprite,
      Component title,
      OnPress action) {
    super(
        screen.getGuiLeft() + placement.left(),
        screen.getGuiTop() + placement.top(),
        placement.width(),
        placement.height(),
        new WidgetSprites(
            ResourceLocation.parse(sprite), ResourceLocation.parse(sprite + "_highlighted")),
        action,
        title);
    this.screen = screen;
    this.placement = placement;
    setTooltip(Tooltip.create(title));
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void addToInventory(ScreenEvent.Init.Post event) {
    if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
        || !(screen instanceof InventoryScreen || screen instanceof CuriosScreen)) return;
    if (ModList.get().isLoaded("nutritionalbalance")) {
      for (var child : List.copyOf(event.getListenersList())) {
        if (child instanceof NutrientButton) event.removeListener(child);
      }
    }
    if (ModList.get().isLoaded("nutritionalbalance") && Config.NUTRIENT_BUTTON_ENABLED.get()) {
      event.addListener(
          new SkillsPanelButton(
              screen,
              InventoryButtonLayout.nutrientsButton(),
              "aeroscapes_reimagine:skills/nutrients",
              Component.translatable("aeroscapes_reimagine.progression.nutrients_button"),
              button -> {
                if (InventoryNavigation.openInventory())
                  ModNetworkHandler.sendToServer(new GUITrigger());
              }));
    }
  }

  public static void closeRecipeBook(InventoryScreen inventory) {
    var book = inventory.getRecipeBookComponent();
    if (book.isVisible()) {
      book.toggleVisibility();
      InventoryButtonLayout.moveInventory(
          inventory, book.updateScreenPosition(inventory.width, inventory.getXSize()), null);
    }
  }

  @Override
  public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    setPosition(screen.getGuiLeft() + placement.left(), screen.getGuiTop() + placement.top());
    super.renderWidget(graphics, mouseX, mouseY, partialTick);
  }
}
