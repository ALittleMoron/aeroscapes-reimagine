package dev.aeroscapes.mixin.reforge.endurance;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.equipment.GliderReforge;
import io.github.alittlemorecraft.endurance.movement.StaminaReserve;
import io.github.alittlemorecraft.endurance.movement.glider.GliderFlight;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GliderFlight.class, remap = false)
abstract class EnduranceGliderReforgeMixin {
  @ModifyReturnValue(method = "steering", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static float aeroscapes$steering(float speed, Player player) {
    return GliderReforge.steering(player, speed);
  }

  @ModifyReturnValue(method = "glideMovement", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Vec3 aeroscapes$landing(Vec3 velocity, @Local(argsOnly = true) Player player) {
    boolean available = player.isCreative() || StaminaReserve.get(player).hasAvailableStamina();
    return GliderReforge.limitLanding(player, velocity, available);
  }
}
