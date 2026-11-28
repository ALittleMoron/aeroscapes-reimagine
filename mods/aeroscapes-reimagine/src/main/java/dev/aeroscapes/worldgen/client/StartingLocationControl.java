package dev.aeroscapes.worldgen.client;

import dev.aeroscapes.worldgen.IslandTerrain;
import dev.aeroscapes.worldgen.StartingLocation;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

public final class StartingLocationControl {
  private static final String KEY = "aeroscapes_reimagine.starting_location";
  private static final List<StartingLocation> LOCATIONS = List.of(StartingLocation.values());
  private static final List<StartingLocation> WITHOUT_STRUCTURES =
      Arrays.stream(StartingLocation.values())
          .filter(location -> !location.requiresStructures())
          .toList();

  private StartingLocationControl() {}

  public static void add(WorldCreationUiState state, GridLayout.RowHelper row) {
    var title = Component.translatable(KEY);
    var hint = Tooltip.create(Component.translatable(KEY + "_hint"));
    var placement = LinearLayout.horizontal().spacing(10);
    placement.addChild(new StringWidget(150, 20, title, Minecraft.getInstance().font).alignLeft());
    var selector =
        CycleButton.builder(StartingLocationControl::caption)
            .withValues(state::isGenerateStructures, WITHOUT_STRUCTURES, LOCATIONS)
            .withInitialValue(StartingLocation.ORDINARY_ISLAND)
            .displayOnlyValue()
            .withTooltip(ignored -> hint)
            .create(
                0, 0, 150, 20, title, (button, location) -> location.select(state.getGameRules()));
    placement.addChild(selector);
    row.addChild(placement, 2);
    refresh(state, selector);
    state.addListener(changed -> refresh(changed, selector));
  }

  private static void refresh(WorldCreationUiState state, CycleButton<StartingLocation> selector) {
    var preset = state.getWorldType().preset();
    boolean supported =
        !state.isDebug()
            && (preset == null || !preset.is(WorldPresets.FLAT))
            && state.getSettings().selectedDimensions().overworld()
                instanceof NoiseBasedChunkGenerator generator
            && IslandTerrain.supports(generator);
    var location = StartingLocation.selected(state.getGameRules());
    if (!supported || (!state.isGenerateStructures() && location.requiresStructures())) {
      location = StartingLocation.ORDINARY_ISLAND;
      location.select(state.getGameRules());
    }
    selector.setValue(location);
    selector.active = supported;
  }

  private static Component caption(StartingLocation location) {
    return Component.translatable(KEY + "." + location.name().toLowerCase(Locale.ROOT));
  }
}
