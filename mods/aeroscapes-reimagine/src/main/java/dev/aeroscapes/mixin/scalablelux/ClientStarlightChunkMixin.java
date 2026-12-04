package dev.aeroscapes.mixin.scalablelux;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightInterface", remap = false)
abstract class ClientStarlightChunkMixin {
  @Shadow
  public abstract boolean isClientSide();

  @ModifyReturnValue(method = "getAnyChunkNow", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ChunkAccess aeroscapes$leaveMissingClientChunksUnloaded(ChunkAccess chunk) {
    // Keep packet light queued for the real chunk instead of writing into Sable's sentinel.
    return isClientSide() && chunk instanceof EmptyLevelChunk ? null : chunk;
  }
}
