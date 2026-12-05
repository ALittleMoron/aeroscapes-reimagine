package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teamtea.eclipticseasons.client.core.ExtraModelManager;
import dev.aeroscapes.atmosphere.SeasonalSnowGeometry;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer", remap = false)
abstract class SeasonalGpuFoliageMixin {
  @WrapOperation(
      method = "meshSection",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/karto/mc2/mc2_interactivefoliage/gpu/SnowRealMagicCompat;snowyVariant(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Z)Lnet/minecraft/client/resources/model/BakedModel;"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Borrow the same cover as the ordinary terrain pass.
  private static BakedModel aeroscapes$moveSeasonalCoverWithThePlant(
      BakedModel base,
      BlockState state,
      BlockGetter world,
      BlockPos position,
      boolean snowlogged,
      Operation<BakedModel> original) {
    BakedModel nativeModel = original.call(base, state, world, position, snowlogged);
    if (nativeModel != base || !(world instanceof BlockAndTintGetter level)) return nativeModel;
    if (!ExtraModelManager.isModelReplaceable(state, level, position, null)) return nativeModel;
    long seed = state.getSeed(position);
    BakedModel snow =
        ExtraModelManager.findModel(level, position, state, RandomSource.create(seed), seed, null);
    return SeasonalSnowGeometry.isSnowReplacement(snow, state, level, position)
        ? snow
        : nativeModel;
  }
}
