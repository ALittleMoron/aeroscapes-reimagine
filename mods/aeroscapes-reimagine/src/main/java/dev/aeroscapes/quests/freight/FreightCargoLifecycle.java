package dev.aeroscapes.quests.freight;

import com.ladderstar.adq.ADQSchematicManager;
import com.ladderstar.adq.CargoAssembler;
import com.ladderstar.adq.DeliveryTracker;
import com.ladderstar.adq.MarkerManager;
import com.ladderstar.adq.QuestBoardMenuHandler;
import com.ladderstar.adq.QuestGenerator;
import com.ladderstar.adq.QuestModel;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.neoforge.event.ForgeSableSubLevelContainerReadyEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Retains exactly the Sable bodies belonging to an active freight contract. */
public final class FreightCargoLifecycle {
  private static final Set<UUID> REMOVED_ROOTS = new HashSet<>();
  private static final String CARGO = "aeroscapes_reimagine:freight_cargo";
  private static final SubLevelLoadingTicketType<UUID> TICKET =
      SubLevelLoadingTicketType.create(ResourceLocation.parse(CARGO), UUIDUtil.CODEC);

  private FreightCargoLifecycle() {}

  public static void register() {
    IslandFreightRoutes.register();
    NeoForge.EVENT_BUS.addListener(FreightCargoLifecycle::containerReady);
    NeoForge.EVENT_BUS.addListener(FreightCargoLifecycle::checkLostCargo);
    NeoForge.EVENT_BUS.addListener(FreightCargoLifecycle::serverStopping);
  }

  private static void containerReady(ForgeSableSubLevelContainerReadyEvent event) {
    if (!(event.getContainer() instanceof ServerSubLevelContainer container)) return;
    container.addObserver(
        new SubLevelObserver() {
          @Override
          public void onSubLevelRemoved(SubLevel body, SubLevelRemovalReason reason) {
            if (reason == SubLevelRemovalReason.REMOVED && body instanceof ServerSubLevel server) {
              var cargo = marker(server);
              if (cargo != null) {
                container.removeForceLoadTicket(server, TICKET, cargo.getUUID("quest"));
                if (server.getUniqueId().equals(cargo.getUUID("root")))
                  REMOVED_ROOTS.add(server.getUniqueId());
              }
            }
          }
        });
  }

  private static void checkLostCargo(ServerTickEvent.Post event) {
    var level = event.getServer().overworld();
    var container = ServerSubLevelContainer.getContainer(level);
    if (container == null) return;
    var removed = Set.copyOf(REMOVED_ROOTS);
    REMOVED_ROOTS.clear();
    for (var quest : List.copyOf(QuestGenerator.getAvailableQuests())) {
      var root = quest.getCargoEntityId();
      if (quest.getAcceptedBy() == null
          || quest.isCompleted()
          || !quest.isCargoPickedUp()
          || root == null) continue;
      // Normal completion and cancellation remove the root before clearing the contract.
      var loaded = container.getSubLevel(root);
      if (!removed.contains(root)
          && !(loaded instanceof ServerSubLevel body
              && body.boundingBox().maxY() < level.getMinBuildHeight() - 8)) continue;
      closeLostCargo(level, quest);
    }
  }

  private static void closeLostCargo(ServerLevel level, QuestModel quest) {
    FreightQuests.record(level, quest, FreightQuests.Outcome.LOST);
    CargoAssembler.removeCargo(level, quest);
    var server = level.getServer();
    var owner = server.getPlayerList().getPlayer(quest.getAcceptedBy());
    if (owner != null) {
      MarkerManager.clearMarkers(owner, quest);
      owner.sendSystemMessage(FreightText.message("lost"));
    }
    QuestGenerator.getAvailableQuests().remove(quest);
    QuestGenerator.saveQuests();
    QuestBoardMenuHandler.resyncToAllPlayers(server);
  }

  private static void serverStopping(ServerStoppingEvent event) {
    REMOVED_ROOTS.clear();
    var level = event.getServer().overworld();
    if (level == null) return;
    for (var quest : QuestGenerator.getAvailableQuests()) {
      if (quest.getAcceptedBy() != null) DeliveryTracker.releaseForcedChunk(level, quest);
    }
  }

  public static void identifyRoot(
      ServerSubLevel body, QuestModel quest, int width, int height, int depth) {
    var cargo = new CompoundTag();
    cargo.putUUID("root", body.getUniqueId());
    cargo.putUUID("quest", quest.getQuestId());
    var blocks = new ListTag();
    var center = body.getPlot().getCenterBlock();
    var origin = center.offset(-width / 2, 0, -depth / 2);
    for (var pos :
        BlockPos.betweenClosed(origin, origin.offset(width - 1, height - 1, depth - 1))) {
      var state = body.getLevel().getBlockState(pos);
      if (state.isAir()) continue;
      var block = new CompoundTag();
      block.putLong("pos", pos.subtract(center).asLong());
      block.putString("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
      blocks.add(block);
    }
    cargo.put("blocks", blocks);
    identify(body, cargo);
  }

  public static void identifyFragment(ServerSubLevel body, ServerSubLevel parent) {
    var source = marker(parent);
    if (source == null) return;
    var cargo = new CompoundTag();
    cargo.putUUID("root", source.getUUID("root"));
    cargo.putUUID("quest", source.getUUID("quest"));
    identify(body, cargo);
  }

  private static void identify(ServerSubLevel body, CompoundTag cargo) {
    var data = body.getUserDataTag();
    if (data == null) data = new CompoundTag();
    data.put(CARGO, cargo);
    body.setUserDataTag(data);
    ServerSubLevelContainer.getContainer(body.getLevel())
        .addForceLoadTicket(body, TICKET, cargo.getUUID("quest"));
  }

  private static @Nullable CompoundTag marker(ServerSubLevel body) {
    var data = body.getUserDataTag();
    if (data == null || !data.contains(CARGO, Tag.TAG_COMPOUND)) return null;
    var cargo = data.getCompound(CARGO);
    return cargo.hasUUID("root") && cargo.hasUUID("quest") ? cargo : null;
  }

  public static boolean isFragment(ServerSubLevel body) {
    var cargo = marker(body);
    return cargo != null && !body.getUniqueId().equals(cargo.getUUID("root"));
  }

  public static boolean isFragmentOf(ServerSubLevel body, UUID root) {
    var cargo = marker(body);
    return cargo != null && root.equals(cargo.getUUID("root")) && !root.equals(body.getUniqueId());
  }

  public static @Nullable ServerSubLevel cargoAt(ServerLevel level, BlockPos pos) {
    var container = ServerSubLevelContainer.getContainer(level);
    var plot = container == null ? null : container.getPlot(new ChunkPos(pos));
    return plot != null && plot.getSubLevel() instanceof ServerSubLevel body && marker(body) != null
        ? body
        : null;
  }

  public static boolean hasClearSpawnVolume(
      ServerLevel level, BlockPos pad, int width, int height, int depth) {
    var container = ServerSubLevelContainer.getContainer(level);
    if (container == null) return false;
    var origin = pad.offset(-width / 2, 0, -depth / 2);
    var volume =
        new BoundingBox3d(
            origin.getX(),
            origin.getY(),
            origin.getZ(),
            origin.getX() + width,
            origin.getY() + height,
            origin.getZ() + depth);
    for (var body : container.queryIntersecting(volume)) {
      if (!body.isRemoved()) return false;
    }
    return true;
  }

  public static boolean settledOnPad(ServerSubLevel body, BlockPos pad) {
    var bounds = body.boundingBox();
    var floor = pad.below();
    var level = body.getLevel();
    var state = level.getBlockState(floor);
    return Math.abs(bounds.minY() - pad.getY()) < 0.65
        && Math.abs((bounds.minX() + bounds.maxX()) * 0.5 - (pad.getX() + 0.5)) < 2.5
        && Math.abs((bounds.minZ() + bounds.maxZ()) * 0.5 - (pad.getZ() + 0.5)) < 2.5
        && body.latestLinearVelocity.lengthSquared() < 0.25
        && state.getFluidState().isEmpty()
        && state.isFaceSturdy(level, floor, Direction.UP);
  }

  public static int remainingBlocks(ServerSubLevel body, QuestModel quest) {
    var center = body.getPlot().getCenterBlock();
    var cargo = marker(body);
    int remaining = 0;
    if (cargo != null) {
      var blocks = cargo.getList("blocks", Tag.TAG_COMPOUND);
      for (int index = 0; index < blocks.size(); index++) {
        var block = blocks.getCompound(index);
        var pos = center.offset(BlockPos.of(block.getLong("pos")));
        var state = body.getLevel().getBlockState(pos);
        if (!state.isAir()
            && BuiltInRegistries.BLOCK
                .getKey(state.getBlock())
                .toString()
                .equals(block.getString("block"))) remaining++;
      }
      return remaining;
    }
    var template = ADQSchematicManager.getSchematic(body.getLevel(), quest.getSchematicName());
    if (template == null) return 0;
    var size = template.getSize();
    var origin = center.offset(-size.getX() / 2, 0, -size.getZ() / 2);
    for (var pos :
        ADQSchematicManager.getNonAirRelativePositions(body.getLevel(), quest.getSchematicName())) {
      if (!body.getLevel().getBlockState(origin.offset(pos)).isAir()) remaining++;
    }
    return remaining;
  }
}
