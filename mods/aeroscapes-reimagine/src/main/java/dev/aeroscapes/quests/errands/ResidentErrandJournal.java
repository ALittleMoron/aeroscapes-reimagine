package dev.aeroscapes.quests.errands;

import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Key;
import dev.aeroscapes.quests.QuestJournalProtocol.Recent;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.otectus.mcaquests.api.event.QuestAbandonedEvent;
import dev.otectus.mcaquests.api.event.QuestCompletedEvent;
import dev.otectus.mcaquests.api.event.QuestEvent;
import dev.otectus.mcaquests.api.event.QuestFailedEvent;
import dev.otectus.mcaquests.quest.QuestManager;
import dev.otectus.mcaquests.quest.situation.QuestDefinitions;
import dev.otectus.mcaquests.state.ActiveQuest;
import dev.otectus.mcaquests.state.QuestCapabilities;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

public final class ResidentErrandJournal {
  private static final String HISTORY = "aeroscapes_resident_history";
  private static final int HISTORY_LIMIT = 20;

  private ResidentErrandJournal() {}

  static void register(IEventBus bus) {
    bus.addListener(ResidentErrandJournal::completed);
    bus.addListener(ResidentErrandJournal::abandoned);
    bus.addListener(ResidentErrandJournal::failed);
  }

  public static List<Active> active(ServerPlayer player) {
    if (!ModList.get().isLoaded("mcaquests")) return List.of();
    return QuestCapabilities.get(player).stream()
        .flatMap(data -> data.active().stream())
        .filter(ResidentErrandJournal::owned)
        .map(active -> row(player, active))
        .flatMap(Optional::stream)
        .toList();
  }

  public static boolean abandon(ServerPlayer player, UUID instance) {
    if (!ModList.get().isLoaded("mcaquests")) return false;
    return QuestCapabilities.get(player)
        .flatMap(
            data ->
                data.active().stream()
                    .filter(ResidentErrandJournal::owned)
                    .filter(active -> active.isInstance(instance) && !active.rewardClaimed())
                    .filter(active -> QuestDefinitions.resolve(active.questId()).isPresent())
                    .findFirst()
                    .map(
                        active ->
                            QuestManager.abandon(
                                player, active, QuestManager.resolveGiver(player, active), data)))
        .orElse(false);
  }

  private static boolean owned(ActiveQuest active) {
    return ResidentQuests.owns(active.questId());
  }

  private static Optional<Active> row(ServerPlayer player, ActiveQuest active) {
    return QuestDefinitions.resolve(active.questId())
        .map(active::resolve)
        .map(
            definition -> {
              var level = player.serverLevel();
              var title = definition.title(active.textResolver(player));
              var paused = QuestManager.suspensionReason(player, definition, active);
              boolean ready = QuestManager.isComplete(player, definition, active);
              var details = Component.empty();
              var status =
                  Component.translatable(
                      paused.isPresent()
                          ? "aeroscapes_reimagine.journal.status.on_hold"
                          : ready ? "mcaquests.status.ready" : "mcaquests.status.in_progress");
              Optional<GlobalPos> location = Optional.empty();
              Component next = Component.empty();
              int current = 0;
              int required = 0;
              for (int index = 0; index < definition.objectives().size(); index++) {
                var objective = definition.objectives().get(index);
                var objectiveProgress = active.progress(index);
                int count = objective.current(player, objectiveProgress);
                int total = objective.required();
                current += count;
                required += total;
                var description = objective.describe(player, active, objectiveProgress, level);
                if (index > 0) details.append("\n");
                details.append(description);
                if (!objective.isSatisfied(player, objectiveProgress)
                    && next.equals(Component.empty())) {
                  next = description;
                  location =
                      objective
                          .guidance(player, active, objectiveProgress, level)
                          .filter(
                              target ->
                                  target.kind()
                                      != dev.otectus.mcaquests.quest.guidance.GuidanceKind
                                          .INSTRUCTION)
                          .map(target -> GlobalPos.of(target.dimension(), target.pos()));
                }
              }
              if (ready) {
                next = ResidentQuests.line("journal.return", active.villagerName());
              }
              if (ready || location.isEmpty()) {
                location =
                    QuestCapabilities.get(player)
                        .flatMap(data -> data.knownPlaces().person(active.villagerUuid()))
                        .map(
                            person ->
                                GlobalPos.of(
                                    ResourceKey.create(Registries.DIMENSION, person.dimension()),
                                    person.pos()));
              }
              if (paused.isPresent()) next = Component.empty();
              return new Active(
                  new Key(Source.RESIDENTS, active.instance().toString()),
                  title,
                  status,
                  details,
                  ResidentQuests.line("journal.units", current, required),
                  next,
                  location,
                  current,
                  required,
                  !active.rewardClaimed(),
                  paused.orElse(Component.empty()));
            });
  }

  public record Closure(long gameTime, Recent row) {}

  public static List<Closure> history(ServerPlayer player) {
    List<Closure> result = new ArrayList<>();
    for (Tag tag : persisted(player).getList(HISTORY, Tag.TAG_COMPOUND)) {
      var entry = (CompoundTag) tag;
      ComponentSerialization.CODEC
          .parse(
              player.registryAccess().createSerializationContext(NbtOps.INSTANCE),
              entry.get("Title"))
          .result()
          .ifPresent(
              title ->
                  result.add(
                      new Closure(
                          entry.getLong("Time"),
                          new Recent(
                              Source.RESIDENTS,
                              title,
                              ResidentQuests.line("journal." + entry.getString("Outcome")),
                              entry.getString("Outcome").equals("completed")))));
    }
    return List.copyOf(result);
  }

  private static void completed(QuestCompletedEvent event) {
    record(event, "completed");
  }

  private static void abandoned(QuestAbandonedEvent event) {
    record(event, "abandoned");
  }

  private static void failed(QuestFailedEvent event) {
    record(event, event.getReason().name().toLowerCase(Locale.ROOT));
  }

  private static void record(QuestEvent event, String outcome) {
    if (!ResidentQuests.owns(event.getQuestId())) return;
    ServerPlayer player = event.getPlayer();
    var title =
        event
            .getDefinition()
            .title(dev.otectus.mcaquests.quest.template.PlaceholderResolver.forPlayer(player));
    ComponentSerialization.CODEC
        .encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), title)
        .result()
        .ifPresent(
            encoded -> {
              var persisted = persisted(player);
              var history = persisted.getList(HISTORY, Tag.TAG_COMPOUND);
              var entry = new CompoundTag();
              entry.put("Title", encoded);
              entry.putString("Outcome", outcome);
              entry.putLong("Time", player.getServer().overworld().getGameTime());
              history.addFirst(entry);
              if (history.size() > HISTORY_LIMIT) history.removeLast();
              persisted.put(HISTORY, history);
              player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            });
  }

  private static CompoundTag persisted(ServerPlayer player) {
    return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
  }
}
