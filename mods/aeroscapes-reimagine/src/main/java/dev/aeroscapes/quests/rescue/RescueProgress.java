package dev.aeroscapes.quests.rescue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class RescueProgress {
  private static final int RECENT_LIMIT = 24;
  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, "aeroscapes_reimagine");
  private static final DeferredHolder<AttachmentType<?>, AttachmentType<Ledger>> LEDGER =
      ATTACHMENTS.register(
          "rescue_progress", () -> AttachmentType.serializable(Ledger::new).copyOnDeath().build());

  private RescueProgress() {}

  static void register(IEventBus bus) {
    ATTACHMENTS.register(bus);
  }

  public enum Outcome {
    COMPLETED,
    ABANDONED
  }

  public record Active(BlockPos site, UUID acceptance, int waterHeld, int foodHeld) {}

  public record Closure(BlockPos site, UUID acceptance, Outcome outcome, long gameTime) {}

  public record Snapshot(List<Active> active, List<Closure> recent) {}

  public static Snapshot snapshot(ServerPlayer player) {
    var ledger = player.getData(LEDGER);
    var inventory = RescueCamps.supplies(player);
    List<Active> active =
        ledger.active.entrySet().stream()
            .map(
                entry ->
                    new Active(
                        entry.getKey(), entry.getValue(), inventory.water(), inventory.food()))
            .toList();
    return new Snapshot(active, List.copyOf(ledger.recent));
  }

  public static boolean cancel(ServerPlayer player, BlockPos site, UUID acceptance) {
    return player.isAlive()
        && !player.isSpectator()
        && close(player, site, acceptance, Outcome.ABANDONED);
  }

  static boolean completed(ServerPlayer player, BlockPos site) {
    return player.getData(LEDGER).completed.contains(site);
  }

  @Nullable
  static UUID acceptance(ServerPlayer player, BlockPos site) {
    return player.getData(LEDGER).active.get(site);
  }

  static void accept(ServerPlayer player, BlockPos site) {
    var ledger = player.getData(LEDGER);
    if (!ledger.completed.contains(site))
      ledger.active.computeIfAbsent(site, ignored -> UUID.randomUUID());
  }

  static boolean complete(ServerPlayer player, BlockPos site, UUID acceptance) {
    return close(player, site, acceptance, Outcome.COMPLETED);
  }

  private static boolean close(
      ServerPlayer player, BlockPos site, UUID acceptance, Outcome outcome) {
    var ledger = player.getData(LEDGER);
    if (ledger.completed.contains(site) || !ledger.active.remove(site, acceptance)) return false;
    if (outcome == Outcome.COMPLETED) ledger.completed.add(site);
    ledger.recent.addFirst(
        new Closure(site, acceptance, outcome, player.server.overworld().getGameTime()));
    if (ledger.recent.size() > RECENT_LIMIT) ledger.recent.removeLast();
    return true;
  }

  private static final class Ledger implements INBTSerializable<CompoundTag> {
    private final Map<BlockPos, UUID> active = new LinkedHashMap<>();
    private final Set<BlockPos> completed = new HashSet<>();
    private final List<Closure> recent = new ArrayList<>();

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
      var tag = new CompoundTag();
      var activeRows = new ListTag();
      active.forEach((site, acceptance) -> activeRows.add(entry(site, acceptance)));
      tag.put("active", activeRows);
      tag.putLongArray(
          "completed", completed.stream().mapToLong(BlockPos::asLong).sorted().toArray());
      var closedRows = new ListTag();
      for (var closure : recent) {
        var row = entry(closure.site(), closure.acceptance());
        row.putBoolean("completed", closure.outcome() == Outcome.COMPLETED);
        row.putLong("game_time", closure.gameTime());
        closedRows.add(row);
      }
      tag.put("recent", closedRows);
      return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
      active.clear();
      completed.clear();
      recent.clear();
      for (long site : tag.getLongArray("completed")) completed.add(BlockPos.of(site));
      for (Tag value : tag.getList("active", Tag.TAG_COMPOUND)) {
        if (!(value instanceof CompoundTag row) || !validEntry(row)) continue;
        var site = BlockPos.of(row.getLong("site"));
        if (!completed.contains(site)) active.put(site, row.getUUID("acceptance"));
      }
      for (Tag value : tag.getList("recent", Tag.TAG_COMPOUND)) {
        if (recent.size() == RECENT_LIMIT) break;
        if (!(value instanceof CompoundTag row) || !validEntry(row)) continue;
        var outcome = row.getBoolean("completed") ? Outcome.COMPLETED : Outcome.ABANDONED;
        recent.add(
            new Closure(
                BlockPos.of(row.getLong("site")),
                row.getUUID("acceptance"),
                outcome,
                row.getLong("game_time")));
      }
    }

    private static boolean validEntry(CompoundTag row) {
      return row.contains("site", Tag.TAG_LONG) && row.hasUUID("acceptance");
    }

    private static CompoundTag entry(BlockPos site, UUID acceptance) {
      var row = new CompoundTag();
      row.putLong("site", site.asLong());
      row.putUUID("acceptance", acceptance);
      return row;
    }
  }
}
