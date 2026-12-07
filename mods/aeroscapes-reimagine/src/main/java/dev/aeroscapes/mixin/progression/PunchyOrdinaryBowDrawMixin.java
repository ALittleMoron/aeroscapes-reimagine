package dev.aeroscapes.mixin.progression;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aeroscapes.equipment.combat.RangedReforges;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import punchy.client.state.BowStateMachine;

@Mixin(value = BowStateMachine.class, remap = false)
abstract class PunchyOrdinaryBowDrawMixin {
  @ModifyExpressionValue(
      method = "playDrawPlayback",
      at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private float aeroscapes$bowPlaybackRateDivisor(float speed) {
    return speed * aeroscapes$bowDrawTime();
  }

  @ModifyConstant(method = "playDrawPlayback", constant = @Constant(floatValue = 20.0F))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private float aeroscapes$bowPlaybackProgress(float normalTicks) {
    return normalTicks * aeroscapes$bowDrawTime();
  }

  @Unique
  private static float aeroscapes$bowDrawTime() {
    var player = Minecraft.getInstance().player;
    return player == null
        ? 1.0F
        : RangedReforges.untrainedOrdinaryBowDrawTime(player.getUseItem(), player);
  }
}
