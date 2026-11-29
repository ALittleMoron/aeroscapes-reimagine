package dev.aeroscapes.mixin.scalablelux;

import dev.aeroscapes.lighting.BclibModelLighting;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockStateExtension;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockState.class)
abstract class BetterNetherServerLightMixin implements IBlockStateExtension {
  @Override
  public boolean hasDynamicLightEmission() {
    var state = (BlockState) (Object) this;
    var block = state.getBlock();
    return BclibModelLighting.requiresDynamicLight(block) || block.hasDynamicLightEmission(state);
  }
}
