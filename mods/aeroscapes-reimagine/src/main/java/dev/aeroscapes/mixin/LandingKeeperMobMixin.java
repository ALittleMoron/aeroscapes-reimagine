package dev.aeroscapes.mixin;

import dev.aeroscapes.quests.keepers.LandingKeepers;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Mob.class)
abstract class LandingKeeperMobMixin {
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  @ModifyVariable(method = "setNoAi", at = @At("HEAD"), argsOnly = true)
  private boolean aeroscapes$keepAssignedStation(boolean noAi) {
    // Providers reset ordinary villagers' mobility as they mature and register for work.
    return noAi || (Object) this instanceof Villager villager && LandingKeepers.isKeeper(villager);
  }
}
