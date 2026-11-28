package dev.aeroscapes.races.client;

import dev.aeroscapes.progression.client.InventoryButtonLayout;
import dev.aeroscapes.races.CharacterClass;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import top.theillusivec4.curios.client.gui.CuriosScreen;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class InventoryRaceButton extends ImageButton {
  private static final ScreenRectangle PLACEMENT = InventoryButtonLayout.rpgButton();
  private static final WidgetSprites SPRITES =
      new WidgetSprites(
          ResourceLocation.parse("aeroscapes_race_visuals:race_card"),
          ResourceLocation.parse("aeroscapes_race_visuals:race_card_highlighted"));
  private final AbstractContainerScreen<?> screen;
  @Nullable private RaceClient.Profile shownProfile;

  private InventoryRaceButton(AbstractContainerScreen<?> screen) {
    super(
        PLACEMENT.width(),
        PLACEMENT.height(),
        SPRITES,
        button -> RaceVisuals.openFromInventory(),
        RaceVisuals.text("rpg_menu"));
    this.screen = screen;
    setTooltip(Tooltip.create(RaceVisuals.text("rpg_menu_hint")));
    update();
  }

  private void update() {
    setPosition(screen.getGuiLeft() + PLACEMENT.left(), screen.getGuiTop() + PLACEMENT.top());
    var player = Minecraft.getInstance().player;
    var profile = player == null ? null : RaceClient.profile(player.getUUID());
    active = profile != null;
    if (profile != null && profile.complete() && !profile.equals(shownProfile)) {
      setTooltip(
          Tooltip.create(
              RaceVisuals.text("rpg_menu")
                  .append("\n")
                  .append(
                      CharacterDetails.identity(
                          profile.race(), profile.characterClass(), profile.profession()))
                  .append("\n")
                  .append(RaceVisuals.text("rpg_menu_hint"))));
    } else if ((profile == null || !profile.complete())
        && shownProfile != null
        && shownProfile.complete()) {
      setTooltip(Tooltip.create(RaceVisuals.text("rpg_menu_hint")));
    }
    shownProfile = profile;
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void initialize(ScreenEvent.Init.Post event) {
    if (CharacterClass.creationAvailable()
        && (event.getScreen() instanceof InventoryScreen
            || ModList.get().isLoaded("curios") && event.getScreen() instanceof CuriosScreen)) {
      event.addListener(new InventoryRaceButton((AbstractContainerScreen<?>) event.getScreen()));
    }
  }

  @Override
  public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    update();
    super.renderWidget(graphics, mouseX, mouseY, partialTick);
  }
}
