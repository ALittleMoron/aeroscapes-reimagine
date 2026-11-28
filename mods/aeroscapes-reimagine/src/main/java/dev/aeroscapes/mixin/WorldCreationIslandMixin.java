package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.worldgen.client.StartingLocationControl;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
abstract class WorldCreationIslandMixin {
  @Inject(
      method = "<init>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/screens/worldselection/SwitchGrid$Builder;build(Ljava/util/function/Consumer;)Lnet/minecraft/client/gui/screens/worldselection/SwitchGrid;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$addStartingLocation(
      CreateWorldScreen screen, CallbackInfo callback, @Local GridLayout.RowHelper row) {
    StartingLocationControl.add(screen.getUiState(), row);
  }
}
