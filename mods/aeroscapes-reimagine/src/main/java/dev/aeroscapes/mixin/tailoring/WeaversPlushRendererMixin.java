package dev.aeroscapes.mixin.tailoring;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(
    targets = {
      "xox.labvorty.weaversparadise.init.WeaversParadiseClient$4",
      "xox.labvorty.weaversparadise.init.WeaversParadiseClient$19"
    },
    remap = false)
abstract class WeaversPlushRendererMixin {
  @Unique private BlockEntityWithoutLevelRenderer aeroscapes$plushRenderer;

  @Unique private Map<ModelLayerLocation, LayerDefinition> aeroscapes$plushModelLayers;

  @WrapMethod(method = "getCustomRenderer")
  @SuppressWarnings("PMD.UnusedPrivateMethod") // MixinExtras invokes this wrapper.
  private BlockEntityWithoutLevelRenderer aeroscapes$reusePlushRenderer(
      Operation<BlockEntityWithoutLevelRenderer> original) {
    var models = (WeaversRendererModelsAccess) Minecraft.getInstance().getEntityModels();
    var layers = models.aeroscapes$weaversModelLayers();
    // EntityModelSet replaces the layer map on every resource reload.
    if (aeroscapes$plushRenderer == null || aeroscapes$plushModelLayers != layers) {
      aeroscapes$plushRenderer = original.call();
      aeroscapes$plushModelLayers = layers;
    }
    return aeroscapes$plushRenderer;
  }
}
