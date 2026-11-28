package dev.aeroscapes.mixin.season;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
abstract class ClientChunkAttachmentsMixin {
  @Inject(
      method =
          "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/UpgradeData;Lnet/minecraft/world/ticks/LevelChunkTicks;Lnet/minecraft/world/ticks/LevelChunkTicks;J[Lnet/minecraft/world/level/chunk/LevelChunkSection;Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;Lnet/minecraft/world/level/levelgen/blending/BlendingData;)V",
      at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$prepareClientAttachmentMap(CallbackInfo info) {
    var chunk = (LevelChunk) (Object) this;
    if (!chunk.getLevel().isClientSide() || !ModList.get().isLoaded("eclipticseasons")) return;

    // Ecliptic Seasons accesses attachments from chunk rebuild workers. Install the map before
    // the client can publish this chunk, including the empty chunk used at missing neighbors.
    var holder = (ChunkAttachmentsAccessor) chunk.getAttachmentHolder();
    var attachments = new ConcurrentHashMap<AttachmentType<?>, Object>(4);
    var existing = holder.aeroscapes$getAttachments();
    if (existing != null) attachments.putAll(existing);
    holder.aeroscapes$setAttachments(attachments);
  }
}
