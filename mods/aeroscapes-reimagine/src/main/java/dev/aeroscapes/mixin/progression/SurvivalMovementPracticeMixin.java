package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.survival.SurvivalPractice;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class SurvivalMovementPracticeMixin {
  @Inject(method = "awardStat", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$recordMovement(Stat<?> stat, int amount, CallbackInfo callback) {
    SurvivalPractice.movement((ServerPlayer) (Object) this, stat, amount);
  }
}
