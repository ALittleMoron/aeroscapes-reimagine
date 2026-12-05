package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.progression.client.SkillPointNoticeHud;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.yungnickyoung.minecraft.travelerstitles.render.TitleRenderer", remap = false)
abstract class TravelerTitleNoticeMixin {
  @Shadow public boolean isTextCentered;
  @Shadow public int titleYOffset;
  @Shadow public float titleTextSize;
  @Shadow public Component displayedSubTitle;

  @Inject(
      method = "renderText",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/GuiGraphics;pose()Lcom/mojang/blaze3d/vertex/PoseStack;",
              ordinal = 0))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$reserveTitleSpace(
      float partialTick, GuiGraphics graphics, CallbackInfo callback) {
    if (isTextCentered) {
      float top = (titleYOffset - 2) * titleTextSize;
      float bottom = (titleYOffset + (displayedSubTitle == null ? 11 : 25)) * titleTextSize;
      SkillPointNoticeHud.placeTitle(top, bottom);
    }
  }
}
