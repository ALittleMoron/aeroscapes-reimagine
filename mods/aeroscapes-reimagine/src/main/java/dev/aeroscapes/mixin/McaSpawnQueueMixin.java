package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.conczin.mca.server.SpawnQueue", remap = false)
abstract class McaSpawnQueueMixin {
  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/concurrent/ConcurrentLinkedQueue;poll()Ljava/lang/Object;"),
      require = 3,
      allow = 3)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private Object aeroscapes$pollCurrentServer(
      ConcurrentLinkedQueue<?> queue, Operation<Object> original) {
    Object pending;
    // MCA's static queues survive when the player closes an integrated server.
    do {
      pending = original.call(queue);
    } while (pending instanceof Mob mob
        && mob.level() instanceof ServerLevel level
        && !level.getServer().isSameThread());
    return pending;
  }
}
