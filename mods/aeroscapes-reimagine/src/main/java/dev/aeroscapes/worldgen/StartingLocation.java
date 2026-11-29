package dev.aeroscapes.worldgen;

import java.util.Arrays;
import net.minecraft.world.level.GameRules;

public enum StartingLocation {
  ORDINARY_ISLAND(0, false),
  MOUNTAIN_ISLAND(1, false),
  LOW_ISLAND(2, false),
  LAND_VILLAGE(3, true),
  RUINED_COLONY(7, true),
  DOCKED_SHIP(5, false),
  FREE_SHIP(6, false);

  private final int ruleValue;
  private final boolean requiresStructures;

  StartingLocation(int ruleValue, boolean requiresStructures) {
    this.ruleValue = ruleValue;
    this.requiresStructures = requiresStructures;
  }

  public boolean requiresStructures() {
    return requiresStructures;
  }

  public static StartingLocation selected(GameRules gameRules) {
    return fromRule(
        gameRules.getInt(AeroscapesReimagine.STARTING_LOCATION),
        gameRules.getBoolean(AeroscapesReimagine.LARGE_STARTING_ISLAND));
  }

  static StartingLocation fromRule(int value, boolean legacyMountain) {
    if (value == -1 && legacyMountain) return MOUNTAIN_ISLAND;
    return Arrays.stream(values())
        .filter(location -> location.ruleValue == value)
        .findFirst()
        .orElse(ORDINARY_ISLAND);
  }

  public void select(GameRules gameRules) {
    gameRules.getRule(AeroscapesReimagine.STARTING_LOCATION).set(ruleValue, null);
  }
}
