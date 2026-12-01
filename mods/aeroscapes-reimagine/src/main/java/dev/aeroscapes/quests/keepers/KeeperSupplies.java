package dev.aeroscapes.quests.keepers;

import com.mojang.serialization.MapCodec;
import dev.otectus.mcaquests.api.McaQuestsApi;
import dev.otectus.mcaquests.api.event.QuestAcceptedEvent;
import dev.otectus.mcaquests.quest.condition.QuestCondition;
import dev.otectus.mcaquests.quest.condition.QuestConditionType;
import dev.otectus.mcaquests.quest.condition.QuestContext;
import dev.otectus.mcaquests.quest.objective.ObjectiveProgress;
import dev.otectus.mcaquests.quest.objective.QuestObjective;
import dev.otectus.mcaquests.quest.objective.QuestObjectiveType;
import dev.otectus.mcaquests.state.ActiveQuest;
import dev.otectus.mcaquests.state.QuestCapabilities;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

final class KeeperSupplies {
  private static final ResourceLocation QUEST = id("keeper_repair_supplies");
  private static final String STOCK_CYCLE = "aeroscapes_keeper_stock_cycle";
  private static final int COST = 8;
  private static QuestConditionType<Shortage> condition;
  private static QuestObjectiveType<Restock> objective;

  private KeeperSupplies() {}

  static void register() {
    condition =
        McaQuestsApi.registerCondition(id("keeper_stock_low"), MapCodec.unit(Shortage.INSTANCE));
    objective =
        McaQuestsApi.registerObjective(id("keeper_restock"), MapCodec.unit(Restock.INSTANCE));
    NeoForge.EVENT_BUS.addListener(KeeperSupplies::accept);
  }

  private static void accept(QuestAcceptedEvent event) {
    if (!event.getQuestId().equals(QUEST) || supply(event.getVillager()) == null) return;
    QuestCapabilities.get(event.getPlayer())
        .flatMap(data -> data.find(QUEST, event.getVillager().getUUID()))
        .ifPresent(
            active -> {
              var progress = active.progress(0);
              progress.setTargetUuid(event.getVillager().getUUID());
              progress
                  .extra()
                  .putInt(STOCK_CYCLE, event.getVillager().getPersistentData().getInt(STOCK_CYCLE));
            });
  }

  private static @Nullable MerchantOffer supply(Entity keeper) {
    if (!(keeper instanceof Villager villager)
        || !LandingKeepers.REPAIR.equals(
            keeper.getPersistentData().getString(LandingKeepers.SCENE))) return null;
    var offers = villager.getOffers();
    return offers.isEmpty() ? null : offers.getFirst();
  }

  private static @Nullable Entity shortage(ServerPlayer player, ObjectiveProgress progress) {
    var id = progress.targetUuid();
    if (id == null) return null;
    var entity = player.serverLevel().getEntity(id);
    var offer = supply(entity);
    return offer != null
            && offer.isOutOfStock()
            && entity.getPersistentData().getInt(STOCK_CYCLE)
                == progress.extra().getInt(STOCK_CYCLE)
        ? entity
        : null;
  }

  private enum Shortage implements QuestCondition {
    INSTANCE;

    @Override
    public QuestConditionType<?> type() {
      return condition;
    }

    @Override
    public boolean test(QuestContext context) {
      var offer = supply(context.villager());
      return offer != null && offer.isOutOfStock();
    }
  }

  private enum Restock implements QuestObjective {
    INSTANCE;

    @Override
    public QuestObjectiveType<?> type() {
      return objective;
    }

    @Override
    public Component describe() {
      return LandingKeepers.text("restock", COST, Items.SPRUCE_PLANKS.getDescription());
    }

    @Override
    public int required() {
      return COST;
    }

    @Override
    public int current(ServerPlayer player, ObjectiveProgress progress) {
      return Math.min(COST, player.getInventory().countItem(Items.SPRUCE_PLANKS));
    }

    @Override
    public Optional<Component> unavailableReason(
        ServerPlayer player, ActiveQuest quest, ObjectiveProgress progress, ServerLevel level) {
      var target = progress.targetUuid();
      if (target == null) return Optional.empty();
      var keeper = level.getEntity(target);
      if (keeper != null
          && keeper.getPersistentData().getInt(STOCK_CYCLE)
              != progress.extra().getInt(STOCK_CYCLE)) {
        return Optional.of(LandingKeepers.text("restocked"));
      }
      return Optional.empty();
    }

    @Override
    public boolean isSatisfied(ServerPlayer player, ObjectiveProgress progress) {
      return shortage(player, progress) != null && current(player, progress) == COST;
    }

    @Override
    public void consumeOnTurnIn(ServerPlayer player, ObjectiveProgress progress) {
      var keeper = shortage(player, progress);
      if (keeper == null) return;
      var offer = supply(keeper);
      if (offer == null) return;
      var inventory = player.getInventory();
      int remaining = COST;
      for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
        var stack = inventory.getItem(slot);
        if (!stack.is(Items.SPRUCE_PLANKS)) continue;
        int amount = Math.min(remaining, stack.getCount());
        stack.shrink(amount);
        remaining -= amount;
      }
      inventory.setChanged();
      offer.resetUses();
      keeper
          .getPersistentData()
          .putInt(STOCK_CYCLE, keeper.getPersistentData().getInt(STOCK_CYCLE) + 1);
    }
  }

  private static ResourceLocation id(String name) {
    return ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", name);
  }
}
