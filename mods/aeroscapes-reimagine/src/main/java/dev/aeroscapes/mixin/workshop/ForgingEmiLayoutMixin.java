package dev.aeroscapes.mixin.workshop;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.emi.emi.api.widget.TextWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.stirdrem.overgeared.compat.emi.ForgingEmiRecipe", remap = false)
abstract class ForgingEmiLayoutMixin {
  @Unique private static final int LABEL_X = 7;
  @Unique private static final int LABEL_TOP = 64;
  @Unique private static final int LINE_HEIGHT = 10;

  @ModifyReturnValue(method = "getDisplayHeight", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private int aeroscapes$reserveRequirementRows(int original) {
    return LABEL_TOP + 3 * LINE_HEIGHT + 2;
  }

  @ModifyArg(
      method = "addWidgets",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private String aeroscapes$nameAnvilRequirement(String key) {
    return "aeroscapes_reimagine.forging.emi.anvil";
  }

  @ModifyArg(
      method = "addWidgets",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/MutableComponent;append(Lnet/minecraft/network/chat/Component;)Lnet/minecraft/network/chat/MutableComponent;",
              ordinal = 1))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private Component aeroscapes$nameAnvilMaterial(Component material) {
    if (material.getContents() instanceof TranslatableContents text) {
      return switch (text.getKey()) {
        case "gui.overgeared.tier.stone" ->
            Component.translatable("aeroscapes_reimagine.forging.emi.tier.stone");
        case "gui.overgeared.tier.iron" ->
            Component.translatable("aeroscapes_reimagine.forging.emi.tier.iron");
        default -> material;
      };
    }
    return material;
  }

  @Redirect(
      method = "addWidgets",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/emi/emi/api/widget/WidgetHolder;addText(Lnet/minecraft/network/chat/Component;IIIZ)Ldev/emi/emi/api/widget/TextWidget;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private TextWidget aeroscapes$drawRequirements(
      WidgetHolder widgets, Component text, int oldX, int oldY, int color, boolean shadow) {
    boolean hits = oldY == 6;
    int y = hits ? LABEL_TOP : LABEL_TOP + LINE_HEIGHT;
    int maxLines = hits ? 1 : 2;
    int width = widgets.getWidth() - 2 * LABEL_X;
    var lines = Minecraft.getInstance().font.split(text, width);
    var first = widgets.addText(lines.getFirst(), LABEL_X, y, 0xFF303030, false);
    if (maxLines == 2 && lines.size() >= 2) {
      widgets.addText(lines.get(1), LABEL_X, y + LINE_HEIGHT, 0xFF303030, false);
    }
    if (lines.size() > maxLines) {
      widgets.addTooltipText(List.of(text), LABEL_X, y, width, maxLines * LINE_HEIGHT);
    }
    return first;
  }
}
