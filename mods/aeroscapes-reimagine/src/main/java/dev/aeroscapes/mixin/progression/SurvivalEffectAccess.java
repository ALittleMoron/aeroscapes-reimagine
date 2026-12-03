package dev.aeroscapes.mixin.progression;

import javax.annotation.Nullable;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobEffectInstance.class)
interface SurvivalEffectAccess {
  @Accessor("hiddenEffect")
  @Nullable
  MobEffectInstance aeroscapes$hiddenEffect();
}
