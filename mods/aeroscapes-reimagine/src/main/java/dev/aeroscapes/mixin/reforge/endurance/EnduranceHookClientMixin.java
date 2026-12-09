package dev.aeroscapes.mixin.reforge.endurance;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.movement.EnduranceHookReforge;
import io.github.alittlemorecraft.endurance.hook.HookLocalTravel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HookLocalTravel.class, remap = false)
abstract class EnduranceHookClientMixin {
  @ModifyExpressionValue(
      method = "send",
      at =
          @At(
              value = "INVOKE",
              target = "Lio/github/alittlemorecraft/endurance/hook/HookSwing;reelStep(ZZD)D"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static double aeroscapes$predictPayOut(double speed, @Local ItemStack stack) {
    return EnduranceHookReforge.payOut(speed, stack);
  }

  @ModifyExpressionValue(
      method = "travel",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lio/github/alittlemorecraft/endurance/hook/HookItem;range(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)F"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static float aeroscapes$rememberStack(float range, @Local ItemStack stack) {
    EnduranceHookReforge.setClientStack(stack);
    return range;
  }

  @ModifyConstant(method = "beforeTravel", constant = @Constant(doubleValue = 0.17249999940395355))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static double aeroscapes$boundPayOut(double speed) {
    return EnduranceHookReforge.payOut(speed, EnduranceHookReforge.clientStack());
  }

  @Inject(method = "beforeTravel", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$beginTravel(Player player, CallbackInfo callback) {
    if (player.isLocalPlayer()) EnduranceHookReforge.beginClientTravel();
  }

  @Inject(method = "clear", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$clear(CallbackInfo callback) {
    EnduranceHookReforge.clearClientHook();
  }
}
