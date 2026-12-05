package dev.aeroscapes.mixin.weathering;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.ordana.immersive_weathering.util.WeatheringHelper;
import dev.aeroscapes.weathering.CharredWoodMapping;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WeatheringHelper.class, remap = false)
abstract class CharredWoodSourceMixin {
  @ModifyReturnValue(method = "getCharredState", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static BlockState aeroscapes$preserveWood(BlockState charred, BlockState source) {
    return CharredWoodMapping.preserve(source, charred);
  }
}
