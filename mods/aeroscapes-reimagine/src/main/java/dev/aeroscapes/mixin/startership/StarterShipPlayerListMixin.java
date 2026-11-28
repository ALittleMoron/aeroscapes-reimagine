package dev.aeroscapes.mixin.startership;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.worldgen.StarterShips;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
public abstract class StarterShipPlayerListMixin {
  @WrapOperation(
      method = "placeNewPlayer",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/players/PlayerList;load(Lnet/minecraft/server/level/ServerPlayer;)Ljava/util/Optional;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private Optional<CompoundTag> aeroscapes$firstJoin(
      PlayerList list, ServerPlayer player, Operation<Optional<CompoundTag>> original) {
    var saved = original.call(list, player);
    if (saved.isEmpty()) StarterShips.firstJoin(player);
    return saved;
  }

  @Inject(method = "respawn", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$finishStarterShipRespawn(
      ServerPlayer previous,
      boolean conqueredEnd,
      Entity.RemovalReason reason,
      CallbackInfoReturnable<ServerPlayer> callback) {
    StarterShips.finishRespawn(previous, callback.getReturnValue());
  }
}
