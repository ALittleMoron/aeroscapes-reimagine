package dev.aeroscapes.mixin.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.aerial.SableTrackingOrder;
import dev.ryanhcode.sable.network.udp.SableUDPServer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelTrackingSystem.class, remap = false)
public abstract class SableTrackingOrderMixin {
  @Inject(method = "sendFullSync", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin invokes this callback in Sable.
  private void aeroscapes$acknowledgeTracking(
      ServerPlayer player, ServerSubLevel ship, CustomPacketPayload extra, CallbackInfo callback) {
    // Sending after the native bundle preserves its packet limit and its ordered plot load.
    SableTrackingOrder.awaitPlot(player, ship);
  }

  @WrapOperation(
      method = "sendMovementUpdates",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/ryanhcode/sable/network/udp/SableUDPServer;isConnectedTo(Lnet/minecraft/server/level/ServerPlayer;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin invokes this callback in Sable.
  private boolean aeroscapes$waitForTrackedPlots(
      SableUDPServer network, ServerPlayer player, Operation<Boolean> original) {
    return !SableTrackingOrder.waitingForPlot(player) && original.call(network, player);
  }
}
