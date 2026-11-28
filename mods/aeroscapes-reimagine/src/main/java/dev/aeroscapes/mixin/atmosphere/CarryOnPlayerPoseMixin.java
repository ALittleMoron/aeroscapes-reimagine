package dev.aeroscapes.mixin.atmosphere;

import dev.aeroscapes.atmosphere.CarryOnPresentation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "tschipp.carryon.events.ClientEvents", remap = false)
abstract class CarryOnPlayerPoseMixin {
  @Inject(method = "renderHand", at = @At("RETURN"), require = 1)
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Carry On has drawn the cargo and suppressed the hands.
  private static void aeroscapes$renderSupportGrip(RenderHandEvent event, CallbackInfo callback) {
    if (event.isCanceled() && event.getHand() == InteractionHand.MAIN_HAND) {
      CarryOnPresentation.renderFirstPersonArms(event);
    }
  }
}
