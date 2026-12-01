package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.QuestBoardMenuHandler;
import com.ladderstar.adq.QuestModel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.freight.FreightText;
import java.util.UUID;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = QuestBoardMenuHandler.class, remap = false)
public abstract class FreightQuestBoardMixin {
  @WrapOperation(
      method = "hasCompassInInventory",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into hasCompassInInventory.
  private static Object aeroscapes$compassIdentity(
      ItemStack stack, DataComponentType<?> type, Operation<Object> original) {
    return FreightText.providerCompassIdentity(stack, original.call(stack, type));
  }

  @WrapOperation(
      method = {
        "handleAdminGenerate",
        "handleAdminFill",
        "handleAdminDeleteAll",
        "handleAdminReload"
      },
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into handleAdminGenerate and handleAdminFill
  // and handleAdminDeleteAll and handleAdminReload.
  private static MutableComponent aeroscapes$localAdminFeedback(
      String text, Operation<MutableComponent> original) {
    return FreightText.nativeMessage(original.call(text)).copy();
  }

  @WrapOperation(
      method = {"handleQuestAccept", "handleQuestCancel"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into handleQuestAccept and
  // handleQuestCancel.
  private static void aeroscapes$localBroadcast(
      PlayerList players, Component text, boolean overlay, Operation<Void> original) {
    original.call(players, FreightText.nativeMessage(text), overlay);
  }

  @Inject(method = "handleQuestAccept", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into handleQuestAccept.
  private static void aeroscapes$overworldAccept(
      ServerPlayer player, UUID questId, CallbackInfo callback) {
    if (player.level().dimension() != Level.OVERWORLD) {
      player.sendSystemMessage(FreightText.message("overworld"));
      callback.cancel();
    }
  }

  @WrapOperation(
      method = "handleQuestAccept",
      at = @At(value = "INVOKE", target = "Lcom/ladderstar/adq/QuestModel;setAcceptedTime(J)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into handleQuestAccept.
  private static void aeroscapes$acceptance(
      QuestModel quest,
      long now,
      Operation<Void> original,
      @Local(argsOnly = true) ServerPlayer player) {
    original.call(quest, FreightQuests.nextAcceptance(player.server, now));
  }

  @WrapOperation(
      method = "handleQuestCancel",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/ladderstar/adq/QuestModel;setAcceptedBy(Ljava/util/UUID;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into handleQuestCancel.
  private static void aeroscapes$abandoned(
      QuestModel quest,
      UUID owner,
      Operation<Void> original,
      @Local(argsOnly = true) ServerPlayer player) {
    FreightQuests.record(player.serverLevel(), quest, FreightQuests.Outcome.ABANDONED);
    original.call(quest, owner);
  }

  @WrapOperation(
      method = {"handleQuestAccept", "handleQuestCancel", "handleCompassReissue"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into handleQuestAccept and handleQuestCancel
  // and handleCompassReissue.
  private static void aeroscapes$localFeedback(
      ServerPlayer player, Component text, Operation<Void> original) {
    original.call(player, FreightText.nativeMessage(text));
  }
}
