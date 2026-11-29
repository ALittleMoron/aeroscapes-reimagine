package dev.aeroscapes.mixin;

import dev.aeroscapes.worldgen.ColonyClaimSafety;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.minecolonies.core.network.messages.server.CreateColonyMessage", remap = false)
abstract class ColonyCreationMixin {
  @Shadow @Final private BlockPos townHall;

  @Inject(method = "onExecute", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$checkBeforeReactivating(
      IPayloadContext context, ServerPlayer player, CallbackInfo callback) {
    if (!player.serverLevel().isLoaded(townHall)
        || !ColonyClaimSafety.canFound(
            player.serverLevel(), townHall, ColonyClaimSafety.foundingRadius())) {
      player.displayClientMessage(
          Component.translatable("aeroscapes_reimagine.settlement.claim_unavailable"), true);
      callback.cancel();
    }
  }
}
