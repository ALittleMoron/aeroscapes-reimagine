package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class SmokeAttackIndicatorMixin {
  @WrapOperation(
      method = "renderCrosshair",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isAlive()Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean smokeScreens$hideFullAttackIndicator(Entity entity, Operation<Boolean> original) {
    return original.call(entity) && !SmokeCloudRenderer.hidesTarget();
  }
}
