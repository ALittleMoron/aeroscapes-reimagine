package dev.aeroscapes.mixin.atmosphere;

import dev.aeroscapes.atmosphere.ArmoryCompatibility;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import traben.entity_model_features.models.EMFModel_ID;
import traben.entity_model_features.models.jem_objects.EMFJemData;
import traben.entity_model_features.utils.EMFDirectoryHandler;

@Mixin(value = EMFJemData.class, remap = false)
abstract class ArmoryEmfMixin {
  @Inject(method = "prepare", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$fitLegacyArmory(
      EMFDirectoryHandler directory, EMFModel_ID modelId, CallbackInfo callback) {
    boolean slim = "player_slim_outer_armor".equals(directory.rawFileName);
    if (!slim && !"player_outer_armor".equals(directory.rawFileName)) return;
    var resource = ResourceLocation.parse(directory.getFinalFileLocation());
    if (ArmoryCompatibility.supplies(Minecraft.getInstance().getResourceManager(), resource)) {
      ArmoryCompatibility.fitOuterArms((EMFJemData) (Object) this, slim);
    }
  }
}
