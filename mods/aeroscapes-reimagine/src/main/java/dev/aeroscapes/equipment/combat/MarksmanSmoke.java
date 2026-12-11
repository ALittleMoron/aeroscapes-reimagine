package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.races.ClassProgression;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import io.github.alittlemorecraft.smoke_screens.SmokeItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class MarksmanSmoke {
  private MarksmanSmoke() {}

  public static void register() {
    SmokeArrows.useExternalArrowHint(
        Component.translatable("item.aeroscapes_reimagine.smoke_arrow.tooltip"));
    SmokeItems.useExternalBombPolicy(
        MarksmanSmoke::mayUse,
        Component.translatable("item.aeroscapes_reimagine.smoke_bomb.tooltip"));
  }

  static boolean mayUse(ServerPlayer player) {
    if (player.hasInfiniteMaterials() || ClassProgression.hasTalent(player, "smoke_arrow"))
      return true;
    player.displayClientMessage(
        Component.translatable("aeroscapes_reimagine.smoke_arrow.talent_required"), true);
    return false;
  }
}
