package dev.aeroscapes.mixin.armor;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.equipment.armor.ArmorProficiency;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.betterx.betterend.item.CrystaliteArmor", remap = false)
abstract class CrystaliteSetTrainingMixin {
  @WrapOperation(
      method = "applySetEffect",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$requireCrystaliteSetTraining(
      LivingEntity wearer, MobEffectInstance effect, Operation<Boolean> original) {
    return !(wearer instanceof Player player
            && ArmorProficiency.SLOTS.stream()
                .anyMatch(
                    slot -> ArmorProficiency.undertrained(player, player.getItemBySlot(slot))))
        && original.call(wearer, effect);
  }
}
