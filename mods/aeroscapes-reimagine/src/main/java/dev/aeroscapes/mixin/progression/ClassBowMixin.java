package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.equipment.combat.RangedProficiency;
import dev.aeroscapes.races.ClassTraits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(BowItem.class)
abstract class ClassBowMixin {
  private static final float UNDERTRAINED_VELOCITY = 0.76F;
  private static final float UNDERTRAINED_STEADY_SPREAD = 1.25F;
  private static final float UNDERTRAINED_UNSTEADY_SPREAD = 2.0F;

  @ModifyArgs(
      method = "releaseUsing",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/BowItem;shoot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;Ljava/util/List;FFZLnet/minecraft/world/entity/LivingEntity;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$classBow(Args args) {
    if (args.get(1) instanceof ServerPlayer player) {
      boolean full = args.get(7);
      float velocity = ClassTraits.bowVelocity(player, full, args.get(5));
      float spread = ClassTraits.bowSpread(player, args.get(6));
      if (RangedProficiency.untrainedOrdinaryBow(args.get(3), player)) {
        velocity *= UNDERTRAINED_VELOCITY;
        spread *=
            full && ClassTraits.steadyBowStance(player)
                ? UNDERTRAINED_STEADY_SPREAD
                : UNDERTRAINED_UNSTEADY_SPREAD;
      }
      args.set(5, velocity);
      args.set(6, spread);
    }
  }
}
