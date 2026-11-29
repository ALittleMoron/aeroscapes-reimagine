package dev.aeroscapes.mixin.season;

import dev.aeroscapes.season.SanctuaryReturn;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "net.mcreator.luminousnether.procedures.RitualofSanctuaryButtonProcedure",
    remap = false)
abstract class LuminousSanctuaryCastMixin {
  @Inject(
      method =
          "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/inventory/Slot;remove(I)Lnet/minecraft/world/item/ItemStack;"),
      cancellable = true,
      allow = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$requireSafeDestination(
      LevelAccessor level, double x, double y, double z, Entity caster, CallbackInfo callback) {
    if (caster instanceof ServerPlayer player && !SanctuaryReturn.canCast(player))
      callback.cancel();
  }
}
