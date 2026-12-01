package dev.aeroscapes.mixin.workshop.tools;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.equipment.ReforgeProfiles;
import dev.aeroscapes.equipment.tools.ToolReforges;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "org.betterx.bclib.recipes.AnvilRecipe", remap = false)
abstract class BetterEndHammerReforgeMixin {
  @WrapOperation(
      method = "craft",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V"),
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$saveForgeWear(
      ItemStack hammer,
      int amount,
      LivingEntity user,
      EquipmentSlot slot,
      Operation<Void> original) {
    int saving =
        switch (ReforgeProfiles.path(hammer)) {
          case "betterend_hammer_fine" -> 10;
          case "betterend_hammer_exceptional" -> 15;
          case "betterend_hammer_epic" -> 20;
          case "betterend_hammer_legendary" -> 25;
          default -> 0;
        };
    int wear = amount > 0 ? amount - 1 + ToolReforges.modifyWear(user, 1, saving) : amount;
    original.call(hammer, wear, user, slot);
  }
}
