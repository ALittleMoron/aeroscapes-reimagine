package dev.aeroscapes.season;

import com.teamtea.eclipticseasons.common.core.solar.SolarDataManager;
import dev.aeroscapes.worldgen.AeroscapesReimagine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

public final class SeasonWorldData {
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
