package dev.aeroscapes.quests.freight;

import com.ladderstar.adq.QuestBoardMenuHandler;
import com.ladderstar.adq.QuestGenerator;
import com.ladderstar.adq.QuestModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;

/** Read model and observed terminal events. The provider alone owns contracts and payouts. */
public final class FreightQuests {
  private FreightQuests() {}

  public enum Outcome {
    DELIVERED,
    ABANDONED,
    EXPIRED,
    LOST
  }

  public record Active(
      UUID questId,
      long acceptance,
      Component title,
      Component pickupName,
      BlockPos pickup,
      Component destinationName,
      BlockPos destination,
      boolean cargoPickedUp,
      boolean canCancel) {}

  public record Closed(
      UUID questId, long acceptance, Component title, Outcome outcome, long closedAt) {}

  public static Optional<Active> active(ServerPlayer player) {
    if (!ModList.get().isLoaded("aeronautics_delivery_quests")) return Optional.empty();
    return owned(player.getUUID())
        .map(
            quest ->
                new Active(
                    quest.getQuestId(),
                    quest.getAcceptedTime(),
                    FreightText.title(quest.getName()),
                    FreightText.namedStop(quest.getDescription(), true),
                    quest.getStartingPos(),
                    FreightText.namedStop(quest.getDescription(), false),
                    quest.getEndingPos(),
                    quest.isCargoPickedUp(),
                    true));
  }

  public static List<Closed> history(ServerPlayer player) {
    List<HistoryRow> rows = History.get(player.server).entries.get(player.getUUID());
    return rows == null
        ? List.of()
        : rows.stream()
            .map(
                row ->
                    new Closed(
                        row.id(),
                        row.acceptance(),
                        FreightText.title(row.title()),
                        row.outcome(),
                        row.closedAt()))
            .toList();
  }

  public static boolean cancel(ServerPlayer player, UUID questId, long acceptance) {
    if (!ModList.get().isLoaded("aeronautics_delivery_quests")) return false;
    var match =
        owned(player.getUUID())
            .filter(
                quest ->
                    quest.getQuestId().equals(questId) && quest.getAcceptedTime() == acceptance);
    if (match.isEmpty()) return false;
    QuestBoardMenuHandler.handleQuestCancel(player);
    return match.get().getAcceptedBy() == null;
  }

  public static Optional<QuestModel> owned(UUID owner) {
    return QuestGenerator.getAvailableQuests().stream()
        .filter(quest -> owner.equals(quest.getAcceptedBy()) && !quest.isCompleted())
        .findFirst();
  }

  public static long nextAcceptance(MinecraftServer server, long now) {
    var history = History.get(server);
    history.lastAcceptance = Math.max(now, history.lastAcceptance + 1);
    history.setDirty();
    return history.lastAcceptance;
  }

  public static void record(ServerLevel level, QuestModel quest, Outcome outcome) {
    UUID owner = quest.getAcceptedBy();
    if (owner == null || quest.getAcceptedTime() <= 0) return;
    var history = History.get(level.getServer());
    var rows = history.entries.computeIfAbsent(owner, ignored -> new ArrayList<>());
    if (rows.stream()
        .anyMatch(
            row ->
                row.id().equals(quest.getQuestId()) && row.acceptance() == quest.getAcceptedTime()))
      return;
    rows.addFirst(
        new HistoryRow(
            quest.getQuestId(),
            quest.getAcceptedTime(),
            quest.getName(),
            outcome,
            level.getServer().overworld().getGameTime()));
    if (rows.size() > History.LIMIT) rows.removeLast();
    history.setDirty();
  }

  private record HistoryRow(
      UUID id, long acceptance, String title, Outcome outcome, long closedAt) {}

  private static final class History extends SavedData {
    private static final int LIMIT = 24;
    private final Map<UUID, List<HistoryRow>> entries = new HashMap<>();
    private long lastAcceptance;

    private static History get(MinecraftServer server) {
      return server
          .overworld()
          .getDataStorage()
          .computeIfAbsent(
              new Factory<>(History::new, History::load), "aeroscapes_freight_history");
    }

    private static History load(CompoundTag tag, HolderLookup.Provider registries) {
      var history = new History();
      history.lastAcceptance = tag.getLong("last_acceptance");
      ListTag players = tag.getList("players", Tag.TAG_COMPOUND);
      for (int index = 0; index < players.size(); index++) {
        CompoundTag player = players.getCompound(index);
        if (!player.hasUUID("owner")) continue;
        ListTag entries = player.getList("history", Tag.TAG_COMPOUND);
        var rows = new ArrayList<HistoryRow>();
        for (int entry = 0; entry < entries.size() && rows.size() < LIMIT; entry++) {
          var row = entries.getCompound(entry);
          if (!row.hasUUID("quest")) continue;
          for (Outcome outcome : Outcome.values()) {
            if (outcome.name().equals(row.getString("outcome"))) {
              rows.add(
                  new HistoryRow(
                      row.getUUID("quest"),
                      row.getLong("acceptance"),
                      row.getString("title"),
                      outcome,
                      row.getLong("closed")));
              break;
            }
          }
        }
        if (!rows.isEmpty()) history.entries.put(player.getUUID("owner"), rows);
      }
      return history;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      tag.putLong("last_acceptance", lastAcceptance);
      var players = new ListTag();
      entries.forEach(
          (owner, history) -> {
            var player = new CompoundTag();
            player.putUUID("owner", owner);
            var rows = new ListTag();
            for (var row : history) {
              var entry = new CompoundTag();
              entry.putUUID("quest", row.id());
              entry.putLong("acceptance", row.acceptance());
              entry.putString("title", row.title());
              entry.putString("outcome", row.outcome().name());
              entry.putLong("closed", row.closedAt());
              rows.add(entry);
            }
            player.put("history", rows);
            players.add(player);
          });
      tag.put("players", players);
      return tag;
    }
  }
}
