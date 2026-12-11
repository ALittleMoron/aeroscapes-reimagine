package dev.aeroscapes.sky;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class WhaleEncounterConfig {
  public static final String FILE_NAME = "aeroscapes-whales.toml";
  public static final ModConfigSpec SPEC;
  public static final ModConfigSpec.BooleanValue SPAWN_ENABLED;
  public static final ModConfigSpec.IntValue SPAWN_INTERVAL_TICKS;
  public static final ModConfigSpec.DoubleValue SPAWN_CHANCE;
  private static final ModConfigSpec.IntValue MAX_NEARBY_WHALES;
  private static final ModConfigSpec.IntValue NEARBY_WHALE_RADIUS;
  private static final ModConfigSpec.BooleanValue RESTRICT_TO_OCEAN;
  private static final ModConfigSpec.BooleanValue SPAWN_OVER_VOID;
  private static final ModConfigSpec.IntValue SPAWN_HEIGHT_MIN;
  private static final ModConfigSpec.IntValue SPAWN_HEIGHT_MAX;
  private static final ModConfigSpec.IntValue SPAWN_DISTANCE_MIN;
  private static final ModConfigSpec.IntValue SPAWN_DISTANCE_MAX;
  private static final ModConfigSpec.BooleanValue DESPAWN_ENABLED;
  private static final ModConfigSpec.IntValue IMMEDIATE_DESPAWN_DISTANCE;
  private static final ModConfigSpec.BooleanValue FORCE_PERSISTENT;

  static {
    var builder = new ModConfigSpec.Builder();
    builder.push("spawning");
    SPAWN_ENABLED = builder.define("spawnEnabled", true);
    SPAWN_INTERVAL_TICKS = builder.defineInRange("spawnIntervalTicks", 1200, 20, 24_000);
    SPAWN_CHANCE = builder.defineInRange("spawnChance", .35, 0, 1);
    MAX_NEARBY_WHALES = builder.defineInRange("maxNearbyWhales", 1, -1, 32);
    NEARBY_WHALE_RADIUS = builder.defineInRange("nearbyWhaleRadius", 192, 16, 256);
    RESTRICT_TO_OCEAN = builder.define("restrictToOceanBiome", false);
    SPAWN_OVER_VOID = builder.define("spawnOverVoid", true);
    SPAWN_HEIGHT_MIN = builder.defineInRange("spawnHeightMin", 12, 0, 128);
    SPAWN_HEIGHT_MAX = builder.defineInRange("spawnHeightMax", 24, 0, 128);
    SPAWN_DISTANCE_MIN = builder.defineInRange("spawnDistanceMin", 56, 4, 128);
    SPAWN_DISTANCE_MAX = builder.defineInRange("spawnDistanceMax", 72, 4, 128);
    builder.pop().push("despawn");
    DESPAWN_ENABLED = builder.define("despawnEnabled", true);
    IMMEDIATE_DESPAWN_DISTANCE = builder.defineInRange("immediateDespawnDistance", 128, 16, 512);
    FORCE_PERSISTENT = builder.define("forcePersistent", false);
    builder.pop();
    SPEC = builder.build();
  }

  private WhaleEncounterConfig() {}

  public static double spawnChance() {
    return SPAWN_CHANCE.get();
  }

  public static int maxNearbyWhales() {
    return MAX_NEARBY_WHALES.get();
  }

  static int nearbyWhaleRadius() {
    return NEARBY_WHALE_RADIUS.get();
  }

  static boolean restrictToOcean() {
    return RESTRICT_TO_OCEAN.get();
  }

  static boolean spawnOverVoid() {
    return SPAWN_OVER_VOID.get();
  }

  public static int spawnHeightMin() {
    return SPAWN_HEIGHT_MIN.get();
  }

  public static int spawnHeightMax() {
    return Math.max(spawnHeightMin(), SPAWN_HEIGHT_MAX.get());
  }

  static int spawnDistanceMin() {
    return SPAWN_DISTANCE_MIN.get();
  }

  static int spawnDistanceMax() {
    return Math.max(spawnDistanceMin(), SPAWN_DISTANCE_MAX.get());
  }

  static int despawnRadius() {
    return DESPAWN_ENABLED.get() ? IMMEDIATE_DESPAWN_DISTANCE.get() : -1;
  }

  static boolean forcePersistent() {
    return FORCE_PERSISTENT.get();
  }
}
