package dev.aeroscapes.mixin.atmosphere;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "eu.midnightdust.core.MidnightLib", remap = false)
public abstract class MidnightLibLookAndFeelMixin {
  @ModifyArg(
      method = "onInitializeClient()V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ljava/lang/System;setProperty(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"),
      index = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private String aeroscapes$useOffscreenAwtOnWayland(String requested) {
    // MidnightLib enables desktop AWT before querying Swing's look and feel.
    // An unavailable X11 connection also breaks Java2D texture generation later in startup.
    return "Linux".equals(System.getProperty("os.name"))
            && "wayland".equals(System.getenv("XDG_SESSION_TYPE"))
        ? "true"
        : requested;
  }
}
