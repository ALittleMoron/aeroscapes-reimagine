package dev.aeroscapes.mixin.progression;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.aeroscapes.survival.SurvivalPractice;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
abstract class SurvivalFoodDataMixin implements SurvivalPractice.FoodOwner {
  @Shadow private int foodLevel;
  @Unique @Nullable private ServerPlayer aeroscapes$foodOwner;

  @Override
  public void aeroscapes$survivalFoodOwner(@Nullable ServerPlayer player) {
    aeroscapes$foodOwner = player;
  }

  @Inject(method = "add", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$beforeEating(
      int food, float saturation, CallbackInfo callback, @Share("foodBefore") LocalIntRef before) {
    before.set(foodLevel);
  }

  @Inject(method = "add", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$afterEating(
      int food, float saturation, CallbackInfo callback, @Share("foodBefore") LocalIntRef before) {
    if (aeroscapes$foodOwner != null) {
      SurvivalPractice.hunger(aeroscapes$foodOwner, foodLevel - before.get());
    }
  }
}
