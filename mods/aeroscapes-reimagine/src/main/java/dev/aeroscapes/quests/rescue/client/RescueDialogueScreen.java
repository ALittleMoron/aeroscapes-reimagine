package dev.aeroscapes.quests.rescue.client;

import dev.aeroscapes.progression.client.AtlasProgressionWidgets;
import dev.aeroscapes.quests.rescue.RescueCamps;
import dev.aeroscapes.quests.rescue.RescueNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

public final class RescueDialogueScreen extends Screen {
  private final RescueNetwork.Dialogue dialogue;
  private int left;
  private int top;
  private int panelWidth;
  private int panelHeight;
  private boolean waiting;

  private RescueDialogueScreen(RescueNetwork.Dialogue dialogue) {
    super(text("title"));
    this.dialogue = dialogue;
  }

  public static void open(RescueNetwork.Dialogue dialogue) {
    var client = Minecraft.getInstance();
    if (client.player == null || !client.player.isAlive()) return;
    if (dialogue.replyTo() == null
        ? client.screen == null
        : client.screen instanceof RescueDialogueScreen previous
            && previous.waiting
            && dialogue.replyTo().equals(previous.dialogue.request())) {
      client.setScreen(new RescueDialogueScreen(dialogue));
    }
  }

  @Override
  protected void init() {
    panelWidth = Math.min(365, width - 12);
    panelHeight = Math.min(145, height - 12);
    left = (width - panelWidth) / 2;
    top = (height - panelHeight) / 2;
    addRenderableWidget(
        Button.builder(Component.literal("×"), ignored -> onClose())
            .bounds(left + panelWidth - 24, top + 7, 17, 17)
            .tooltip(Tooltip.create(CommonComponents.GUI_DONE))
            .build());
    var label =
        switch (dialogue.phase()) {
          case OFFER -> text("accept");
          case ACTIVE -> text("deliver");
          case RESOLVED, UNAVAILABLE -> CommonComponents.GUI_DONE;
        };
    var action =
        addRenderableWidget(
            Button.builder(
                    label,
                    button -> {
                      if (dialogue.phase() == RescueCamps.Phase.RESOLVED
                          || dialogue.phase() == RescueCamps.Phase.UNAVAILABLE) {
                        onClose();
                      } else {
                        waiting = true;
                        button.active = false;
                        PacketDistributor.sendToServer(
                            new RescueNetwork.Choose(dialogue.request()));
                      }
                    })
                .bounds(left + 10, top + panelHeight - 29, panelWidth - 20, 19)
                .build());
    action.active =
        !waiting
            && (dialogue.phase() != RescueCamps.Phase.ACTIVE
                || (dialogue.water() >= RescueCamps.WATER_COUNT
                    && dialogue.food() >= RescueCamps.FOOD_COUNT));
  }

  @Override
  public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    super.renderBackground(graphics, mouseX, mouseY, partialTick);
    AtlasProgressionWidgets.panel(graphics, left, top, panelWidth, panelHeight);
    graphics.drawString(font, title, left + 11, top + 12, 0xffe9c084, false);
    int y = top + 31;
    for (var line : font.split(details(), panelWidth - 22)) {
      if (y + 9 >= top + panelHeight - 34) break;
      graphics.drawString(font, line, left + 11, y, 0xffd6e0eb, false);
      y += 10;
    }
  }

  @Override
  public Component getNarrationMessage() {
    return title.copy().append("\n").append(details());
  }

  private Component details() {
    var water = RescueCamps.waterName();
    var food = Items.BREAD.getDescription();
    return switch (dialogue.phase()) {
      case OFFER ->
          text("offer")
              .append("\n\n")
              .append(
                  text("supplies", RescueCamps.WATER_COUNT, water, RescueCamps.FOOD_COUNT, food))
              .append("\n")
              .append(text("reward", RescueCamps.REWARD_COUNT, Items.EMERALD.getDescription()))
              .append("\n\n")
              .append(text("journal_after_accepting"));
      case ACTIVE ->
          text("accepted")
              .append("\n\n")
              .append(
                  text(
                      "progress",
                      Math.min(dialogue.water(), RescueCamps.WATER_COUNT),
                      RescueCamps.WATER_COUNT,
                      water,
                      Math.min(dialogue.food(), RescueCamps.FOOD_COUNT),
                      RescueCamps.FOOD_COUNT,
                      food));
      case RESOLVED -> text("resolved");
      case UNAVAILABLE -> text("unavailable");
    };
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  private static net.minecraft.network.chat.MutableComponent text(String key, Object... arguments) {
    return Component.translatable("aeroscapes_reimagine.rescue." + key, arguments);
  }
}
