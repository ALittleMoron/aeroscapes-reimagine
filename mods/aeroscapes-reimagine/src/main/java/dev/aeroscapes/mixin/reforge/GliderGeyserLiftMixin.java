package dev.aeroscapes.mixin.reforge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.alittlemorecraft.endurance.movement.glider.GliderFlight;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(
    targets = "eu.midnightdust.motschen.rocks.block.blockentity.OverworldGeyserBlockEntity",
    remap = false)
abstract class GliderGeyserLiftMixin {
  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/player/Player;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"),
      require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$keepOneGeyserLift(
      Player player, MobEffectInstance lift, Operation<Boolean> nativeLift) {
    return !GliderFlight.isOpen(player) && nativeLift.call(player, lift);
  }
}
