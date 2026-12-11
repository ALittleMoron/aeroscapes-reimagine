package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.alittlemorecraft.smoke_screens.SmokeCoordinates;
import io.github.alittlemorecraft.smoke_screens.SmokeProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProjectileUtil.class)
abstract class SmokeProjectileTraceMixin {
  @ModifyExpressionValue(
      method = "getHitResult",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/phys/HitResult;getLocation()Lnet/minecraft/world/phys/Vec3;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Vec3 smokeScreens$projectBlockRayEnd(
      Vec3 blockHit, @Local(argsOnly = true) Entity projectile) {
    // Keep the local block face in the result while comparing entity hits in world space.
    return projectile instanceof SmokeProjectile
        ? SmokeCoordinates.world(projectile.level(), blockHit)
        : blockHit;
  }
}
