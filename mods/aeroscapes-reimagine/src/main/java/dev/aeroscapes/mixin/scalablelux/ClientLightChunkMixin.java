package dev.aeroscapes.mixin.scalablelux;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LightChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkSource.class)
abstract class ClientLightChunkMixin {
  @ModifyReturnValue(method = "getChunkForLighting", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private LightChunk aeroscapes$skipUnloadedPlotChunk(LightChunk chunk) {
    // An unloaded Sable plot returns the client's empty chunk at (0, 0).
    return (Object) this instanceof ClientChunkCache && chunk instanceof EmptyLevelChunk
        ? null
        : chunk;
  }
}
