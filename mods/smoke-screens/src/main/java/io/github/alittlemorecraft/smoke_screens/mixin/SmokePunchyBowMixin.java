package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.SmokeBowAmmo;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "punchy.client.animation.PunchyAnimationManager", remap = false)
abstract class SmokePunchyBowMixin {
  @Inject(method = "resolveRenderStack", at = @At("RETURN"), cancellable = true, require = 0)
  private static void smokeScreens$hideStockNockingProp(
      Player shooter,
      HumanoidArm arm,
      ItemStack original,
      CallbackInfoReturnable<ItemStack> callback) {
    if (!callback.getReturnValue().is(Items.ARROW) || !SmokeBowAmmo.isNocked(shooter)) return;
    var hand = arm == shooter.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    if (hand != shooter.getUsedItemHand() && !shooter.getItemInHand(hand).is(Items.ARROW)) {
      callback.setReturnValue(ItemStack.EMPTY);
    }
  }
}
