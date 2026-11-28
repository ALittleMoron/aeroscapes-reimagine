package dev.aeroscapes.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;

final class LowIslandSpawn {
  private static final int[] OFFSETS = {0, -12, 12};

  private LowIslandSpawn() {}

  static List<BlockPos> candidates(IslandLayout layout, BlockPos origin, int radius) {
    List<BlockPos> result = new ArrayList<>();
    int size = IslandLayout.SMALL_CELL_SIZE;
    for (int x = Math.floorDiv(origin.getX() - radius, size) * size;
        x <= origin.getX() + radius;
        x += size) {
      for (int z = Math.floorDiv(origin.getZ() - radius, size) * size;
          z <= origin.getZ() + radius;
          z += size) {
        // Layer zero is below the ordinary safety floor. Layer three is the upper island tier.
        for (int layer = 1; layer <= 2; layer++) {
          var island = layout.smallIsland(x, z, layer);
          if (island == null || island.radius() < IslandFootprint.RADIUS) continue;
          for (int dx : OFFSETS) {
            for (int dz : OFFSETS) {
              BlockPos column = new BlockPos(island.centerX() + dx, 0, island.centerZ() + dz);
              if (distanceSquared(column, origin) <= radius * radius) result.add(column);
            }
          }
        }
      }
    }
    result.sort(
        Comparator.<BlockPos>comparingLong(column -> distanceSquared(column, origin))
            .thenComparingInt(BlockPos::getX)
            .thenComparingInt(BlockPos::getZ));
    return result;
  }

  private static long distanceSquared(BlockPos pos, BlockPos origin) {
    long dx = (long) pos.getX() - origin.getX();
    long dz = (long) pos.getZ() - origin.getZ();
    return dx * dx + dz * dz;
  }
}
