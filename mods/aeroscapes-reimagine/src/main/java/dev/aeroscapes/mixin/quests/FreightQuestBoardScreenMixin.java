package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.QuestModel;
import com.ladderstar.adq.client.QuestBoardScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.quests.freight.FreightText;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = QuestBoardScreen.class, remap = false)
public abstract class FreightQuestBoardScreenMixin {
  @Unique
  private static final Pattern AEROSCAPES_TIMER =
      Pattern.compile("(?:Next Quest In|Next contract in): (\\d+)m (\\d+)s");

  @WrapOperation(
      method = "refreshWidgets",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into refreshWidgets.
  private MutableComponent aeroscapes$localButtons(
      String title, Operation<MutableComponent> original) {
    return switch (title) {
      case "Abandon Contract" -> FreightText.message("board.abandon");
      case "Reissue Compass" -> FreightText.message("board.reissue");
      case "Previous Page" -> FreightText.message("board.previous");
      case "Next Page" -> FreightText.message("board.next");
      case "Accept Contract" -> FreightText.message("board.accept");
      case "Flight Manual" -> FreightText.message("board.manual");
      case "Admin: Generate Contract" -> FreightText.message("board.generate");
      case "Admin: Fill Contracts" -> FreightText.message("board.fill");
      case "Admin: Wipe All Quests" -> FreightText.message("board.wipe");
      case "Admin: Reload Data" -> FreightText.message("board.reload");
      default -> original.call(title);
    };
  }

  @WrapOperation(
      method = "renderWindow",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/ladderstar/adq/QuestModel;getName()Ljava/lang/String;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into renderWindow.
  private String aeroscapes$localTitle(QuestModel quest, Operation<String> original) {
    return FreightText.title(original.call(quest)).getString();
  }

  @WrapOperation(
      method = "renderWindow",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/ladderstar/adq/QuestModel;getDescription()Ljava/lang/String;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into renderWindow.
  private String aeroscapes$localRoute(QuestModel quest, Operation<String> original) {
    return FreightText.description(original.call(quest)).getString();
  }

  @ModifyVariable(method = "drawCenteredNoShadow", at = @At("HEAD"), argsOnly = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into drawCenteredNoShadow.
  private String aeroscapes$localHeading(String title) {
    String key =
        switch (title) {
          case "FLIGHT LEDGER" -> "board.ledger";
          case "ACTIVE CONTRACT" -> "board.active";
          case "No contracts posted." -> "board.empty";
          default -> null;
        };
    if (key != null) return FreightText.message(key).getString();
    var timer = AEROSCAPES_TIMER.matcher(title);
    return timer.matches()
        ? FreightText.message("board.timer", timer.group(1), timer.group(2)).getString()
        : title;
  }

  @WrapOperation(
      method = "renderWindow",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into renderWindow.
  private int aeroscapes$localCoordinates(
      GuiGraphics graphics,
      Font font,
      String text,
      int x,
      int y,
      int color,
      boolean shadow,
      Operation<Integer> original) {
    return original.call(graphics, font, aeroscapes$field(text), x, y, color, shadow);
  }

  @ModifyVariable(method = "drawWrappedText", at = @At("HEAD"), argsOnly = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into drawWrappedText.
  private String aeroscapes$localDetails(String text) {
    return aeroscapes$field(text);
  }

  @Unique
  private static String aeroscapes$field(String text) {
    if (text.startsWith("§9Pickup pos: §0"))
      return FreightText.message("board.pickup", text.substring("§9Pickup pos: §0".length()))
          .getString();
    if (text.startsWith("§9Delivery pos: §0"))
      return FreightText.message("board.destination", text.substring("§9Delivery pos: §0".length()))
          .getString();
    if (text.startsWith("§9Mass: §0") && text.endsWith(" kpg"))
      return FreightText.message(
              "board.mass", text.substring("§9Mass: §0".length(), text.length() - " kpg".length()))
          .getString();
    for (String prefix : new String[] {"§9Distance: §0", "§9Route: §0"}) {
      if (text.startsWith(prefix) && text.endsWith(" blocks"))
        return FreightText.message(
                "board.distance",
                text.substring(prefix.length(), text.length() - " blocks".length()))
            .getString();
    }
    for (String prefix : new String[] {"§2Rewards: §0", "§2Pay: §0"}) {
      if (text.startsWith(prefix))
        return FreightText.message("board.pay", text.substring(prefix.length())).getString();
    }
    return text;
  }
}
