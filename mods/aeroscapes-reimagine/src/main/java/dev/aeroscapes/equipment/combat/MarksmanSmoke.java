package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.races.ClassProgression;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

public final class MarksmanSmoke {
  private MarksmanSmoke() {}

  public static void register(IEventBus modBus) {
    SmokeArrows.useExternalPresentation(
        Component.translatable("item.aeroscapes_reimagine.smoke_arrow.tooltip"));
    modBus.addListener(MarksmanSmoke::creative);
  }

  private static void creative(BuildCreativeModeTabContentsEvent event) {
    if (event.getTabKey().equals(CreativeModeTabs.COMBAT)) event.accept(SmokeArrows.arrowItem());
  }

  static boolean mayShoot(ServerPlayer player) {
    if (player.hasInfiniteMaterials() || ClassProgression.hasTalent(player, "smoke_arrow"))
      return true;
    player.displayClientMessage(
        Component.translatable("aeroscapes_reimagine.smoke_arrow.talent_required"), true);
    return false;
  }
}
