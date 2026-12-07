package dev.aeroscapes.atmosphere;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import traben.entity_model_features.models.jem_objects.EMFJemData;
import traben.entity_model_features.models.jem_objects.EMFPartData;

public final class ArmoryCompatibility {
  private static final String PACK = "file/armory-conglomery-v2.2.zip";

  private ArmoryCompatibility() {}

  public static boolean supplies(ResourceManager resources, ResourceLocation location) {
    return resources
        .getResource(location)
        .map(Resource::sourcePackId)
        .filter(PACK::equals)
        .isPresent();
  }

  public static void fitOuterArms(EMFJemData model, boolean slim) {
    for (var arm : model.models) {
      if ("right_arm".equals(arm.part)) {
        if (slim) shiftArm(arm, 0.5F);
      } else if ("left_arm".equals(arm.part)) {
        if (slim) shiftArm(arm, -0.5F);
        // Both cuffs use the same part of the atlas. The split chestpiece has the
        // correct left-hand orientation, which the 1.21.1 combined model omits.
        for (var child : arm.submodels) {
          if ("left_arm_sub_0".equals(child.id)) child.mirrorTexture = "u";
        }
      }
    }
  }

  private static void shiftArm(EMFPartData arm, float offset) {
    // The four-pixel legacy pieces must be centred over a three-pixel skin.
    // Shift in bone space so the alignment follows the player's animated arm.
    for (var box : arm.boxes) box.coordinates[0] += offset;
    for (var child : arm.submodels) child.translate[0] += offset;
  }
}
