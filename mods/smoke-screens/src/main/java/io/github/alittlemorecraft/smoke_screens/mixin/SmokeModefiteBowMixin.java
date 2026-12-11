package io.github.alittlemorecraft.smoke_screens.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.alittlemorecraft.smoke_screens.client.SmokeBowRendering;
import java.util.function.Function;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(
    targets = "timmychips.modefiteitemdefinitions.property.resolver.ResolveRecursive",
    remap = false)
abstract class SmokeModefiteBowMixin {
  @WrapOperation(
      method = "resolve",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/function/Function;apply(Ljava/lang/Object;)Ljava/lang/Object;"),
      require = 0)
  private static Object smokeScreens$nockArrow(
      Function<?, ?> provider,
      Object id,
      Operation<Object> load,
      @Local(argsOnly = true) ItemDisplayContext context,
      @Local(argsOnly = true) ItemStack stack,
      @Local(argsOnly = true) LivingEntity entity) {
    Object original = load.call(provider, id);
    if (id instanceof ResourceLocation modelId
        && original instanceof BakedModel bowModel
        && SmokeBowRendering.drawsSmoke(entity, stack, context)) {
      return SmokeBowRendering.refined(modelId, bowModel, context);
    }
    return original;
  }
}
