package dev.aeroscapes.mixin.sky;

import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "io.github.mortuusars.exposure.world.camera.frame.EntityInFrame", remap = false)
abstract class ExposureWhaleFrameMigrationMixin {
  @Unique
  private static final ResourceLocation AEROSCAPES_LEGACY_WHALE =
      ResourceLocation.fromNamespaceAndPath("skywhales", "sky_whale");

  @Unique
  private static final ResourceLocation AEROSCAPES_WHALE =
      ResourceLocation.fromNamespaceAndPath("sky_fauna", "sky_whale");

  @Shadow @Final @Mutable private ResourceLocation id;

  @Inject(method = "<init>", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$migrateEntityInFrame(CallbackInfo callback) {
    // Exposure stores a raw resource location instead of consulting the entity registry.
    if (AEROSCAPES_LEGACY_WHALE.equals(id)) id = AEROSCAPES_WHALE;
  }
}
