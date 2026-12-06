package dev.aeroscapes.mixin.workshop;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class FlintStoneUseMixin {
  @Shadow public LocalPlayer player;
  @Shadow public HitResult hitResult;

  @ModifyExpressionValue(
      method = "startUseItem",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/InteractionHand;values()[Lnet/minecraft/world/InteractionHand;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private InteractionHand[] aeroscapes$prioritizeFlint(InteractionHand[] hands) {
    if (player == null
        || player.isSpectator()
        || !(hitResult instanceof BlockHitResult block)
        || block.getType() != HitResult.Type.BLOCK
        || !player.level().getBlockState(block.getBlockPos()).is(Blocks.STONE)) return hands;

    // Overgeared consumes the interaction only on the server. Do not submit a second hand.
    for (InteractionHand hand : hands) {
      if (player.getItemInHand(hand).is(Items.FLINT)) return new InteractionHand[] {hand};
    }
    return hands;
  }
}
