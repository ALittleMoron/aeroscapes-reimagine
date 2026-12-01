package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.DeliveryTracker;
import com.ladderstar.adq.QuestModel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.quests.freight.FreightCargoLifecycle;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.freight.FreightText;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Iterator;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DeliveryTracker.class, remap = false)
public abstract class FreightDeliveryTrackerMixin {
  @Unique
  private static final TicketType<UUID> AEROSCAPES_CARGO_TICKET =
      TicketType.create("aeroscapes_reimagine_freight_cargo", UUID::compareTo);

  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/players/PlayerList;getPlayer(Ljava/util/UUID;)Lnet/minecraft/server/level/ServerPlayer;",
              ordinal = 1))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into tick.
  private static ServerPlayer aeroscapes$overworldPilot(
      PlayerList players, UUID owner, Operation<ServerPlayer> original) {
    var player = original.call(players, owner);
    return player != null && player.level().dimension() == Level.OVERWORLD ? player : null;
  }

  @WrapOperation(
      method = {"tick", "releaseForcedChunk"},
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/server/level/ServerLevel;setChunkForced(IIZ)Z"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into tick and releaseForcedChunk.
  private static boolean aeroscapes$scopedTicket(
      ServerLevel level,
      int x,
      int z,
      boolean add,
      Operation<Boolean> original,
      @Local QuestModel quest) {
    var chunks = level.getChunkSource();
    var position = new ChunkPos(x, z);
    if (add) chunks.addRegionTicket(AEROSCAPES_CARGO_TICKET, position, 2, quest.getQuestId());
    else chunks.removeRegionTicket(AEROSCAPES_CARGO_TICKET, position, 2, quest.getQuestId());
    return true;
  }

  @Inject(method = "completeQuest", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into completeQuest.
  private static void aeroscapes$completed(
      ServerPlayer player,
      QuestModel quest,
      Iterator<QuestModel> iterator,
      int remainingBlocks,
      CallbackInfo callback) {
    FreightQuests.record(player.serverLevel(), quest, FreightQuests.Outcome.DELIVERED);
  }

  @WrapOperation(
      method = "failQuest",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/ladderstar/adq/QuestModel;setAcceptedBy(Ljava/util/UUID;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into failQuest.
  private static void aeroscapes$expired(
      QuestModel quest,
      UUID owner,
      Operation<Void> original,
      @Local(argsOnly = true) ServerLevel level) {
    FreightQuests.record(level, quest, FreightQuests.Outcome.EXPIRED);
    original.call(quest, owner);
  }

  @WrapOperation(
      method = {"tick", "completeQuest", "failQuest"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into tick and completeQuest and failQuest.
  private static void aeroscapes$localFeedback(
      ServerPlayer player, Component text, Operation<Void> original) {
    original.call(player, FreightText.nativeMessage(text));
  }

  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into tick.
  private static void aeroscapes$localTracking(
      ServerPlayer player, Component text, boolean overlay, Operation<Void> original) {
    original.call(player, FreightText.nativeMessage(text), overlay);
  }

  @WrapOperation(
      method = {"tick", "completeQuest", "failQuest"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into tick and completeQuest and failQuest.
  private static void aeroscapes$localBroadcast(
      PlayerList players, Component text, boolean overlay, Operation<Void> original) {
    original.call(players, FreightText.nativeMessage(text), overlay);
  }

  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/ladderstar/adq/DeliveryTracker;countRemainingSublevelBlocks(Lnet/minecraft/server/level/ServerLevel;Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lcom/ladderstar/adq/QuestModel;)I"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // The native payout still owns scaling and reward delivery.
  private static int aeroscapes$remainingOriginalCargo(
      ServerLevel level, ServerSubLevel body, QuestModel quest, Operation<Integer> original) {
    return FreightCargoLifecycle.remainingBlocks(body, quest);
  }

  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/ladderstar/adq/DeliveryTracker;completeQuest(Lnet/minecraft/server/level/ServerPlayer;Lcom/ladderstar/adq/QuestModel;Ljava/util/Iterator;I)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into tick.
  private static void aeroscapes$unloadOnPad(
      ServerPlayer player,
      QuestModel quest,
      Iterator<QuestModel> iterator,
      int remainingBlocks,
      Operation<Void> original,
      @Local ServerSubLevel cargo) {
    if (FreightCargoLifecycle.settledOnPad(cargo, quest.getEndingPos()))
      original.call(player, quest, iterator, remainingBlocks);
    else player.displayClientMessage(FreightText.message("lower_on_pad"), true);
  }

  @ModifyConstant(method = "completeQuest", constant = @Constant(doubleValue = 500.0))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into completeQuest.
  private static double aeroscapes$ordinaryExperience(double original) {
    return 60.0;
  }

  @WrapOperation(
      method = "completeQuest",
      at = @At(value = "INVOKE", target = "Ljava/lang/Math;round(D)J", ordinal = 0))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into completeQuest.
  private static long aeroscapes$proportionalReward(double reward, Operation<Long> original) {
    return (long) Math.floor(reward + 1.0e-9);
  }
}
