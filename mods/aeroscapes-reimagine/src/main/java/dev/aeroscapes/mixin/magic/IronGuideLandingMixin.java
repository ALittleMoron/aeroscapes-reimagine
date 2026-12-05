package dev.aeroscapes.mixin.magic;

import dev.aeroscapes.magic.client.IronGuideText;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "vazkii.patchouli.client.book.gui.GuiBookLanding", remap = false)
abstract class IronGuideLandingMixin {
  @ModifyArg(
      method = "init()V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;",
              ordinal = 0),
      index = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private String aeroscapes$guideLanding(String original) {
    return IronGuideText.landing(
        original, Minecraft.getInstance().getLanguageManager().getSelected());
  }
}
