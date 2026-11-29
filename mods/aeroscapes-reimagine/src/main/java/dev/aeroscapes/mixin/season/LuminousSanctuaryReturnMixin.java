package dev.aeroscapes.mixin.season;

import dev.aeroscapes.season.SanctuaryReturn;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "net.mcreator.luminousnether.procedures.SanctuaryTpProcedureProcedure",
    remap = false)
abstract class LuminousSanctuaryReturnMixin {
  @Inject(
      method =
          "execute(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/Entity;level()Lnet/minecraft/world/level/Level;"),
      cancellable = true,
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$returnDirectly(
      Event event, LevelAccessor level, Entity caster, CallbackInfo callback) {
    if (caster instanceof ServerPlayer player) {
      SanctuaryReturn.finish(player);
      callback.cancel();
    }
  }
}
