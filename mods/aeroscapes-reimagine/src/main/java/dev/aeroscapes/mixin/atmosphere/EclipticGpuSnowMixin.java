package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.teamtea.eclipticseasons.client.core.ExtraModelManager;
import dev.aeroscapes.atmosphere.SeasonalSnowGeometry;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ExtraModelManager.class, remap = false)
abstract class EclipticGpuSnowMixin {
  @ModifyReturnValue(method = "findModel", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // The GPU foliage mesh owns this entire model.
  private static BakedModel aeroscapes$skipStationaryPlant(
      BakedModel model, BlockAndTintGetter level, BlockPos position, BlockState state) {
    if (SeasonalSnowGeometry.isSnowReplacement(model, state, level, position)
        && FoliageGpuRouteAccess.aeroscapes$isFoliageAt(level, position, state)
        && FoliageGpuRouteAccess.aeroscapes$leaveToGpu(level, position)) return null;
    return model;
  }
}
