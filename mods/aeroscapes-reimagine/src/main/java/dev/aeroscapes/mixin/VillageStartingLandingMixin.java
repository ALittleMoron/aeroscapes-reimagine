package dev.aeroscapes.mixin;

import dev.aeroscapes.worldgen.VillageStartingLanding;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class VillageStartingLandingMixin {
  @Inject(method = "adjustSpawnLocation", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$keepVillageLanding(
      ServerLevel level, BlockPos spawn, CallbackInfoReturnable<BlockPos> callback) {
    var dimensions = ((ServerPlayer) (Object) this).getDimensions(Pose.STANDING);
    if (VillageStartingLanding.matchesSafeLanding(level, spawn, dimensions))
      callback.setReturnValue(spawn);
  }
}
