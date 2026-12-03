package dev.aeroscapes.mixin.movement;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.yori3o.yo_hooks.common.event.ClientEvents;
import com.yori3o.yo_hooks.common.util.interfaces.PlayerWithHookData;
import dev.aeroscapes.movement.SharedStamina;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ClientEvents.class, remap = false)
public abstract class StaminaHookClientReelMixin {
  @WrapWithCondition(
      method = "clientTickKeybindsHandler",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/yori3o/yo_hooks/common/network/ClientSender;climb(ZZ)V",
              ordinal = 0),
      require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$sendUpwardReel(
      boolean up, boolean sound, @Local(argsOnly = true) Player player) {
    return !SharedStamina.blocksHookReel(player);
  }

  @WrapOperation(
      method = "clientTickKeybindsHandler",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/yori3o/yo_hooks/common/util/interfaces/PlayerWithHookData;yo_hooks$setClimbing(ZI)V",
              ordinal = 0),
      require = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$predictUpwardReel(
      PlayerWithHookData data,
      boolean up,
      int agility,
      Operation<Void> original,
      @Local(argsOnly = true) Player player) {
    boolean allowed = !SharedStamina.blocksHookReel(player);
    original.call(data, up && allowed, allowed ? agility : 0);
  }
}
