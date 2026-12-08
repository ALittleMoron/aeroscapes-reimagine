package dev.aeroscapes.mixin;

import dev.aeroscapes.movement.ParagliderSaveMigration;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSerializer.class)
abstract class ParagliderChunkMigrationMixin {
  @Inject(method = "read", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin runs before the old palette is decoded.
  private static void aeroscapes$removeStatues(
      ServerLevel level,
      PoiManager poi,
      RegionStorageInfo storage,
      ChunkPos position,
      CompoundTag data,
      CallbackInfoReturnable<ProtoChunk> callback) {
    ParagliderSaveMigration.migrateChunk(data);
  }
}
