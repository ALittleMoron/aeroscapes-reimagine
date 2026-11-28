package dev.aeroscapes.progression.emi;

import dev.aeroscapes.season.client.SeasonCalendarPanel;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.widget.Bounds;
import java.util.function.Consumer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.client.gui.CuriosScreen;

/** Preserves EMI favorites outside the occupied inventory panel. */
@EmiEntrypoint
public final class SkillPanelEmiPlugin implements EmiPlugin {
  @Override
  public void register(EmiRegistry registry) {
    registry.addExclusionArea(InventoryScreen.class, SkillPanelEmiPlugin::addExclusions);
    registry.addExclusionArea(
        CreativeModeInventoryScreen.class, SkillPanelEmiPlugin::addExclusions);
    if (ModList.get().isLoaded("curios")) {
      registry.addExclusionArea(CuriosScreen.class, SkillPanelEmiPlugin::addExclusions);
    }
  }

  private static void addExclusions(Screen screen, Consumer<Bounds> area) {
    for (var child : screen.children()) {
      if (child instanceof SeasonCalendarPanel panel) {
        var bounds = panel.exclusion();
        if (bounds != null) {
          area.accept(new Bounds(bounds.left(), bounds.top(), bounds.width(), bounds.height()));
        }
      }
    }
  }
}
