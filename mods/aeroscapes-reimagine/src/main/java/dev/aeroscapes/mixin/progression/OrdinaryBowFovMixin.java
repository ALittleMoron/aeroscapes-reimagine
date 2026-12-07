package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.equipment.combat.RangedReforges;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AbstractClientPlayer.class)
abstract class OrdinaryBowFovMixin {
  @ModifyConstant(method = "getFieldOfViewModifier", constant = @Constant(floatValue = 20.0F))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private float aeroscapes$bowZoomDuration(float normalDrawTicks) {
    var player = (AbstractClientPlayer) (Object) this;
    return normalDrawTicks
        * RangedReforges.untrainedOrdinaryBowDrawTime(player.getUseItem(), player);
  }
}
