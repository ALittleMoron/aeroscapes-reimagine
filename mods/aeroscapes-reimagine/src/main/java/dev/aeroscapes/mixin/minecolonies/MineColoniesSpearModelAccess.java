package dev.aeroscapes.mixin.minecolonies;

import net.minecraft.client.model.geom.builders.LayerDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "com.minecolonies.core.client.model.SpearModel", remap = false)
public interface MineColoniesSpearModelAccess {
  @Invoker("createLayer")
  static LayerDefinition aeroscapes$createLayer() {
    throw new AssertionError();
  }
}
