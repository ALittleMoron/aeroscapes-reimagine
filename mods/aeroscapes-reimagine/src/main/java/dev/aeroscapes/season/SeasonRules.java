package dev.aeroscapes.season;

import com.teamtea.eclipticseasons.api.EclipticSeasonsApi;
import com.teamtea.eclipticseasons.api.event.CanPlantGrowEvent;
import com.teamtea.eclipticseasons.common.core.crop.CropGrowthHandler;
import com.teamtea.eclipticseasons.config.CommonConfig;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

public final class SeasonRules {
  private SeasonRules() {}

  public static boolean available() {
    return ModList.get().isLoaded("eclipticseasons");
  }

  public static Optional<CalendarDate> calendar(Level level) {
    if (!available()) return Optional.empty();
    var api = EclipticSeasonsApi.getInstance();
    if (!api.isSeasonEnabled(level)) return Optional.empty();
    int daysPerTerm = api.getLastingDaysOfEachTerm(level);
    return Optional.of(
        new CalendarDate(Math.floorMod(api.getSolarDays(level), 24 * daysPerTerm), daysPerTerm));
  }

  public static boolean canGrow(Level level, BlockPos pos, BlockState state, boolean fertilized) {
    if (!available() || !EclipticSeasonsApi.getInstance().isSeasonEnabled(level)) return true;
    if (fertilized) {
      if (!CommonConfig.Crop.restrictBoneMeal.get()) return true;
      var growth =
          new BonemealEvent(null, level, pos, state, new ItemStack(Items.BONE_MEAL)) {
            @Override
            public boolean isValidBonemealTarget() {
              // AgriCraft has already accepted the fertilizer for the real crop-stick state.
              return true;
            }
          };
      CropGrowthHandler.beforeCropGrowUp(growth);
      return !growth.isCanceled();
    }
    var growth = new CanPlantGrowEvent(level, pos, state);
    CropGrowthHandler.beforeCropGrowUp(growth);
    return growth.getResult() != CropGrowEvent.Pre.Result.DO_NOT_GROW;
  }

  public record CalendarDate(int dayOfYear, int daysPerTerm) {}
}
