package dev.aeroscapes.mixin.tailoring;

import net.minecraft.network.protocol.PacketFlow;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xox.labvorty.weaversparadise.data.network.ClothcraftingNetworkMultiMessage;

@Pseudo
@Mixin(
    targets = "xox.labvorty.weaversparadise.data.network.ClothcraftingNetworkMultiMessage",
    remap = false)
abstract class ClothcraftingPacketMixin {
  @Inject(method = "handleData", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$useAuthoritativeStation(
      ClothcraftingNetworkMultiMessage message, IPayloadContext context, CallbackInfo callback) {
    if (context.flow() == PacketFlow.SERVERBOUND) callback.cancel();
  }
}
