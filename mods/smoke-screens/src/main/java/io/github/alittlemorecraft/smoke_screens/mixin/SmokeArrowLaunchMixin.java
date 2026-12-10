package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProjectileWeaponItem.class)
abstract class SmokeArrowLaunchMixin {
  @WrapOperation(
      method = "shoot",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean smokeScreens$tagArrow(
      ServerLevel level,
      Entity projectile,
      Operation<Boolean> original,
      @Local(argsOnly = true) ItemStack weapon,
      @Local(index = 15) ItemStack ammo) {
    boolean launched = original.call(level, projectile);
    if (launched) SmokeArrows.afterSpawn(projectile, weapon, ammo);
    return launched;
  }
}
