package dev.aeroscapes.mixin.progression;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aeroscapes.progression.HerdingPractice;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TemptGoal.class)
abstract class ProfessionFoodTemptGoalMixin {
  @Shadow @Final protected PathfinderMob mob;
  @Shadow @Nullable protected Player player;
  @Shadow @Final private Predicate<ItemStack> items;

  @ModifyExpressionValue(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/entity/Entity;D)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$observeFoodNavigation(boolean accepted) {
    if (accepted) HerdingPractice.follow(mob, player, items, this);
    else HerdingPractice.stop(mob, this);
    return accepted;
  }

  @Inject(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$closeEnough(CallbackInfo callback) {
    HerdingPractice.stop(mob, this);
  }

  @Inject(method = "stop", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$stopFollowing(CallbackInfo callback) {
    HerdingPractice.stop(mob, this);
  }
}
