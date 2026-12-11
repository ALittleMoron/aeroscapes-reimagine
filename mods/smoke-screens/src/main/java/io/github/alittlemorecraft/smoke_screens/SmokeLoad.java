package io.github.alittlemorecraft.smoke_screens;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

enum SmokeLoad implements StringRepresentable {
  SMALL_SHORT("small_short", 2.5F, 8),
  SMALL_MEDIUM("small_medium", 2.5F, 12),
  SMALL_LONG("small_long", 2.5F, 16),
  MEDIUM_SHORT("medium_short", 3.5F, 8),
  MEDIUM_MEDIUM("medium_medium", 3.5F, 12),
  LARGE_SHORT("large_short", 4.5F, 8);

  static final Codec<SmokeLoad> CODEC = StringRepresentable.fromEnum(SmokeLoad::values);
  private final String id;
  private final float radius;
  private final int seconds;

  SmokeLoad(String id, float radius, int seconds) {
    this.id = id;
    this.radius = radius;
    this.seconds = seconds;
  }

  @Override
  public String getSerializedName() {
    return id;
  }

  float radius() {
    return radius;
  }

  int seconds() {
    return seconds;
  }

  static SmokeLoad saved(String id) {
    for (SmokeLoad load : values()) {
      if (load.id.equals(id)) return load;
    }
    return SMALL_SHORT;
  }
}
