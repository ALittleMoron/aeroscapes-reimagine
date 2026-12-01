package dev.aeroscapes.quests;

import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Key;
import dev.aeroscapes.quests.QuestJournalProtocol.Recent;
import dev.aeroscapes.quests.QuestJournalProtocol.Result;
import dev.aeroscapes.quests.QuestJournalProtocol.Snapshot;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.errands.ResidentErrandJournal;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.rescue.RescueCamps;
import dev.aeroscapes.quests.rescue.RescueProgress;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

public final class QuestJournal {
  private static final int RECENT_LIMIT = 24;

  private QuestJournal() {}

  public static Snapshot snapshot(ServerPlayer player, int sequence, Result actionResult) {
    var active = new ArrayList<Active>();
    var recent = new ArrayList<TimedClosure>();

    if (ModList.get().isLoaded("mcaquests")) {
      active.addAll(ResidentErrandJournal.active(player));
      for (var entry : ResidentErrandJournal.history(player)) {
        recent.add(new TimedClosure(entry.gameTime(), entry.row()));
      }
    }

    if (ModList.get().isLoaded("aeronautics_delivery_quests")) {
      FreightQuests.active(player).ifPresent(entry -> active.add(freight(entry)));
      for (var entry : FreightQuests.history(player)) {
        var result =
            switch (entry.outcome()) {
              case DELIVERED -> text("result.completed");
              case ABANDONED -> text("result.abandoned");
              case EXPIRED -> text("result.expired");
              case LOST -> text("result.cargo_lost");
            };
        recent.add(
            new TimedClosure(
                entry.closedAt(),
                new Recent(
                    Source.FREIGHT,
                    entry.title(),
                    result,
                    entry.outcome() == FreightQuests.Outcome.DELIVERED)));
      }
    }

    var rescues = RescueProgress.snapshot(player);
    for (var entry : rescues.active()) active.add(rescue(entry));
    for (var entry : rescues.recent()) {
      boolean completed = entry.outcome() == RescueProgress.Outcome.COMPLETED;
      var result = text(completed ? "result.completed" : "result.abandoned");
      recent.add(
          new TimedClosure(
              entry.gameTime(),
              new Recent(Source.RESCUES, text("rescue.title"), result, completed)));
    }

    var history =
        recent.stream()
            .sorted(Comparator.comparingLong(TimedClosure::time).reversed())
            .limit(RECENT_LIMIT)
            .map(TimedClosure::row)
            .toList();
    return new Snapshot(sequence, active, history, actionResult);
  }

  public static boolean abandon(ServerPlayer player, Key key) {
    if (!player.isAlive() || player.isSpectator()) return false;
    return switch (key.source()) {
      case RESIDENTS ->
          ModList.get().isLoaded("mcaquests")
              && ResidentErrandJournal.active(player).stream()
                  .filter(entry -> entry.canAbandon() && entry.key().equals(key))
                  .findFirst()
                  .map(
                      entry ->
                          ResidentErrandJournal.abandon(player, UUID.fromString(key.acceptance())))
                  .orElse(false);
      case FREIGHT ->
          ModList.get().isLoaded("aeronautics_delivery_quests")
              && FreightQuests.active(player)
                  .filter(entry -> entry.canCancel() && freightKey(entry).equals(key))
                  .map(entry -> FreightQuests.cancel(player, entry.questId(), entry.acceptance()))
                  .orElse(false);
      case RESCUES ->
          RescueProgress.snapshot(player).active().stream()
              .filter(entry -> rescueKey(entry).equals(key))
              .findFirst()
              .map(entry -> RescueProgress.cancel(player, entry.site(), entry.acceptance()))
              .orElse(false);
    };
  }

  private static Active freight(FreightQuests.Active entry) {
    boolean travelling = entry.cargoPickedUp();
    var status = text(travelling ? "status.transit" : "status.pickup");
    var objective = text("freight.objective", entry.pickupName(), entry.destinationName());
    var next =
        travelling
            ? text("freight.next_delivery", entry.destinationName())
            : text("freight.next_pickup", entry.pickupName());
    return new Active(
        freightKey(entry),
        entry.title(),
        status,
        objective,
        Component.empty(),
        next,
        overworldPosition(travelling ? entry.destination() : entry.pickup()),
        0,
        0,
        entry.canCancel(),
        Component.empty());
  }

  private static Key freightKey(FreightQuests.Active entry) {
    return new Key(Source.FREIGHT, entry.questId() + "/" + entry.acceptance());
  }

  private static Active rescue(RescueProgress.Active entry) {
    int water = Math.min(entry.waterHeld(), RescueCamps.WATER_COUNT);
    int food = Math.min(entry.foodHeld(), RescueCamps.FOOD_COUNT);
    int required = RescueCamps.WATER_COUNT + RescueCamps.FOOD_COUNT;
    var status = text(water + food >= required ? "status.ready" : "status.active");
    var waterLabel = RescueCamps.waterName();
    var foodLabel = Items.BREAD.getDescription();
    var objective =
        Component.translatable(
            "aeroscapes_reimagine.rescue.supplies",
            RescueCamps.WATER_COUNT,
            waterLabel,
            RescueCamps.FOOD_COUNT,
            foodLabel);
    var progress =
        Component.translatable(
            "aeroscapes_reimagine.rescue.progress",
            water,
            RescueCamps.WATER_COUNT,
            waterLabel,
            food,
            RescueCamps.FOOD_COUNT,
            foodLabel);
    return new Active(
        rescueKey(entry),
        text("rescue.title"),
        status,
        objective,
        progress,
        text("rescue.next"),
        overworldPosition(entry.site()),
        water + food,
        required,
        true,
        Component.empty());
  }

  private static Key rescueKey(RescueProgress.Active entry) {
    return new Key(Source.RESCUES, entry.acceptance().toString());
  }

  private static Optional<GlobalPos> overworldPosition(BlockPos position) {
    return Optional.ofNullable(position).map(pos -> GlobalPos.of(Level.OVERWORLD, pos));
  }

  private static Component text(String key, Object... arguments) {
    return Component.translatable("aeroscapes_reimagine.journal." + key, arguments);
  }

  private record TimedClosure(long time, Recent row) {}
}
