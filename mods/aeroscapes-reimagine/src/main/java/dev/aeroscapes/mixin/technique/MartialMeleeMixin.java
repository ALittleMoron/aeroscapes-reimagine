package dev.aeroscapes.mixin.technique;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.equipment.combat.BerserkerTechniques;
import dev.aeroscapes.equipment.combat.MartialTechniques;
import dev.aeroscapes.equipment.combat.Poisoner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class MartialMeleeMixin {
  @WrapOperation(
      method = "attack",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$martialStrike(
      Entity target, DamageSource source, float damage, Operation<Boolean> original) {
    if ((Object) this instanceof ServerPlayer player && target instanceof LivingEntity living) {
      var technique = MartialTechniques.meleeTechnique(player, living);
      boolean dash = MartialTechniques.dashAttack(player);
      boolean charged = !player.isAutoSpinAttack() && player.getAttackStrengthScale(0.5F) >= 1.0F;
      boolean lastStand = charged && BerserkerTechniques.lastStandReady(player);
      boolean stance = charged && BerserkerTechniques.stanceAttack(player);
      var weapon = player.getWeaponItem();
      float multiplier = technique == null ? 1.0F : MartialTechniques.meleeMultiplier(technique);
      if (dash) multiplier += 0.35F;
      if (lastStand) multiplier += BerserkerTechniques.LAST_STAND_DAMAGE_BONUS;
      float vitality = living.getHealth() + living.getAbsorptionAmount();
      boolean landed = original.call(target, source, damage * multiplier);
      if (landed) {
        if (technique != null) MartialTechniques.meleeLanded(player, living, technique, true);
        if (dash) MartialTechniques.dashLanded(player);
        if (living.getHealth() + living.getAbsorptionAmount() < vitality) {
          if (lastStand) BerserkerTechniques.consumeLastStand(player);
          if (stance) BerserkerTechniques.stanceLanded(player);
          Poisoner.meleeLanded(player, living, weapon);
        }
      }
      return landed;
    }
    return original.call(target, source, damage);
  }
}
