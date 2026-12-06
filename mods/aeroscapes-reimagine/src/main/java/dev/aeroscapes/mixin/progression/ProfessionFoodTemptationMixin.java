package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.progression.HerdingPractice;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.FollowTemptation;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FollowTemptation.class)
abstract class ProfessionFoodTemptationMixin {
  @Inject(
      method =
          "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/PathfinderMob;J)V",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$observeFoodWalkTarget(
      ServerLevel level, PathfinderMob mob, long time, CallbackInfo callback) {
    var walk = mob.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
    if (mob instanceof Animal animal
        && walk != null
        && walk.getTarget() instanceof EntityTracker target
        && target.getEntity() instanceof Player player
        && mob.getBrain().getMemory(MemoryModuleType.TEMPTING_PLAYER).orElse(null) == player) {
      HerdingPractice.follow(mob, player, animal::isFood, this);
    } else {
      HerdingPractice.stop(mob, this);
    }
  }

  @Inject(
      method =
          "stop(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/PathfinderMob;J)V",
      at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$stopFollowing(
      ServerLevel level, PathfinderMob mob, long time, CallbackInfo callback) {
    HerdingPractice.stop(mob, this);
  }
}
