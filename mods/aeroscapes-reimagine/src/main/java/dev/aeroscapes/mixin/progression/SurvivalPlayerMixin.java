package dev.aeroscapes.mixin.progression;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.survival.SurvivalPractice;
import dev.aeroscapes.survival.SurvivalTalents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class SurvivalPlayerMixin {
  @Unique
  private static final ResourceLocation AEROSCAPES_STRENGTH =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "survival_melee_strength");

  @WrapOperation(
      method = "actuallyHurt",
      at =
          @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$recordDamage(Player player, float requested, Operation<Void> original) {
    float before = player.getHealth();
    original.call(player, requested);
    if (player instanceof ServerPlayer server) {
      SurvivalPractice.damage(server, before - player.getHealth());
    }
  }

  @Inject(method = "getFoodData", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$bindHungerPractice(CallbackInfoReturnable<FoodData> callback) {
    if ((Object) this instanceof ServerPlayer player) {
      ((SurvivalPractice.FoodOwner) callback.getReturnValue()).aeroscapes$survivalFoodOwner(player);
    }
  }

  @WrapOperation(
      method = "attack",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private double aeroscapes$meleeBase(
      Player player, Holder<Attribute> attribute, Operation<Double> original) {
    if (!attribute.equals(Attributes.ATTACK_DAMAGE)) return original.call(player, attribute);
    int strength = SurvivalTalents.strength(player);
    if (strength == 0) return original.call(player, attribute);
    var instance = player.getAttribute(attribute);
    if (instance == null || instance.hasModifier(AEROSCAPES_STRENGTH)) {
      return original.call(player, attribute);
    }
    // Better Combat applies its per-swing multiplier to this attribute's additive base.
    instance.addTransientModifier(
        new AttributeModifier(
            AEROSCAPES_STRENGTH, strength, AttributeModifier.Operation.ADD_VALUE));
    try {
      return original.call(player, attribute);
    } finally {
      instance.removeModifier(AEROSCAPES_STRENGTH);
    }
  }

  @ModifyExpressionValue(
      method = "attack",
      at =
          @At(
              value = "FIELD",
              target = "Lnet/minecraft/world/entity/player/Player;autoSpinAttackDmg:F"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private float aeroscapes$spinBase(float damage) {
    return damage + SurvivalTalents.strength((Player) (Object) this);
  }
}
