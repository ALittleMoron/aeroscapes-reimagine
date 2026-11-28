package dev.aeroscapes.worldgen;

import static dev.aeroscapes.worldgen.AirborneExpedition.nativeState;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.PlayerRespawnLogic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

record StarterShipSite(BlockPos anchor, BlockPos winch, Map<BlockPos, BlockState> pier) {
  private static final int[] DISTANCES = {0, -8, 8, -16, 16, -24, 24, -32, 32};

  static StarterShipSite docked(ServerLevel level, BlockPos island) {
    for (int dz : DISTANCES) {
      for (int dx : DISTANCES) {
        var landing =
            PlayerRespawnLogic.getOverworldRespawnPos(
                level, island.getX() + dx, island.getZ() + dz);
        if (landing == null || Math.abs(landing.getY() - island.getY()) > 15) continue;
        for (int rise = 1; rise <= 6; rise++) {
          var candidate = nearLanding(level, landing, rise);
          if (candidate != null) return candidate;
        }
      }
    }
    return null;
  }

  static StarterShipSite free(
      ServerLevel level, NoiseBasedChunkGenerator generator, BlockPos island, BlockPos climate) {
    int towardX = climate.getX() < island.getX() ? -1 : 1;
    int towardZ = climate.getZ() < island.getZ() ? -1 : 1;
    int launchY = Math.min(island.getY(), 123) + 24;
    int generated = 0;
    var noise = level.getChunkSource().randomState();
    for (int radius = 48; radius <= 336 && generated < 6; radius += 48) {
      for (int dx : new int[] {towardX, 0, -towardX}) {
        for (int dz : new int[] {towardZ, 0, -towardZ}) {
          if ((dx == 0 && dz == 0) || generated == 6) continue;
          var anchor = island.offset(dx * radius, launchY - island.getY(), dz * radius);
          if (!level.getWorldBorder().isWithinBounds(anchor)
              || generator.getBaseHeight(
                      anchor.getX(), anchor.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, noise)
                  != level.getMinBuildHeight()) continue;
          generated++;
          if (hasOpenVoidBelow(level, anchor) && clearAirshipVolume(level, anchor))
            return new StarterShipSite(anchor, null, Map.of());
        }
      }
    }

    for (int dx : new int[] {towardX, -towardX}) {
      for (int dz : new int[] {towardZ, -towardZ}) {
        int x = island.getX() + dx * 48;
        int z = island.getZ() + dz * 48;
        int altitude = Math.max(launchY, surface(level, x, z) + 8);
        var anchor = new BlockPos(x, altitude, z);
        if (clearAirshipVolume(level, anchor)) return new StarterShipSite(anchor, null, Map.of());
      }
    }
    return null;
  }

  private static boolean hasOpenVoidBelow(ServerLevel level, BlockPos anchor) {
    for (int dx = -4; dx <= 4; dx++) {
      for (int dz = -7; dz <= 7; dz++) {
        if (surface(level, anchor.getX() + dx, anchor.getZ() + dz) != level.getMinBuildHeight())
          return false;
      }
    }
    return true;
  }

  private static int surface(ServerLevel level, int x, int z) {
    return level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15)
        + 1;
  }

  private static StarterShipSite nearLanding(ServerLevel level, BlockPos landing, int rise) {
    BlockPos anchor = landing.offset(-5 - rise, rise - 1, 2);
    if (!clearAirshipVolume(level, anchor)) return null;
    int deckHeight = anchor.getY();
    int approachZ = landing.getZ();
    Map<BlockPos, BlockState> pier = new LinkedHashMap<>();
    BlockPos winch = new BlockPos(anchor.getX() + 4, deckHeight + 1, approachZ - 1);
    for (int x = anchor.getX() + 4; x < landing.getX(); x++) {
      int depth = Math.max(0, x - (anchor.getX() + 5));
      BlockPos floor = new BlockPos(x, deckHeight - depth, approachZ);
      if (!clear(level, floor) || !clear(level, floor.above()) || !clear(level, floor.above(2)))
        return null;
      pier.put(
          floor,
          x == anchor.getX() + 4
              ? Blocks.SPRUCE_PLANKS.defaultBlockState()
              : Blocks.SPRUCE_STAIRS
                  .defaultBlockState()
                  .setValue(StairBlock.FACING, Direction.WEST));
      for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
        BlockPos shoulder = floor.relative(side);
        if (!clear(level, shoulder) || !clear(level, shoulder.above())) return null;
        pier.put(shoulder, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
        pier.put(
            shoulder.above(),
            shoulder.above().equals(winch)
                ? nativeState("simulated:rope_winch", "facing", "west", "axis_along_first", "false")
                : Blocks.SPRUCE_FENCE.defaultBlockState());
      }
    }
    for (int zOffset : new int[] {-1, 1}) {
      BlockPos below = new BlockPos(landing.getX() - 1, landing.getY() - 1, approachZ + zOffset);
      for (int depth = 0; depth < 6 && clear(level, below); depth++, below = below.below())
        pier.put(below, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
    }
    return new StarterShipSite(anchor, winch, pier);
  }

  private static boolean clearAirshipVolume(ServerLevel level, BlockPos anchor) {
    if (!level.getWorldBorder().isWithinBounds(anchor.offset(-5, 0, -8))
        || !level.getWorldBorder().isWithinBounds(anchor.offset(5, 0, 8))
        || level.isOutsideBuildHeight(anchor.getY() - 1)
        || level.isOutsideBuildHeight(anchor.getY() + 13)) return false;
    for (BlockPos position :
        BlockPos.betweenClosed(anchor.offset(-4, -1, -7), anchor.offset(4, 13, 7))) {
      if (!clear(level, position)) return false;
    }
    return true;
  }

  static boolean clear(ServerLevel level, BlockPos position) {
    BlockState state = level.getBlockState(position);
    return state.isAir() && state.getFluidState().isEmpty();
  }
}
