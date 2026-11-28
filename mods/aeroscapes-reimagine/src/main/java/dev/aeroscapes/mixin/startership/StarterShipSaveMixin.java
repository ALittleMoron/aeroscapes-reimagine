package dev.aeroscapes.mixin.startership;

import dev.aeroscapes.worldgen.StarterShips;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.GlobalSavedSubLevelPointer;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SubLevelHoldingChunkMap.class, remap = false)
public abstract class StarterShipSaveMixin {
  @Shadow @Final private ServerLevel level;

  @Inject(method = "moveToUnloaded", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$rememberHoldingChunk(
      ServerSubLevel ship, ChunkPos chunk, CallbackInfo callback) {
    StarterShips.rememberHoldingChunk(level, ship.getUniqueId(), chunk);
  }

  @Inject(
      method =
          "moveAndSaveSubLevel(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;Ldev/ryanhcode/sable/sublevel/storage/holding/GlobalSavedSubLevelPointer;Lnet/minecraft/world/level/ChunkPos;)Ldev/ryanhcode/sable/sublevel/storage/holding/GlobalSavedSubLevelPointer;",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$rememberStarterDeckLocation(
      ServerSubLevel live,
      SubLevelData serialized,
      GlobalSavedSubLevelPointer previous,
      ChunkPos chunk,
      CallbackInfoReturnable<GlobalSavedSubLevelPointer> callback) {
    StarterShips.rememberNativeSave(level, serialized.uuid(), callback.getReturnValue());
  }
}
