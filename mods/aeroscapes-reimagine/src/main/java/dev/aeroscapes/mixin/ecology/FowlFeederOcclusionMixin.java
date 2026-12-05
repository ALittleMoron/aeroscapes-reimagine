package dev.aeroscapes.mixin.ecology;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "aqario.fowlplay.core.FPBlocks", remap = false)
public abstract class FowlFeederOcclusionMixin {
  @ModifyExpressionValue(
      method = "lambda$static$0",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;of()Lnet/minecraft/world/level/block/state/BlockBehaviour$Properties;"),
      require = 1,
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static BlockBehaviour.Properties aeroscapes$openFeeder(
      BlockBehaviour.Properties properties) {
    return properties.noOcclusion();
  }
}
