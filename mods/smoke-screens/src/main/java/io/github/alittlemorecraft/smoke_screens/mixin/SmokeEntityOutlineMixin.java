package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.alittlemorecraft.smoke_screens.client.SmokeCloudRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class SmokeEntityOutlineMixin {
  @WrapOperation(
      method = "renderLevel",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/Minecraft;shouldEntityAppearGlowing(Lnet/minecraft/world/entity/Entity;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private boolean smokeScreens$hideGlowingOutline(
      Minecraft game, Entity entity, Operation<Boolean> original) {
    return original.call(game, entity)
        && !SmokeCloudRenderer.hidesEntityIndicator(
            entity, game.getTimer().getGameTimeDeltaPartialTick(false));
  }
}
