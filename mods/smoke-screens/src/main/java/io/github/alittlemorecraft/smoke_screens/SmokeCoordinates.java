package io.github.alittlemorecraft.smoke_screens;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

public final class SmokeCoordinates {
  private SmokeCoordinates() {}

  static Vec3 impact(Level level, BlockHitResult hit) {
    // Sable also stores the face direction in the plot's local coordinates.
    return world(level, hit.getLocation().relative(hit.getDirection(), 0.25));
  }

  public static Vec3 world(Level level, Vec3 position) {
    return ModList.get().isLoaded("sable") ? SableProjection.world(level, position) : position;
  }

  private static final class SableProjection {
    private static Vec3 world(Level level, Vec3 position) {
      return dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level, position);
    }
  }
}
