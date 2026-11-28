package dev.aeroscapes.mixin.agriculture;

import com.agricraft.agricraft.api.requirement.AgriGrowthResponse;
import com.agricraft.agricraft.common.block.entity.CropBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.season.AgriCraftSeasonIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CropBlockEntity.class, remap = false)
abstract class SeasonalCropGrowthMixin {
  @WrapOperation(
      method = "applyGrowthTick",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/agricraft/agricraft/api/requirement/AgriGrowthResponse;isFertile()Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$naturalGrowth(
      AgriGrowthResponse response, Operation<Boolean> original) {
    return original.call(response)
        && AgriCraftSeasonIntegration.canGrow((CropBlockEntity) (Object) this, false);
  }

  @WrapOperation(
      method = "applyFertilizerGrowthTick",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/agricraft/agricraft/api/requirement/AgriGrowthResponse;isFertile()Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$fertilizedGrowth(
      AgriGrowthResponse response, Operation<Boolean> original) {
    return original.call(response)
        && AgriCraftSeasonIntegration.canGrow((CropBlockEntity) (Object) this, true);
  }
}
