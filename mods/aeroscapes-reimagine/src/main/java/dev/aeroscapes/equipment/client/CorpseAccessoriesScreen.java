package dev.aeroscapes.equipment.client;

import com.mojang.authlib.GameProfile;
import de.maxhenkel.corpse.entities.DummyPlayer;
import de.maxhenkel.corpse.gui.CorpseContainerBase;
import dev.aeroscapes.recovery.CorpseAccessories;
import dev.aeroscapes.recovery.CorpseAccessories.SavedSlot;
import dev.aeroscapes.recovery.CorpseAccessories.Snapshot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.common.inventory.CurioStacksHandler;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class CorpseAccessoriesScreen {
  private static final int ICON = 18;
  private static final int CHARACTER_HEIGHT = 83;
  private static final Map<CorpseContainerBase, Preview> PREVIEWS = new WeakHashMap<>();
  private static final Component TITLE =
      Component.translatable("gui.aeroscapes_reimagine.corpse_accessories");

  private CorpseAccessoriesScreen() {}

  private record Preview(DummyPlayer player, List<ItemStack> items) {}

  public static void receive(Snapshot snapshot) {
    var minecraft = Minecraft.getInstance();
    if (minecraft.level == null
        || minecraft.player == null
        || !(minecraft.player.containerMenu instanceof CorpseContainerBase menu)
        || menu.containerId != snapshot.menuId()) return;
    if (snapshot.items().isEmpty()) {
      PREVIEWS.remove(menu);
      return;
    }
    var corpse = menu.getCorpse();
    if (corpse == null) return;
    var profile =
        new GameProfile(corpse.getCorpseUUID().orElse(new UUID(0, 0)), corpse.getCorpseName());
    var dummy =
        new DummyPlayer(minecraft.level, profile, corpse.getEquipment(), corpse.getCorpseModel());
    CuriosApi.getCuriosInventory(dummy)
        .ifPresent(
            inventory -> {
              var saved = new HashMap<SavedSlot, ItemStack>();
              var sizes = new HashMap<String, Integer>();
              for (var stack : snapshot.items()) {
                var location = CorpseAccessories.savedSlot(stack);
                if (location == null) continue;
                saved.putIfAbsent(location, stack);
                sizes.merge(location.identifier(), location.index() + 1, Math::max);
              }
              Map<String, ICurioStacksHandler> slots = new HashMap<>();
              sizes.forEach(
                  (identifier, size) ->
                      slots.put(
                          identifier,
                          new CurioStacksHandler(
                              inventory,
                              identifier,
                              size,
                              true,
                              true,
                              false,
                              ICurio.DropRule.DEFAULT)));
              inventory.setCurios(slots);
              saved.forEach(
                  (location, stack) -> {
                    var slot = slots.get(location.identifier());
                    var target = location.cosmetic() ? slot.getCosmeticStacks() : slot.getStacks();
                    target.setStackInSlot(location.index(), stack.copy());
                  });
              slots.forEach(
                  (identifier, slot) -> {
                    var renders = slot.getRenders();
                    for (int index : snapshot.hiddenSlots().getIntArray(identifier))
                      if (index >= 0 && index < renders.size()) renders.set(index, false);
                  });
            });
    PREVIEWS.put(menu, new Preview(dummy, snapshot.items()));
  }

  @SubscribeEvent
  public static void afterMenuRender(ScreenEvent.Render.Post event) {
    if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
        || !ModList.get().isLoaded("corpsecurioscompat")
        || !(screen.getMenu() instanceof CorpseContainerBase menu)) return;
    var preview = PREVIEWS.get(menu);
    int width = Math.min(98, screen.getGuiLeft() - 9);
    if (preview == null || width < ICON * 2 + 4) return;
    int x = screen.getGuiLeft() - width - 5;
    int y = Math.max(4, screen.getGuiTop());
    int columns = (width - 8) / ICON;
    int visible = Math.min(preview.items().size(), columns * 4);
    int height = CHARACTER_HEIGHT + ((visible + columns - 1) / columns) * ICON + 7;
    var graphics = event.getGuiGraphics();
    var font = Minecraft.getInstance().font;
    graphics.fill(x, y, x + width, y + height, 0xff222222);
    graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xffc6c6c6);
    int titleWidth = font.width(TITLE);
    float labelScale = Math.min(1, (float) (width - 8) / Math.max(1, titleWidth));
    var pose = graphics.pose();
    pose.pushPose();
    pose.translate(x + (width - titleWidth * labelScale) / 2, y + 5, 0);
    pose.scale(labelScale, labelScale, 1);
    graphics.drawString(font, TITLE, 0, 0, 0xff303030, false);
    pose.popPose();
    graphics.fill(x + 4, y + 16, x + width - 4, y + CHARACTER_HEIGHT, 0xff252932);
    InventoryScreen.renderEntityInInventoryFollowsAngle(
        graphics,
        x + 4,
        y + 16,
        x + width - 4,
        y + CHARACTER_HEIGHT,
        31,
        0,
        0.17f,
        -0.07f,
        preview.player());
    int firstIcon = x + (width - columns * ICON) / 2;
    int mouseX = event.getMouseX();
    int mouseY = event.getMouseY();
    ItemStack hovered = ItemStack.EMPTY;
    for (int index = 0; index < visible; index++) {
      int iconX = firstIcon + (index % columns) * ICON;
      int iconY = y + CHARACTER_HEIGHT + 4 + (index / columns) * ICON;
      var stack = preview.items().get(index);
      graphics.fill(iconX, iconY, iconX + 17, iconY + 17, 0xff777777);
      graphics.renderItem(stack, iconX + 1, iconY + 1);
      if (mouseX >= iconX && mouseX < iconX + 17 && mouseY >= iconY && mouseY < iconY + 17)
        hovered = stack;
    }
    if (!hovered.isEmpty()) graphics.renderTooltip(font, hovered, mouseX, mouseY);
  }
}
