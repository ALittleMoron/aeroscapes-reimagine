package dev.aeroscapes.quests.rescue;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

public final class RescueCamps {
  public static final int WATER_COUNT = 1;
  public static final int FOOD_COUNT = 2;
  public static final int REWARD_COUNT = 3;
  private static final ResourceLocation WATER =
      ResourceLocation.fromNamespaceAndPath("legendarysurvivaloverhaul", "purified_water_bottle");

  private RescueCamps() {}

  public static void register(IEventBus bus) {
    RescueResident.register(bus);
    RescueProgress.register(bus);
    bus.addListener(RescueNetwork::register);
  }

  public enum Phase {
    OFFER,
    ACTIVE,
    RESOLVED,
    UNAVAILABLE
  }

  record Supplies(int water, int food) {
    boolean sufficient() {
      return water >= WATER_COUNT && food >= FOOD_COUNT;
    }
  }

  static Supplies supplies(ServerPlayer player) {
    var inventory = player.getInventory();
    return new Supplies(
        BuiltInRegistries.ITEM.getOptional(WATER).map(inventory::countItem).orElse(0),
        inventory.countItem(Items.BREAD));
  }

  static Phase phase(ServerPlayer player, BlockPos site, @Nullable UUID acceptance) {
    if (RescueProgress.completed(player, site)) return Phase.RESOLVED;
    if (!BuiltInRegistries.ITEM.containsKey(WATER)) return Phase.UNAVAILABLE;
    return acceptance == null ? Phase.OFFER : Phase.ACTIVE;
  }

  static void deliver(ServerPlayer player, BlockPos site, UUID acceptance) {
    var water = BuiltInRegistries.ITEM.getOptional(WATER).orElse(null);
    var inventory = player.getInventory();
    if (water == null
        || !supplies(player).sufficient()
        || !RescueProgress.complete(player, site, acceptance)) return;
    take(inventory, water, WATER_COUNT);
    take(inventory, Items.BREAD, FOOD_COUNT);
    inventory.setChanged();
    ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Items.EMERALD, REWARD_COUNT));
  }

  private static void take(Inventory inventory, Item item, int remaining) {
    for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
      var slotStack = inventory.getItem(slot);
      if (!slotStack.is(item)) continue;
      int count = Math.min(remaining, slotStack.getCount());
      slotStack.shrink(count);
      remaining -= count;
    }
  }

  public static Component waterName() {
    return BuiltInRegistries.ITEM
        .getOptional(WATER)
        .map(Item::getDescription)
        .orElseGet(() -> Component.translatable("aeroscapes_reimagine.rescue.water"));
  }
}
