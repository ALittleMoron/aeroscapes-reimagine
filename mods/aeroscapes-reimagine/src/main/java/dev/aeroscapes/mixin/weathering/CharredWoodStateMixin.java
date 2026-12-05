package dev.aeroscapes.mixin.weathering;

import com.ordana.immersive_weathering.blocks.charred.CharredBlock;
import com.ordana.immersive_weathering.blocks.charred.CharredFenceBlock;
import com.ordana.immersive_weathering.blocks.charred.CharredFenceGateBlock;
import com.ordana.immersive_weathering.blocks.charred.CharredPillarBlock;
import com.ordana.immersive_weathering.blocks.charred.CharredSlabBlock;
import com.ordana.immersive_weathering.blocks.charred.CharredStairsBlock;
import dev.aeroscapes.weathering.CharredWoodMapping;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({
  CharredBlock.class, CharredFenceBlock.class, CharredFenceGateBlock.class,
  CharredPillarBlock.class, CharredSlabBlock.class, CharredStairsBlock.class
})
abstract class CharredWoodStateMixin {
  @Inject(method = "createBlockStateDefinition", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$storeOriginalWood(
      StateDefinition.Builder<Block, BlockState> builder, CallbackInfo callback) {
    builder.add(CharredWoodMapping.MATERIAL);
  }
}
