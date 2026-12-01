package dev.aeroscapes.mixin.end;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.betterx.bclib.items.elytra.BCLElytraItem", remap = false)
interface BclItemFlightMixin {
  @Unique
  private static boolean aeroscapes$isKeepsake(ItemStack stack) {
    var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
    return id.getNamespace().equals("betterend")
        && (id.getPath().equals("elytra_armored") || id.getPath().equals("elytra_crystalite"));
  }

  @Inject(method = "canElytraFly", at = @At("HEAD"), cancellable = true)
  default void aeroscapes$disableBetterEndFlight(
      ItemStack stack, LivingEntity wearer, CallbackInfoReturnable<Boolean> callback) {
    if (aeroscapes$isKeepsake(stack)) callback.setReturnValue(false);
  }

  @Inject(method = "elytraFlightTick", at = @At("HEAD"), cancellable = true)
  default void aeroscapes$disableBetterEndFlightTick(
      ItemStack stack, LivingEntity wearer, int ticks, CallbackInfoReturnable<Boolean> callback) {
    if (aeroscapes$isKeepsake(stack)) callback.setReturnValue(false);
  }
}
