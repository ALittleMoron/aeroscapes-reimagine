package dev.aeroscapes.season.client;

import dev.aeroscapes.season.SeasonRules;
import dev.aeroscapes.season.SeasonWorldData;
import dev.aeroscapes.season.SeasonWorldData.StartingSeason;
import dev.aeroscapes.worldgen.AeroscapesReimagine;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;

public final class StartingSeasonControl {
  private static final String KEY = "aeroscapes_reimagine.season.starting_season";
  private static final StartingSeason[] SEASONS = StartingSeason.values();

  private StartingSeasonControl() {}

  public static void add(WorldCreationUiState state, GridLayout.RowHelper row) {
    if (!SeasonRules.available()) return;
    var title = Component.translatable(KEY);
    var hint = Tooltip.create(Component.translatable(KEY + "_hint"));
    var placement = LinearLayout.horizontal().spacing(10);
    placement.addChild(new StringWidget(150, 20, title, Minecraft.getInstance().font).alignLeft());
    var selector =
        CycleButton.builder(StartingSeasonControl::caption)
            .withValues(SEASONS)
            .withInitialValue(selected(state))
            .displayOnlyValue()
            .withTooltip(ignored -> hint)
            .create(
                0,
                0,
                150,
                20,
                title,
                (button, season) -> SeasonWorldData.select(state.getGameRules(), season));
    selector.active = !state.isDebug();
    placement.addChild(selector);
    row.addChild(placement, 2);
    state.addListener(
        changed -> {
          selector.setValue(selected(changed));
          selector.active = !changed.isDebug();
        });
  }

  static Component caption(StartingSeason season) {
    return Component.translatable(
        "info.eclipticseasons.environment.season." + season.name().toLowerCase(Locale.ROOT));
  }

  private static StartingSeason selected(WorldCreationUiState state) {
    int selection = state.getGameRules().getInt(AeroscapesReimagine.STARTING_SEASON);
    // An untouched rule retains the server-configured starting term until a player chooses.
    return selection >= 0 && selection < SEASONS.length
        ? SEASONS[selection]
        : StartingSeason.SPRING;
  }
}
