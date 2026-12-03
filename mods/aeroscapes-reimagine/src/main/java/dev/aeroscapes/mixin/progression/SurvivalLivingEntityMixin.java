package dev.aeroscapes.mixin.progression;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.survival.SurvivalPractice;
import dev.aeroscapes.survival.SurvivalTalents;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class SurvivalLivingEntityMixin {
  @WrapOperation(
      method = "heal",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$recordHealing(
      LivingEntity entity, float requested, Operation<Void> original) {
    float before = entity.getHealth();
    original.call(entity, requested);
    if (entity instanceof ServerPlayer player) {
      SurvivalPractice.healing(player, player.getHealth() - before);
    }
  }

  @ModifyVariable(
      method = {
        "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        "forceAddEffect"
      },
      at = @At("HEAD"),
      argsOnly = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private MobEffectInstance aeroscapes$resistPoison(MobEffectInstance effect) {
    if ((Object) this instanceof ServerPlayer player && effect.is(MobEffects.POISON)) {
      int shortened = SurvivalTalents.poisonDuration(player, effect.getDuration());
      if (shortened != effect.getDuration()) return aeroscapes$shortened(player, effect, shortened);
    }
    return effect;
  }

  @Unique
  private static MobEffectInstance aeroscapes$shortened(
      ServerPlayer player, MobEffectInstance effect, int duration) {
    @Nullable MobEffectInstance hidden = ((SurvivalEffectAccess) effect).aeroscapes$hiddenEffect();
    var result =
        new MobEffectInstance(
            effect.getEffect(),
            duration,
            effect.getAmplifier(),
            effect.isAmbient(),
            effect.isVisible(),
            effect.showIcon(),
            hidden == null
                ? null
                : aeroscapes$shortened(
                    player, hidden, SurvivalTalents.poisonDuration(player, hidden.getDuration())));
    result.getCures().clear();
    result.getCures().addAll(effect.getCures());
    return result;
  }
}
