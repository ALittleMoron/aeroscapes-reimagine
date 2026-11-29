package dev.aeroscapes.mixin;

import dev.aeroscapes.worldgen.ColonyClaimSafety;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.minecolonies.core.util.ChunkDataHelper", remap = false)
abstract class ColonyChunkClaimsMixin {
  @Inject(method = "canClaimChunksInRange", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$checkEveryChunk(
      Level level, BlockPos hall, int radius, CallbackInfoReturnable<Boolean> callback) {
    if (level instanceof ServerLevel server)
      callback.setReturnValue(ColonyClaimSafety.canFound(server, hall, radius));
  }

  @Inject(method = "tryClaimBuilding", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$protectNeighboringSettlements(
      ServerLevel level,
      ChunkPos chunk,
      boolean add,
      @Coerce Object colony,
      BlockPos building,
      CallbackInfoReturnable<Boolean> callback) {
    if (add && !ColonyClaimSafety.canExpand(level, chunk, colony)) callback.setReturnValue(false);
  }
}
