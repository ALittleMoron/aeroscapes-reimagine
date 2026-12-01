package dev.aeroscapes.mixin.end;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ElytraItem.class)
abstract class ItemFlightMixin {
  @Inject(method = "canElytraFly", at = @At("HEAD"), cancellable = true, remap = false)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$disablePhysicalFlight(
      ItemStack stack, LivingEntity wearer, CallbackInfoReturnable<Boolean> callback) {
    if (stack.is(Items.ELYTRA)) callback.setReturnValue(false);
  }

  @Inject(method = "elytraFlightTick", at = @At("HEAD"), cancellable = true, remap = false)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$disablePhysicalFlightTick(
      ItemStack stack, LivingEntity wearer, int ticks, CallbackInfoReturnable<Boolean> callback) {
    if (stack.is(Items.ELYTRA)) callback.setReturnValue(false);
  }
}
