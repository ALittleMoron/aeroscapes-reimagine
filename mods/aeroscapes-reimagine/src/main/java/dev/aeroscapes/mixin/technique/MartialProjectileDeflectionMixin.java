package dev.aeroscapes.mixin.technique;

import dev.aeroscapes.equipment.combat.MartialArchery;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
abstract class MartialProjectileDeflectionMixin {
  @Inject(method = "deflect", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$clearArrowPayload(
      ProjectileDeflection deflection,
      @Nullable Entity deflector,
      @Nullable Entity owner,
      boolean selfDeflection,
      CallbackInfoReturnable<Boolean> callback) {
    if (deflection != ProjectileDeflection.NONE
        && callback.getReturnValueZ()
        && (Object) this instanceof AbstractArrow arrow) {
      MartialArchery.endPoisonShot(arrow);
    }
  }
}
