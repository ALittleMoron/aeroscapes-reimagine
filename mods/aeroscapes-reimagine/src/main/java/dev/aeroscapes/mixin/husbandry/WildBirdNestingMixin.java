package dev.aeroscapes.mixin.husbandry;

import dev.aeroscapes.atmosphere.SeasonalBirdVisits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "aqario.fowlplay.common.entity.bird.BirdEntity", remap = false)
abstract class WildBirdNestingMixin implements SeasonalBirdVisits.NativeSleep {
  @Unique private SeasonalBirdVisits.Visit aeroscapes$gardenVisit;

  @Override
  @Shadow
  public abstract boolean isSleeping();

  @Override
  @Shadow
  public abstract void goToSleep();

  @Override
  @Shadow
  public abstract void wakeUp();

  @Inject(method = "tick", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$visitGarden(CallbackInfo callback) {
    Mob bird = (Mob) (Object) this;
    if (bird.level() instanceof ServerLevel level && SeasonalBirdVisits.applies(bird)) {
      if (aeroscapes$gardenVisit == null) aeroscapes$gardenVisit = new SeasonalBirdVisits.Visit();
      aeroscapes$gardenVisit.tick(bird, this, level);
    }
  }

  @Inject(method = "wakeUp", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$finishBriefGardenRest(CallbackInfo callback) {
    // Fowl Play's ordinary daytime wake-up task runs outside its REST activity.
    if (aeroscapes$gardenVisit != null && aeroscapes$gardenVisit.holdsRest((Mob) (Object) this)) {
      callback.cancel();
    }
  }

  @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$saveOnlyNativeSleep(CompoundTag tag, CallbackInfo callback) {
    if (aeroscapes$gardenVisit != null && aeroscapes$gardenVisit.scriptedSleep()) {
      tag.putBoolean("sleeping", false);
    }
  }
}
