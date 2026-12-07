package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.equipment.combat.RangedProficiency;
import dev.aeroscapes.equipment.combat.RangedReforges;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ItemProperties.class, priority = 1001, remap = false)
abstract class PunchyOrdinaryBowPullMixin {
  @Dynamic("Punchy restarts the mesh clock after the hand clip exposes the bow.")
  @ModifyVariable(method = "computeBowPull", at = @At("STORE"), index = 9)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static int aeroscapes$bowModelElapsed(
      int meshTicks, ItemStack bow, ClientLevel level, LivingEntity user) {
    return RangedProficiency.untrainedOrdinaryBow(bow, user) ? user.getTicksUsingItem() : meshTicks;
  }

  @Dynamic("Punchy computes bow pull separately from the registered vanilla property.")
  @ModifyConstant(method = "computeBowPull", constant = @Constant(floatValue = 20.0F))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static float aeroscapes$bowModelDuration(
      float normalTicks, ItemStack bow, ClientLevel level, LivingEntity user) {
    return normalTicks * RangedReforges.untrainedOrdinaryBowDrawTime(bow, user);
  }
}
