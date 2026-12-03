package dev.aeroscapes.mixin.movement;

import dev.aeroscapes.movement.StaminaShipTravel;
import dev.simulated_team.simulated.network.packets.RopeRidingPacket;
import foundry.veil.api.network.handler.ServerPacketContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RopeRidingPacket.class, remap = false)
public abstract class StaminaRopeRideMixin {
  @Inject(method = "handle", at = @At("HEAD"), cancellable = true, require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$trackZipline(ServerPacketContext context, CallbackInfo callback) {
    var packet = (RopeRidingPacket) (Object) this;
    if (!StaminaShipTravel.reportZipline(context.player(), packet.uuid(), packet.stop())) {
      callback.cancel();
    }
  }
}
