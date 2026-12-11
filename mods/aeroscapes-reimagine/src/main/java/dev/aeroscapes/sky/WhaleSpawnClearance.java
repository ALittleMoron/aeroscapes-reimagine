package dev.aeroscapes.sky;

import io.github.alittlemorecraft.sky_fauna.SkyWhale;
import io.github.alittlemorecraft.sky_fauna.WhaleVariant;
import net.minecraft.server.level.ServerLevel;

public final class WhaleSpawnClearance {
  private WhaleSpawnClearance() {}

  public static boolean clear(ServerLevel level, SkyWhale whale) {
    return clear(level, whale, whale.getVariant());
  }

  public static boolean clear(ServerLevel level, SkyWhale whale, WhaleVariant form) {
    return whale.hasFlightClearance(level, whale.position(), whale.getYRot(), form);
  }
}
