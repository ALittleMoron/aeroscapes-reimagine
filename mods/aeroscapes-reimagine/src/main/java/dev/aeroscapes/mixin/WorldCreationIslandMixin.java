package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.worldgen.client.StartingLocationControl;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$WorldTab")
abstract class WorldCreationIslandMixin {
  @Shadow @Final private Button customizeTypeButton;

  @Inject(
      method = "<init>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/screens/worldselection/SwitchGrid$Builder;build(Ljava/util/function/Consumer;)Lnet/minecraft/client/gui/screens/worldselection/SwitchGrid;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$addStartingLocation(
      CreateWorldScreen screen,
      CallbackInfo callback,
      @Local GridLayout.RowHelper row,
      @Local CycleButton<WorldCreationUiState.WorldTypeEntry> worldType) {
    WorldCreationUiState state = screen.getUiState();
    boolean island =
        state.getWorldType().preset() != null
            && state
                .getWorldType()
                .preset()
                .unwrapKey()
                .orElseThrow()
                .location()
                .equals(ResourceLocation.fromNamespaceAndPath("wover", "normal"));
    if (island) {
      worldType.active = false;
      customizeTypeButton.visible = false;
      state.addListener(changed -> worldType.active = false);
    }
    StartingLocationControl.add(state, row);
  }
}
