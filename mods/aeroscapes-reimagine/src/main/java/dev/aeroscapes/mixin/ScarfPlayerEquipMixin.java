package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.aetherianartificer.townstead.item.ScarfEquip", remap = false)
abstract class ScarfPlayerEquipMixin {
  @WrapOperation(
      method = {"enforce", "tryEquip"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/aetherianartificer/townstead/root/EntityGroups;isArthropod(Lnet/minecraft/world/entity/LivingEntity;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$allowPlayerHeadScarf(
      LivingEntity wearer, Operation<Boolean> original) {
    return wearer instanceof Player || original.call(wearer);
  }
}
