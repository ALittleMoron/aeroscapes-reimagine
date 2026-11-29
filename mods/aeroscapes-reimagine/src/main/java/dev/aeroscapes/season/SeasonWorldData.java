package dev.aeroscapes.season;

import com.teamtea.eclipticseasons.api.util.EclipticUtil;
import com.teamtea.eclipticseasons.common.core.SolarHolders;
import com.teamtea.eclipticseasons.common.core.solar.SolarDataManager;
import com.teamtea.eclipticseasons.config.CommonConfig;
import dev.aeroscapes.worldgen.AeroscapesReimagine;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

public final class SeasonWorldData {
  private static final int DAY_TICKS = 24_000;
  private static final int VANILLA_NIGHT_PHASE = 13_000;

  private SeasonWorldData() {}

  public static void select(GameRules rules, StartingSeason season) {
    rules.getRule(AeroscapesReimagine.STARTING_SEASON).set(season.ordinal(), null);
  }

  public static void initialize(ServerLevel level, SolarDataManager calendar) {
    if (level.dimension() != Level.OVERWORLD) return;
    int selection = level.getGameRules().getInt(AeroscapesReimagine.STARTING_SEASON);
    var seasons = StartingSeason.values();
    if (selection >= 0 && selection < seasons.length) {
      calendar.setSolarTermsDay(seasons[selection].firstTerm * calendar.getSolarTermLastingDays());
    }
  }

  public static void bringOnNight(MinecraftServer server) {
    ServerLevel level = server.overworld();
    int phase = VANILLA_NIGHT_PHASE;
    if (ModList.get().isLoaded("eclipticseasons")) {
      var calendar = SolarHolders.getSaveData(level);
      if (calendar != null) {
        if (calendar.isValidDimension() && CommonConfig.Season.daylightChange.get()) {
          int nightLength = DAY_TICKS - calendar.getSolarTerm().getDayTime();
          // The vanilla target is one twelfth of the way through the night.
          phase = EclipticUtil.getNightTime(level) + Math.ceilDiv(nightLength, 12);
        }
        // A backward phase jump would otherwise count as dawn in Ecliptic's saved calendar.
        calendar.setSolarTermsTicks(phase);
      }
    }
    long dayTime = level.getDayTime();
    level.setDayTime(dayTime - Math.floorMod(dayTime, DAY_TICKS) + phase);
    level.updateSkyBrightness();
    server.forceTimeSynchronization();
  }

  public enum StartingSeason {
    SPRING(0),
    SUMMER(6),
    AUTUMN(12),
    WINTER(18);

    private final int firstTerm;

    StartingSeason(int firstTerm) {
      this.firstTerm = firstTerm;
    }
  }
}
