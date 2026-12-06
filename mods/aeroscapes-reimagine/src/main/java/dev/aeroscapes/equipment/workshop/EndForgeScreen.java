package dev.aeroscapes.equipment.workshop;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class EndForgeScreen extends AbstractContainerScreen<EndForgeMenu> {
  private static final String MOD_ID = "aeroscapes_reimagine";
  private static final String GUI = "container.aeroscapes_reimagine.end_forge";
  private static final ResourceLocation INVENTORY =
      ResourceLocation.withDefaultNamespace("textures/gui/container/anvil.png");
  private static final ResourceLocation END_ICON =
      ResourceLocation.withDefaultNamespace("textures/item/ender_eye.png");
  private Button previous;
  private Button next;

  public EndForgeScreen(EndForgeMenu menu, Inventory inventory, Component title) {
    super(menu, inventory, title);
  }

  @Override
  protected void init() {
    super.init();
    addRenderableWidget(
        new AnvilTabs.IconTab(
            this,
            0,
            Component.translatable(GUI + ".back"),
            AnvilTabs.FORGE_ICON,
            16,
            false,
            button -> send(EndForgeMenu.WORKSHOP)));
    previous =
        addRenderableWidget(
            Button.builder(Component.literal("<"), button -> send(EndForgeMenu.PREVIOUS))
                .bounds(leftPos + 108, topPos + 20, 18, 18)
                .build());
    next =
        addRenderableWidget(
            Button.builder(Component.literal(">"), button -> send(EndForgeMenu.NEXT))
                .bounds(leftPos + 150, topPos + 20, 18, 18)
                .build());
  }

  private void send(int button) {
    if (minecraft != null && minecraft.gameMode != null) {
      minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }
  }

  @Override
  protected void containerTick() {
    super.containerTick();
    previous.active = next.active = menu.alternatives() > 1;
  }

  @Override
  public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.render(graphics, mouseX, mouseY, partialTick);
    renderTooltip(graphics, mouseX, mouseY);
  }

  @Override
  protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    int color = 0xebeef5;
    graphics.drawString(font, title, 8, 6, color, false);
    graphics.drawString(font, playerInventoryTitle, 8, 72, color, false);
    if (menu.alternatives() > 1) {
      String index = (menu.selection() + 1) + "/" + menu.alternatives();
      graphics.drawCenteredString(font, index, 138, 25, color);
    }
    if (menu.getSlot(0).getItem().isEmpty()) {
      graphics.drawString(font, Component.translatable(GUI + ".material"), 23, 60, color, false);
    }
  }

  @Override
  protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
    graphics.blit(INVENTORY, leftPos, topPos, 0, 0, imageWidth, imageHeight);
    graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 71, 0xff233247);
    for (int x : new int[] {26, 53, 80, 134}) {
      graphics.fill(leftPos + x - 1, topPos + 44, leftPos + x + 17, topPos + 62, 0xff526985);
      graphics.fill(leftPos + x, topPos + 45, leftPos + x + 16, topPos + 61, 0xff34435b);
    }
    graphics.drawString(font, "→", leftPos + 110, topPos + 49, 0xffd7be8d, false);
  }

  @EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT)
  public static final class Registration {
    private Registration() {}

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
      if (net.neoforged.fml.ModList.get().isLoaded("betterend")) {
        event.register(EndForge.MENU.get(), EndForgeScreen::new);
      }
    }
  }

  @EventBusSubscriber(modid = MOD_ID, value = Dist.CLIENT)
  public static final class WorkshopButton {
    private WorkshopButton() {}

    @SubscribeEvent
    public static void attach(ScreenEvent.Init.Post event) {
      if (!net.neoforged.fml.ModList.get().isLoaded("betterend")
          || !(event.getScreen() instanceof AbstractContainerScreen<?> screen)
          || UnifiedAnvil.forgingAnchor(screen.getMenu()) == null) return;
      event.addListener(
          new AnvilTabs.IconTab(
              screen,
              3,
              Component.translatable(GUI),
              END_ICON,
              16,
              false,
              button ->
                  PacketDistributor.sendToServer(new EndForge.Open(screen.getMenu().containerId))));
    }
  }
}
