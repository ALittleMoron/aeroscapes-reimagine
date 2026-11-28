package dev.aeroscapes.mixin.household;

import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.jkvin114.displaydelight.events.DisplayEvents", remap = false)
abstract class DisplayDelightPlacementMixin {
  @Inject(method = "onCheck", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$keepServingComponents(
      PlayerInteractEvent.RightClickBlock event, CallbackInfo callback) {
    // Display Delight stores the food's registry ID and loses stack-specific changes.
    if (!event.getItemStack().getComponentsPatch().isEmpty()) {
      callback.cancel();
    }
  }
}
