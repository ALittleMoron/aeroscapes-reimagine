package dev.aeroscapes.equipment.tailoring;

import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades.ItemsForEmeralds;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import xox.labvorty.weaversparadise.init.WeaversParadiseItems;

final class TailoringSupplies {
  private TailoringSupplies() {}

  static void register() {
    NeoForge.EVENT_BUS.addListener(TailoringSupplies::addShepherdSupplies);
  }

  private static void addShepherdSupplies(VillagerTradesEvent event) {
    if (event.getType() != VillagerProfession.SHEPHERD) return;
    event
        .getTrades()
        .get(1)
        .add(new ItemsForEmeralds(WeaversParadiseItems.WOOL_SPOOL.get(), 1, 2, 8, 1));
    event
        .getTrades()
        .get(2)
        .add(new ItemsForEmeralds(WeaversParadiseItems.WOOL_CLOTH.get(), 2, 1, 6, 5));
  }
}
