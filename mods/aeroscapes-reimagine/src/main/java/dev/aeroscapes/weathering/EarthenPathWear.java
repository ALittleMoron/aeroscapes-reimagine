package dev.aeroscapes.weathering;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

public final class EarthenPathWear {
  private static final TagKey<Block> FOUNDATIONS =
      BlockTags.create(
          ResourceLocation.fromNamespaceAndPath(
              "aeroscapes_reimagine", "earthen_path_foundations"));

  private EarthenPathWear() {}

  public static void step(
      ServerLevel level, BlockPos position, BlockState state, ServerPlayer player) {
    Block next;
    int chance;
    if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)) {
      next = Blocks.DIRT_PATH;
      chance = 128;
    } else if (state.is(Blocks.DIRT_PATH)) {
      next = Blocks.COARSE_DIRT;
      chance = 256;
    } else {
      return;
    }

    if (!level.getBlockState(position.above()).isAir()
        || level.getBlockState(position.below()).is(FOUNDATIONS)
        || level.random.nextInt(chance) != 0
        || level.getBlockState(position) != state) {
      return;
    }

    BlockState worn = Block.pushEntitiesUp(state, next.defaultBlockState(), level, position);
    if (level.setBlockAndUpdate(position, worn)) {
      level.gameEvent(GameEvent.BLOCK_CHANGE, position, GameEvent.Context.of(player, worn));
    }
  }
}
