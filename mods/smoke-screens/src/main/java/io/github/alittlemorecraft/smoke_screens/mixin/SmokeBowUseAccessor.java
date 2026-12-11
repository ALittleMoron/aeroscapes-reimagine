package io.github.alittlemorecraft.smoke_screens.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface SmokeBowUseAccessor {
  @Accessor("useItem")
  void smokeScreens$setUseItem(ItemStack stack);

  @Accessor("useItemRemaining")
  void smokeScreens$setUseItemRemaining(int ticks);
}
