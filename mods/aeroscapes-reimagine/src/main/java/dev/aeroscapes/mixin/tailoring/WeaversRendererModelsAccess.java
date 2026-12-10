package dev.aeroscapes.mixin.tailoring;

import java.util.Map;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityModelSet.class)
interface WeaversRendererModelsAccess {
  @Accessor("roots")
  Map<ModelLayerLocation, LayerDefinition> aeroscapes$weaversModelLayers();
}
