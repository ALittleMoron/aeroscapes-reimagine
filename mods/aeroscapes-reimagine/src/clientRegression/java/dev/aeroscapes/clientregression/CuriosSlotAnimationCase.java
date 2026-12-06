package dev.aeroscapes.clientregression;

import java.lang.reflect.Field;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.client.gui.CuriosScreen;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import top.theillusivec4.curios.common.network.client.CPacketOpenCurios;

final class CuriosSlotAnimationCase {
  private static final ResourceLocation BOOK =
      ResourceLocation.parse("irons_spellbooks:copper_spell_book");

  private CuriosSlotAnimationCase() {}

  static void add(ClientTest test) {

    test.fixture("moving-ship");
    test.step("Prepare a spellbook", () -> test.command("give @s " + BOOK));
    test.await(
        "Spellbook arrived in inventory",
        () ->
            test.game.player.inventoryMenu.slots.stream()
                .anyMatch(slot -> slot.getItem().getItemHolder().is(BOOK)));
    test.step(
        "Open Curios",
        () -> PacketDistributor.sendToServer(new CPacketOpenCurios(ItemStack.EMPTY)));
    test.await("Curios menu opened", () -> test.screen(CuriosScreen.class));
    test.step(
        "Pick up the spellbook and place it in an accessory slot",
        () -> {
          var menu = test.game.player.containerMenu;
          var source =
              menu.slots.stream()
                  .filter(
                      slot ->
                          !(slot instanceof CurioSlot) && slot.getItem().getItemHolder().is(BOOK))
                  .findFirst()
                  .orElseThrow();
          var destination =
              menu.slots.stream()
                  .filter(slot -> slot instanceof CurioSlot curio && !curio.isCosmetic())
                  .filter(
                      slot -> slot.isActive() && !slot.hasItem() && slot.mayPlace(source.getItem()))
                  .findFirst()
                  .orElseThrow();
          test.game.gameMode.handleInventoryMouseClick(
              menu.containerId, source.index, 0, ClickType.PICKUP, test.game.player);
          test.game.gameMode.handleInventoryMouseClick(
              menu.containerId, destination.index, 0, ClickType.PICKUP, test.game.player);
        });
    test.await(
        "Equipped spellbook is present in the current Curios menu",
        45,
        () -> equippedBook(test) != null);
    test.await(
        "Curios finished rendering the equipped item",
        45,
        () -> {
          var slot = equippedBook(test);
          return slot != null && animationFinished(slot);
        });
    test.step("Close Curios", () -> test.game.player.closeContainer());
    test.check(
        "Accessory slot rendering state does not persist into the hotbar",
        () -> renderingSlot() == null);
  }

  private static Slot equippedBook(ClientTest test) {
    return test.game.player.containerMenu.slots.stream()
        .filter(slot -> slot instanceof CurioSlot curio && !curio.isCosmetic())
        .filter(slot -> slot.getItem().getItemHolder().is(BOOK))
        .findFirst()
        .orElse(null);
  }

  private static boolean animationFinished(Slot slot) {
    try {
      return renderingSlot() == null
          && (float)
                  Class.forName("xyz.trivaxy.tia.Animated")
                      .getMethod("getAnimationProgress")
                      .invoke(slot)
              == 0.0f;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Cannot measure Tiny Item Animations slot scale", failure);
    }
  }

  private static Object renderingSlot() {
    try {
      Field field =
          Class.forName("xyz.trivaxy.tia.MixinInjects").getDeclaredField("currentlyRenderingSlot");
      field.setAccessible(true);
      return field.get(null);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Cannot read Tiny Item Animations render state", failure);
    }
  }
}
