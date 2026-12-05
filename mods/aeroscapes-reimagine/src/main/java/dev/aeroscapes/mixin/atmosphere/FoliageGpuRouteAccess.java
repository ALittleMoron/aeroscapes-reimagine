package dev.aeroscapes.mixin.atmosphere;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageSplit", remap = false)
public interface FoliageGpuRouteAccess {
  @Invoker("isFoliageAt")
  static boolean aeroscapes$isFoliageAt(BlockGetter level, BlockPos position, BlockState state) {
    throw new AssertionError();
  }

  @Invoker("leaveToGpu")
  static boolean aeroscapes$leaveToGpu(BlockAndTintGetter level, BlockPos position) {
    throw new AssertionError();
  }
}
