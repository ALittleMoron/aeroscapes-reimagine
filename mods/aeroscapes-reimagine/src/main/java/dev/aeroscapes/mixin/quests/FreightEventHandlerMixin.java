package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.ADQConfig;
import com.ladderstar.adq.ADQEventHandler;
import com.ladderstar.adq.CargoAssembler;
import com.ladderstar.adq.QuestGenerator;
import com.ladderstar.adq.QuestModel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.context.CommandContext;
import dev.aeroscapes.quests.freight.FreightCargoLifecycle;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.freight.FreightText;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ADQEventHandler.class, remap = false)
public abstract class FreightEventHandlerMixin {
  @WrapOperation(
      method = {"hasCompassInInventory", "onPlayerLoggedIn"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into hasCompassInInventory and
  // onPlayerLoggedIn.
  private static Object aeroscapes$compassIdentity(
      ItemStack stack, DataComponentType<?> type, Operation<Object> original) {
    return FreightText.providerCompassIdentity(stack, original.call(stack, type));
  }

  @WrapOperation(
      method = {
        "checkAndSetActionCooldown",
        "openBoardCommand",
        "reloadCommand",
        "cancelQuestCommand",
        "reissueCompassCommand",
        "adminGenerateCommand",
        "adminCompleteCommand",
        "adminDeleteCommand",
        "adminDeleteAllCommand",
        "lambda$adminDeleteAllCommand$10",
        "lambda$adminDeleteCommand$9",
        "lambda$adminGenerateCommand$8",
        "lambda$reloadCommand$7"
      },
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into checkAndSetActionCooldown and
  // openBoardCommand and reloadCommand and cancelQuestCommand and
  // reissueCompassCommand and adminGenerateCommand and
  // adminCompleteCommand and adminDeleteCommand and
  // adminDeleteAllCommand and lambda$adminDeleteAllCommand$10 and
  // lambda$adminDeleteCommand$9 and lambda$adminGenerateCommand$8
  // and lambda$reloadCommand$7.
  private static MutableComponent aeroscapes$localCommandFeedback(
      String text, Operation<MutableComponent> original) {
    return FreightText.nativeMessage(original.call(text)).copy();
  }

  @WrapOperation(
      method = "cancelQuestCommand",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into cancelQuestCommand.
  private static void aeroscapes$localCommandBroadcast(
      PlayerList players, Component text, boolean overlay, Operation<Void> original) {
    original.call(players, FreightText.nativeMessage(text), overlay);
  }

  @Inject(
      method = "onBlockBreak",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into onBlockBreak.
  private static void aeroscapes$onlyAssembledCargo(
      BlockEvent.BreakEvent event, CallbackInfo callback) {
    callback.cancel();
  }

  @Inject(method = "onBlockPlace", at = @At("HEAD"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Entity placement must not replenish missing freight.
  private static void aeroscapes$doNotBuildOnCargo(
      BlockEvent.EntityPlaceEvent event, CallbackInfo callback) {
    if (event.getLevel() instanceof ServerLevel level
        && FreightCargoLifecycle.cargoAt(level, event.getPos()) != null) event.setCanceled(true);
  }

  @Inject(method = "onBlockBreak", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Sable fragments have their own plot origins.
  private static void aeroscapes$fragmentWithoutSalvage(
      BlockEvent.BreakEvent event, CallbackInfo callback) {
    if (!(event.getLevel() instanceof ServerLevel level)) return;
    var body = FreightCargoLifecycle.cargoAt(level, event.getPos());
    if (body == null || !FreightCargoLifecycle.isFragment(body)) return;
    event.setCanceled(true);
    if (!ADQConfig.ENABLE_CARGO_INVULNERABILITY.get()) {
      level.setBlockAndUpdate(event.getPos(), Blocks.AIR.defaultBlockState());
      event.getPlayer().sendSystemMessage(FreightText.message("no_salvage"));
    }
    callback.cancel();
  }

  @Inject(method = "onExplosionDetonate", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into onExplosionDetonate.
  private static void aeroscapes$explosionWithoutSalvage(
      ExplosionEvent.Detonate event, CallbackInfo callback) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || ADQConfig.ENABLE_CARGO_INVULNERABILITY.get()) return;
    event
        .getAffectedBlocks()
        .removeIf(
            position -> {
              if (!aeroscapes$isCargo(level, position)) return false;
              level.setBlockAndUpdate(position, Blocks.AIR.defaultBlockState());
              return true;
            });
  }

  @Inject(method = "onLivingDestroyBlock", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into onLivingDestroyBlock.
  private static void aeroscapes$mobDamageWithoutSalvage(
      LivingDestroyBlockEvent event, CallbackInfo callback) {
    if (event.getEntity().level() instanceof ServerLevel level
        && !ADQConfig.ENABLE_CARGO_INVULNERABILITY.get()
        && aeroscapes$isCargo(level, event.getPos())) {
      event.setCanceled(true);
      level.setBlockAndUpdate(event.getPos(), Blocks.AIR.defaultBlockState());
    }
  }

  @Unique
  private static boolean aeroscapes$isCargo(ServerLevel level, BlockPos position) {
    var container = ServerSubLevelContainer.getContainer(level);
    if (container == null) return false;
    var plot = container.getPlot(new ChunkPos(position));
    if (plot == null || !(plot.getSubLevel() instanceof ServerSubLevel body)) return false;
    return QuestGenerator.getAvailableQuests().stream()
        .anyMatch(
            quest -> {
              UUID cargo = quest.getCargoEntityId();
              return cargo != null
                  && quest.getAcceptedBy() != null
                  && !quest.isCompleted()
                  && (cargo.equals(body.getUniqueId())
                      || CargoAssembler.isDescendantOf(body, cargo, level));
            });
  }

  @WrapOperation(
      method = "onBlockBreak",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into onBlockBreak.
  private static void aeroscapes$localDamage(
      ServerPlayer player, Component text, Operation<Void> original) {
    original.call(player, FreightText.nativeMessage(text));
  }

  @WrapOperation(
      method = "cancelQuestCommand",
      at =
          @At(
              value = "INVOKE",
              target = "Lcom/ladderstar/adq/QuestModel;setAcceptedBy(Ljava/util/UUID;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into cancelQuestCommand.
  private static void aeroscapes$commandAbandoned(
      QuestModel quest,
      UUID owner,
      Operation<Void> original,
      @Local(argsOnly = true) CommandContext<CommandSourceStack> context) {
    FreightQuests.record(context.getSource().getLevel(), quest, FreightQuests.Outcome.ABANDONED);
    original.call(quest, owner);
  }
}
