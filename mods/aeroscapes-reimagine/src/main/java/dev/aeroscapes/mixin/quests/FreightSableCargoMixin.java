package dev.aeroscapes.mixin.quests;

import dev.aeroscapes.quests.freight.FreightCargoLifecycle;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerSubLevel.class, remap = false)
public abstract class FreightSableCargoMixin {
  @Inject(method = "setSplitFrom", at = @At("TAIL"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Sable clears its transient lineage after tracking sync.
  private void aeroscapes$retainFreightOwnership(
      ServerSubLevel parent, Pose3d pose, CallbackInfo callback) {
    FreightCargoLifecycle.identifyFragment((ServerSubLevel) (Object) this, parent);
  }
}
