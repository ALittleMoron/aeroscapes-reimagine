package dev.aeroscapes.mixin;

import java.nio.file.Files;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.betterx.bclib.api.v2.levelgen.LevelGenEvents", remap = false)
abstract class BclibFreshWorldMixin {
  @Inject(method = "patchExistingWorldOnServer", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Called by BCLib's storage-ready event.
  private static void aeroscapes$skipMigratingAbsentLevel(
      LevelStorageAccess storage, CallbackInfo callback) {
    if (Files.notExists(storage.getLevelPath(LevelResource.LEVEL_DATA_FILE))) callback.cancel();
  }
}
