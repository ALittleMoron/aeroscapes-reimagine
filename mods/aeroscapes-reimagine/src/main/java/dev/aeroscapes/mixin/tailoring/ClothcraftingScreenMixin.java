package dev.aeroscapes.mixin.tailoring;

import dev.aeroscapes.equipment.ReforgeProfiles;
import dev.aeroscapes.equipment.tailoring.SewingStitches;
import dev.aeroscapes.equipment.tailoring.TailoringNetwork;
import dev.aeroscapes.equipment.tailoring.TailoringNetwork.Requirement;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xox.labvorty.weaversparadise.gui.screen.ClothcraftingScreen;
import xox.labvorty.weaversparadise.init.WeaversParadiseKeyMappings;

@Pseudo
@Mixin(targets = "xox.labvorty.weaversparadise.gui.screen.ClothcraftingScreen", remap = false)
abstract class ClothcraftingScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
  @Shadow private ImageButton startMinigame;
  @Shadow private ImageButton claimItems;

  @Shadow
  protected abstract void renderMiniGame(
      GuiGraphics graphics, float partialTick, int mouseX, int mouseY);

  @Shadow private String pretypeOne;
  @Shadow private String pretypeTwo;
  @Shadow private String pretypeThree;
  @Shadow private String pretypeFour;
  @Shadow private String pretypeFive;
  @Shadow private String previewL1One;
  @Shadow private String previewL1Two;
  @Shadow private String previewL1Three;
  @Shadow private String previewL1Four;
  @Shadow private String previewL1Five;
  @Shadow private String previewL2One;
  @Shadow private String previewL2Two;
  @Shadow private String previewL2Three;
  @Shadow private String previewL2Four;
  @Shadow private String previewL2Five;
  @Shadow private String previewL3One;
  @Shadow private String previewL3Two;
  @Shadow private String previewL3Three;
  @Shadow private String previewL3Four;
  @Shadow private String previewL3Five;
  @Shadow private String previewL4One;
  @Shadow private String previewL4Two;
  @Shadow private String previewL4Three;
  @Shadow private String previewL4Four;
  @Shadow private String previewL4Five;
  @Shadow private String inputOne;
  @Shadow private String inputTwo;
  @Shadow private String inputThree;
  @Shadow private String inputFour;
  @Shadow private String inputFive;

  @Unique private Button aeroscapes$sew;
  @Unique private Button aeroscapes$quick;
  @Unique private Button aeroscapes$take;
  @Unique private int aeroscapes$lastScore;

  protected ClothcraftingScreenMixin(
      AbstractContainerMenu menu, Inventory inventory, Component title) {
    super(menu, inventory, title);
  }

  @Inject(method = "init", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$addWorkshopActions(CallbackInfo callback) {
    removeWidget(startMinigame);
    removeWidget(claimItems);
    aeroscapes$sew = addRenderableWidget(aeroscapes$button("sew", 5, TailoringNetwork.SEW));
    aeroscapes$quick = addRenderableWidget(aeroscapes$button("quick", 62, TailoringNetwork.QUICK));
    aeroscapes$take = addRenderableWidget(aeroscapes$button("take", 119, TailoringNetwork.TAKE));
  }

  @Inject(method = "containerTick", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$useServerOrder(CallbackInfo callback) {
    callback.cancel();
    var state = aeroscapes$status();
    int score = state == null ? 0 : state.score();
    if (score > aeroscapes$lastScore && minecraft != null) {
      minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME, 1));
    }
    aeroscapes$lastScore = score;
  }

  @Inject(method = "render", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$renderWorkshop(
      GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo callback) {
    callback.cancel();
    var state = aeroscapes$status();
    boolean running = state != null && state.ticks() > 0;
    boolean completed = state != null && state.sew() == Requirement.TAKE;
    aeroscapes$sew.visible = !running && !completed;
    aeroscapes$quick.visible = !running && !completed;
    aeroscapes$take.visible = !running && completed;
    if (running) {
      aeroscapes$projectStitches(state);
      ClothcraftingScreen.updateData(
          state.ticks(), state.score(), true, List.of(), ItemStack.EMPTY);
      renderMiniGame(graphics, partialTick, mouseX, mouseY);
      return;
    }
    ClothcraftingScreen.updateData(0, 0, false, List.of(), ItemStack.EMPTY);
    aeroscapes$sew.active = state != null && state.sew() == Requirement.READY;
    aeroscapes$quick.active = state != null && state.quick() == Requirement.READY;
    aeroscapes$take.active = state != null && state.sew() == Requirement.TAKE;
    if (state != null) {
      aeroscapes$sew.setTooltip(aeroscapes$tooltip(state.sew()));
      aeroscapes$quick.setTooltip(aeroscapes$tooltip(state.quick()));
    }
    super.render(graphics, mouseX, mouseY, partialTick);
    if (state != null && !completed && !aeroscapes$quick.active) {
      var reason = state.sew() == Requirement.READY ? state.quick() : state.sew();
      var lines = font.split(aeroscapes$reason(reason), 157);
      for (int i = 0; i < lines.size(); i++) {
        graphics.drawCenteredString(
            font, lines.get(i), leftPos + 88, topPos + 73 + i * 9, 0xfff6eee0);
      }
    }
    if (completed && !state.result().isEmpty()) {
      int x = leftPos + 79;
      int y = topPos + 47;
      graphics.renderItem(state.result(), x, y);
      var title = font.split(state.result().getHoverName(), 148);
      graphics.drawCenteredString(font, title.getFirst(), leftPos + 88, topPos + 66, 0xfff6eee0);
      String grade = ReforgeProfiles.basePath(state.result());
      if (!grade.isEmpty()) {
        var quality = Component.translatable("aeroscapes_reimagine:" + grade + ".label");
        graphics.drawCenteredString(font, quality, leftPos + 88, topPos + 79, 0xfff6eee0);
      }
      if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
        graphics.renderTooltip(font, state.result(), mouseX, mouseY);
      }
    }
    renderTooltip(graphics, mouseX, mouseY);
  }

  @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$sewStitch(
      int key, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> callback) {
    var state = aeroscapes$status();
    if (state == null || state.ticks() <= 0 || key == 256) return;
    int direction = -1;
    if (key == WeaversParadiseKeyMappings.MINIGAME_UP_BUTTON.getKey().getValue()) direction = 0;
    else if (key == WeaversParadiseKeyMappings.MINIGAME_LEFT_BUTTON.getKey().getValue())
      direction = 1;
    else if (key == WeaversParadiseKeyMappings.MINIGAME_DOWN_BUTTON.getKey().getValue())
      direction = 2;
    else if (key == WeaversParadiseKeyMappings.MINIGAME_RIGHT_BUTTON.getKey().getValue())
      direction = 3;
    if (direction >= 0) aeroscapes$send(TailoringNetwork.FIRST_DIRECTION + direction);
    callback.setReturnValue(true);
  }

  @Unique
  private void aeroscapes$projectStitches(TailoringNetwork.Status state) {
    long rows = state.directions();
    pretypeOne = aeroscapes$direction(rows, 0);
    pretypeTwo = aeroscapes$direction(rows, 1);
    pretypeThree = aeroscapes$direction(rows, 2);
    pretypeFour = aeroscapes$direction(rows, 3);
    pretypeFive = aeroscapes$direction(rows, 4);
    previewL1One = aeroscapes$direction(rows, 5);
    previewL1Two = aeroscapes$direction(rows, 6);
    previewL1Three = aeroscapes$direction(rows, 7);
    previewL1Four = aeroscapes$direction(rows, 8);
    previewL1Five = aeroscapes$direction(rows, 9);
    previewL2One = aeroscapes$direction(rows, 10);
    previewL2Two = aeroscapes$direction(rows, 11);
    previewL2Three = aeroscapes$direction(rows, 12);
    previewL2Four = aeroscapes$direction(rows, 13);
    previewL2Five = aeroscapes$direction(rows, 14);
    previewL3One = aeroscapes$direction(rows, 15);
    previewL3Two = aeroscapes$direction(rows, 16);
    previewL3Three = aeroscapes$direction(rows, 17);
    previewL3Four = aeroscapes$direction(rows, 18);
    previewL3Five = aeroscapes$direction(rows, 19);
    previewL4One = aeroscapes$direction(rows, 20);
    previewL4Two = aeroscapes$direction(rows, 21);
    previewL4Three = aeroscapes$direction(rows, 22);
    previewL4Four = aeroscapes$direction(rows, 23);
    previewL4Five = aeroscapes$direction(rows, 24);
    inputOne = state.entered() > 0 ? pretypeOne : "";
    inputTwo = state.entered() > 1 ? pretypeTwo : "";
    inputThree = state.entered() > 2 ? pretypeThree : "";
    inputFour = state.entered() > 3 ? pretypeFour : "";
    inputFive = state.entered() > 4 ? pretypeFive : "";
  }

  @Unique
  private static String aeroscapes$direction(long rows, int index) {
    return switch (SewingStitches.directionAt(rows, index)) {
      case 0 -> "UP";
      case 1 -> "LEFT";
      case 2 -> "DOWN";
      default -> "RIGHT";
    };
  }

  @Unique
  private TailoringNetwork.Status aeroscapes$status() {
    return ((TailoringNetwork.ClientStatus) menu).aeroscapes$tailoringStatus();
  }

  @Unique
  private Button aeroscapes$button(String name, int x, int action) {
    return Button.builder(
            Component.translatable("aeroscapes_reimagine.tailoring." + name),
            button -> aeroscapes$send(action))
        .bounds(leftPos + x, topPos + 97, 52, 20)
        .build();
  }

  @Unique
  private void aeroscapes$send(int action) {
    PacketDistributor.sendToServer(new TailoringNetwork.Action(menu.containerId, action));
  }

  @Unique
  private static Tooltip aeroscapes$tooltip(Requirement requirement) {
    return requirement == Requirement.READY || requirement == Requirement.TAKE
        ? null
        : Tooltip.create(aeroscapes$reason(requirement));
  }

  @Unique
  private static Component aeroscapes$reason(Requirement requirement) {
    return Component.translatable(
        "aeroscapes_reimagine.tailoring.requirement."
            + requirement.name().toLowerCase(Locale.ROOT));
  }
}
