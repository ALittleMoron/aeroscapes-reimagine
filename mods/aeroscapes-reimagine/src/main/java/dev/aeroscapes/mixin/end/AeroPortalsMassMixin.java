package dev.aeroscapes.mixin.end;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.breakinblocks.aeroportals.portal.SableBridge", remap = false)
abstract class AeroPortalsMassMixin {
  @Inject(method = "rebuildPhysicsData", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$restorePlotMass(
      ServerLevel level,
      ServerSubLevel ship,
      ServerSubLevelContainer container,
      CallbackInfo callback) {
    if (ship.getPlot().getBoundingBox() == BoundingBox3i.EMPTY) return;
    // AeroPortals replays collider changes as new blocks after Sable has already counted them.
    ship.buildMassTracker();
    var physics = container.physicsSystem();
    ship.updateMergedMassData((float) physics.getPartialPhysicsTick());
    physics.getPipeline().onStatsChanged(ship);
  }
}
