package dev.aeroscapes.mixin.armor;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.equipment.armor.ArmorProficiency;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(
    targets = {
      "org.betterx.betterend.item.CrystaliteBoots",
      "org.betterx.betterend.item.CrystaliteChestplate"
    },
    remap = false)
abstract class CrystalitePieceTrainingMixin {
  @WrapOperation(
      method = "applyEffect",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean aeroscapes$requireCrystalitePieceTraining(
      LivingEntity wearer, MobEffectInstance effect, Operation<Boolean> original) {
    var slot = ((ArmorItem) (Object) this).getEquipmentSlot();
    return !(wearer instanceof Player player
            && ArmorProficiency.undertrained(player, player.getItemBySlot(slot)))
        && original.call(wearer, effect);
  }
}
