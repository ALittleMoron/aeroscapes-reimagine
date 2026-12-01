package dev.aeroscapes.mixin.end;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.breakinblocks.aeroportals.portal.PortalTeleport", remap = false)
abstract class AeroPortalsFeedbackMixin {
  @ModifyExpressionValue(
      method = "messageLift",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static MutableComponent aeroscapes$describeRaisedArrival(
      MutableComponent original, @Local(argsOnly = true) double lift) {
    return Component.translatableWithFallback(
        "chat.aeroscapes_reimagine.end_portal.raised", original.getString(), Math.round(lift));
  }

  @ModifyExpressionValue(
      method = "messageAbort",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static MutableComponent aeroscapes$describeBlockedArrival(
      MutableComponent original,
      @Local(argsOnly = true, ordinal = 1) ServerLevel destination,
      @Local(argsOnly = true) BlockPos blocker,
      @Local(argsOnly = true) BlockState state) {
    return Component.translatableWithFallback(
        "chat.aeroscapes_reimagine.end_portal.blocked",
        original.getString(),
        destination.dimension().location().toString(),
        state.getBlock().getName(),
        blocker.getX(),
        blocker.getY(),
        blocker.getZ());
  }

  @ModifyReturnValue(method = "isAboard", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$includeSeatedRiders(
      boolean aboard,
      @Local(argsOnly = true) ServerPlayer player,
      @Local(argsOnly = true) ServerSubLevel ship) {
    // Sable tracks riders through their vehicle and standing players through collision.
    return aboard || Sable.HELPER.getVehicleSubLevel(player) == ship;
  }

  @ModifyExpressionValue(
      method = "captureRiders",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Vec3 aeroscapes$projectRiderPosition(
      Vec3 position, @Local(argsOnly = true) ServerLevel level) {
    return Sable.HELPER.projectOutOfSubLevel(level, position);
  }
}
