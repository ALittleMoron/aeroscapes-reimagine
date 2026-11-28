package dev.aeroscapes.inventory;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;
import top.theillusivec4.curios.common.network.client.CPacketOpenVanilla;

public final class InventoryNavigation {
  private InventoryNavigation() {}

  public static boolean openInventory() {
    var client = Minecraft.getInstance();
    var player = activePlayer(client);
    if (player == null) {
      client.setScreen(null);
      return false;
    }
    var previous = player.containerMenu;
    if (previous instanceof CuriosContainer) {
      ItemStack carried = previous.getCarried();
      previous.setCarried(ItemStack.EMPTY);
      player.containerMenu = player.inventoryMenu;
      client.setScreen(new InventoryScreen(player));
      player.inventoryMenu.setCarried(carried);
      PacketDistributor.sendToServer(new CPacketOpenVanilla(carried));
    } else {
      if (previous != player.inventoryMenu) player.closeContainer();
      client.setScreen(new InventoryScreen(player));
    }
    return true;
  }

  public static void returnTo(@Nullable Screen parent) {
    if (parent == null) {
      openInventory();
      return;
    }
    var client = Minecraft.getInstance();
    client.setScreen(activePlayer(client) == null ? null : parent);
  }

  @Nullable
  private static LocalPlayer activePlayer(Minecraft client) {
    var player = client.player;
    return client.level != null && player != null && player.isAlive() && !player.isRemoved()
        ? player
        : null;
  }
}
