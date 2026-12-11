package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.alittlemorecraft.smoke_screens.client.FlatSmokeBow;
import io.github.alittlemorecraft.smoke_screens.client.SmokeBowRendering;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemRenderer.class)
abstract class SmokeFlatBowMixin {
  @WrapOperation(
      method =
          "renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/entity/ItemRenderer;getModel(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)Lnet/minecraft/client/resources/model/BakedModel;"))
  private BakedModel smokeScreens$nockArrow(
      ItemRenderer renderer,
      ItemStack stack,
      Level level,
      LivingEntity shooter,
      int seed,
      Operation<BakedModel> load,
      @Local(argsOnly = true) ItemDisplayContext context) {
    var original = load.call(renderer, stack, level, shooter, seed);
    return SmokeBowRendering.drawsSmoke(shooter, stack, context)
        ? FlatSmokeBow.select(original)
        : original;
  }
}
