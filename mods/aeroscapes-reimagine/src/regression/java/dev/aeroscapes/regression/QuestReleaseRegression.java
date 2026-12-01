package dev.aeroscapes.regression;

import com.ladderstar.adq.DeliveryTracker;
import com.ladderstar.adq.QuestBoardMenuHandler;
import com.ladderstar.adq.QuestGenerator;
import com.ladderstar.adq.QuestModel;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.quests.QuestJournal;
import dev.aeroscapes.quests.QuestJournalProtocol.Result;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.freight.FreightText;
import dev.aeroscapes.quests.freight.FreightVillageAccess;
import dev.aeroscapes.quests.freight.IslandFreightRoutes;
import dev.aeroscapes.testship.TestAirshipBlueprint;
import dev.aeroscapes.testship.TestShips;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.index.SimBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.Ticket;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/** Dedicated checks of the native board, Sable cargo and owner-local test freighter. */
public final class QuestReleaseRegression {
  private static final UUID PILOT = UUID.fromString("4a73271f-e71e-412c-924e-41017eb1804d");
  private static final UUID OBSERVER = UUID.fromString("88ed8cab-8089-4773-90fa-2e674b0dbe09");
  private final ServerLevel level;
  private final TestShipPlayerSession pilot;
  private final TestShipPlayerSession observer;
  private Loss pendingLoss;
  private int waited;
  private boolean finished;

  private QuestReleaseRegression(ServerLevel level) {
    this.level = level;
    var spawn = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
    pilot = TestShipPlayerSession.create(level, PILOT, "FreightPilot", spawn, null);
    observer = TestShipPlayerSession.create(level, OBSERVER, "FreightObserver", spawn, null);
    ProgressionRegression.listPlayer(level, pilot.player, true);
    ProgressionRegression.listPlayer(level, observer.player, true);
  }

  public static void start(ServerLevel level) {
    var fixture = new QuestReleaseRegression(level);
    NeoForge.EVENT_BUS.addListener(fixture::tick);
    NeoForge.EVENT_BUS.addListener(fixture::stop);
    QuestGenerator.generateNewQuestAsync(level, PILOT);
  }

  private void tick(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer() || finished) return;
    if (++waited > 3300) {
      close();
      throw new IllegalStateException("Named freight generation timed out");
    }
    try {
      if (pendingLoss != null) {
        verifyLossClosed();
        return;
      }
      pilot.tick();
      observer.tick();
      if (QuestGenerator.getAvailableQuests().isEmpty()) {
        if (!QuestGenerator.isGenerating() && waited % 100 == 0)
          QuestGenerator.generateNewQuestAsync(level, PILOT);
        return;
      }
      var route = QuestGenerator.getAvailableQuests().getFirst();
      verifyRoute(route);
      verifyVillageWalk();
      verifyAbandonment(route);
      var intact = deliver(reoffer(route), false);
      var damaged = deliver(reoffer(route), true);
      require(
          intact.emeralds() > 0 && damaged.emeralds() < intact.emeralds(),
          "Missing cargo reduced the item payout: intact=" + intact + " damaged=" + damaged);
      require(
          intact.experience() > 0 && damaged.experience() < intact.experience(),
          "Missing cargo reduced the experience payout: intact=" + intact + " damaged=" + damaged);
      if (Boolean.getBoolean("aeroscapes.regression.freightFixture")) verifyFreighter();
      startLoss(reoffer(route), intact, damaged);
    } catch (CommandSyntaxException failure) {
      throw new IllegalStateException("Freight fixture command failed", failure);
    } finally {
      if (pendingLoss == null && !QuestGenerator.getAvailableQuests().isEmpty()) close();
    }
  }

  private void verifyRoute(QuestModel quest) {
    String[] route = quest.getDescription().split("\\|", -1);
    require(
        route.length == 5 && route[0].equals("aeroscapes:route"),
        "A native board offer identifies both named stops");
    require(
        !new ChunkPos(quest.getStartingPos()).equals(new ChunkPos(quest.getEndingPos())),
        "Freight uses distinct stops");
    verifyStop(route[1], quest.getStartingPos());
    verifyStop(route[2], quest.getEndingPos());
    LogUtils.getLogger()
        .info(
            "Freight route {} at {} to {} at {}",
            route[1],
            quest.getStartingPos().toShortString(),
            route[2],
            quest.getEndingPos().toShortString());
  }

  private void verifyStop(String id, BlockPos position) {
    var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var type = registry.get(ResourceLocation.parse(id));
    require(type != null, "Endpoint identifies a registered structure: " + id);
    var tag =
        TagKey.create(
            Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "freight_stops"));
    require(
        registry.getTag(tag).orElseThrow().stream().anyMatch(holder -> holder.value() == type),
        "Endpoint is a selected freight stop: " + id);
    var chunk = level.getChunkAt(position);
    var structure = chunk.getStartForStructure(type);
    require(structure != null && structure.isValid(), "Endpoint reaches generated site " + id);
    require(
        IslandFreightRoutes.clearPad(level, chunk, position, 3, 3, 3),
        "Generated endpoint has a dry supported cargo pad and clearance");
    for (var column :
        BlockPos.betweenClosed(position.offset(-2, 0, -2), position.offset(2, 0, 2))) {
      require(
          chunk.getHeight(
                  net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                  column.getX(),
                  column.getZ())
              < column.getY(),
          "Generated freight has an open vertical approach");
    }
  }

  private void verifyVillageWalk() {
    var spawn = level.getSharedSpawnPos();
    var start = new BlockPos(spawn.getX(), level.getMaxBuildHeight() - 10, spawn.getZ());
    var end = start.east(7).above();
    var around =
        new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
    try {
      for (var point : BlockPos.betweenClosed(start.offset(-1, -2, -1), end.offset(1, 2, 1))) {
        var pos = point.immutable();
        around.put(pos, level.getBlockState(pos));
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
      }
      for (int x = 0; x <= 7; x++)
        level.setBlockAndUpdate(
            start.east(x).below(x < 4 ? 1 : 0), Blocks.STONE.defaultBlockState());
      require(
          FreightVillageAccess.hasWalk(level, start, end),
          "Continuous footpath accepts one step up");
      level.setBlockAndUpdate(start.east(2).below(), Blocks.AIR.defaultBlockState());
      require(
          !FreightVillageAccess.hasWalk(level, start, end),
          "Gap between islands rejects the association");
    } finally {
      around.forEach(level::setBlockAndUpdate);
    }
    var padId = ResourceLocation.parse("aeroscapes_reimagine:landing_deck");
    var publicPad = new IslandFreightRoutes.Stop(padId, start, "Мыс | Cove");
    var outbound = new IslandFreightRoutes.Stop(padId, end, null);
    var text = FreightText.route(new IslandFreightRoutes.Route(publicPad, outbound));
    require(
        FreightText.namedStop(text, true).getContents() instanceof TranslatableContents label
            && label.getKey().endsWith(".stop.serves_village")
            && label.getArgs()[1] instanceof Component name
            && name.getString().equals("Мыс | Cove"),
        "Contract shows the served village alongside the public pad label");
  }

  private void verifyAbandonment(QuestModel quest) {
    var player = pilot.player;
    var accepted = accept(quest);
    var journal = QuestJournal.snapshot(player, 1, Result.NONE);
    var freight =
        journal.active().stream()
            .filter(entry -> entry.key().source() == Source.FREIGHT)
            .findFirst()
            .orElseThrow();
    require(
        freight.location().isPresent()
            && freight.location().get().pos().equals(quest.getStartingPos()),
        "The journal follows the current native pickup stage");
    require(
        !QuestJournal.abandon(observer.player, freight.key()),
        "Another player's journal cannot cancel the freight");
    require(FreightQuests.active(observer.player).isEmpty(), "Observer sees no pilot contract");
    require(
        !FreightQuests.cancel(observer.player, quest.getQuestId(), accepted.acceptance()),
        "Observer cannot abandon the pilot's contract");
    ChunkPos pad = new ChunkPos(quest.getStartingPos());
    boolean added = level.setChunkForced(pad.x, pad.z, true);
    BlockPos guard = quest.getStartingPos().above();
    var prior = level.getBlockState(guard);
    try {
      level.setBlockAndUpdate(guard, Blocks.DIAMOND_BLOCK.defaultBlockState());
      var previous = payment(player);
      require(
          FreightQuests.cancel(player, quest.getQuestId(), accepted.acceptance()),
          "Current acceptance cancels before pickup");
      require(
          level.getBlockState(guard).is(Blocks.DIAMOND_BLOCK),
          "Cancel-before-pickup preserves a player block within the crate volume");
      require(level.getForcedChunks().contains(pad.toLong()), "Independent forced chunk remains");
      require(payment(player).equals(previous), "Cancellation has no payout");
      require(compass(player) == null, "Cancelled contract removed its compass from inventory");
      require(
          FreightQuests.history(player).getFirst().outcome() == FreightQuests.Outcome.ABANDONED,
          "Explicit abandoned history written");
      level.setBlockAndUpdate(guard, prior);
      var current = accept(quest);
      require(current.acceptance() != accepted.acceptance(), "Reacceptance uses a fresh token");
      require(
          !FreightQuests.cancel(player, quest.getQuestId(), accepted.acceptance()),
          "Stale confirmation cannot cancel a reaccepted contract");
      var cargo = pickup(quest);
      var cargoId = cargo.getUniqueId();
      var container = ServerSubLevelContainer.getContainer(level);
      var rig = attachmentRig(container, cargo);
      try {
        var winch =
            ((RopeStrandHolderBlockEntity) level.getBlockEntity(rig.getPlot().getCenterBlock()))
                .getBehavior();
        BlockPos connector = crateConnector(cargo);
        var holder = ((RopeStrandHolderBlockEntity) level.getBlockEntity(connector)).getBehavior();
        require(
            winch.createRope(holder, false), "Native rope joins ship winch and crate connector");
        var strand = winch.getOwnedStrand();
        require(
            strand != null && holder.getAttachedStrand() == strand,
            "Cargo has an actual native rope constraint");
        DeliveryTracker.tick(level);
        require(cargoTickets() > 0, "Native freight progress holds a scoped moving-cargo ticket");
        require(
            FreightQuests.cancel(player, quest.getQuestId(), current.acceptance()),
            "Current acceptance cancels with attached cargo");
        require(container.getSubLevel(cargoId) == null, "Cancellation removed physical cargo");
        require(container.getSubLevel(rig.getUniqueId()) == rig, "Independent ship remains");
        require(
            ServerLevelRopeManager.getOrCreate(level).getStrand(strand.getUUID()) == null,
            "Cancellation removed the native rope strand");
        require(
            !winch.isAttached() && winch.getOwnedStrand() == null,
            "Cancellation detached the surviving ship winch");
        verifyWinchReuse(winch, quest.getStartingPos().east(2));
        require(
            cargoTickets() == 0 && level.getForcedChunks().contains(pad.toLong()),
            "Cancellation releases only its own temporary ticket");
        require(
            compass(player) == null && payment(player).equals(previous),
            "Attached cancellation clears the marker without payout");
      } finally {
        container.removeSubLevel(rig, SubLevelRemovalReason.REMOVED);
      }
    } finally {
      level.setBlockAndUpdate(guard, prior);
      if (added) level.setChunkForced(pad.x, pad.z, false);
    }
  }

  private void verifyWinchReuse(RopeStrandHolderBehavior winch, BlockPos position) {
    var original = level.getBlockState(position);
    require(original.isAir(), "Reconnection fixture has a clear block beside the cargo pad");
    level.setBlockAndUpdate(position, SimBlocks.ROPE_CONNECTOR.getDefaultState());
    try {
      var connector = ((RopeStrandHolderBlockEntity) level.getBlockEntity(position)).getBehavior();
      require(
          winch.createRope(connector, false), "The released winch attaches another native rope");
      require(
          connector.getAttachedStrand() == winch.getOwnedStrand(),
          "The new rope is attached to both holders");
    } finally {
      winch.destroyRope(null, null, false);
      level.setBlockAndUpdate(position, original);
    }
  }

  private FreightQuests.Active accept(QuestModel quest) {
    QuestGenerator.setCooldown(PILOT, 0);
    QuestBoardMenuHandler.handleQuestAccept(pilot.player, quest.getQuestId());
    var entry = FreightQuests.active(pilot.player).orElseThrow();
    require(
        entry.questId().equals(quest.getQuestId()) && !entry.cargoPickedUp(),
        "Native board accepted pickup stage");
    require(
        compass(pilot.player).target().orElseThrow().pos().equals(quest.getStartingPos()),
        "Virtual delivery compass points to the pickup");
    return entry;
  }

  private ServerSubLevel pickup(QuestModel quest) {
    var player = pilot.player;
    place(player, Vec3.atBottomCenterOf(quest.getStartingPos()).add(2, 0, 0));
    DeliveryTracker.tick(level);
    require(
        quest.isCargoPickedUp() && quest.getCargoEntityId() != null,
        "Approaching the native pickup assembles real Sable cargo");
    require(
        compass(player).target().orElseThrow().pos().equals(quest.getEndingPos()),
        "Virtual compass updates to the delivery stop");
    var body = ServerSubLevelContainer.getContainer(level).getSubLevel(quest.getCargoEntityId());
    require(body instanceof ServerSubLevel, "Native cargo body is live");
    return (ServerSubLevel) body;
  }

  private QuestModel reoffer(QuestModel route) {
    // The pinned provider exposes its live board list. Reuse a naturally verified route so payout
    // comparisons run on the same cargo template, endpoints and rewards.
    var repeat =
        new QuestModel(
            UUID.randomUUID(),
            route.getName(),
            route.getDescription(),
            route.getStartingPos(),
            route.getEndingPos(),
            route.getWeightClass(),
            route.getActualWeight(),
            route.getRewards());
    repeat.setCreationTime(System.currentTimeMillis());
    repeat.setSchematicName(route.getSchematicName());
    QuestGenerator.getAvailableQuests().add(repeat);
    return repeat;
  }

  private Payment deliver(QuestModel quest, boolean damage) {
    var player = pilot.player;
    var previous = payment(player);
    accept(quest);
    var cargo = pickup(quest);
    if (damage) {
      var center = cargo.getPlot().getCenterBlock();
      for (var block : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1))) {
        if (!level.getBlockState(block).is(Blocks.OAK_PLANKS)) continue;
        int drops = drops(cargo, block);
        player.gameMode.destroyBlock(block.immutable());
        require(
            level.getBlockState(block).isAir() && drops(cargo, block) == drops,
            "Native cargo damage removes a crate block without a drop");
        break;
      }
    }
    var destination = Vec3.atBottomCenterOf(quest.getEndingPos());
    level.getChunkAt(quest.getEndingPos());
    place(player, destination.add(3, 0, 0));
    placeCargo(cargo, destination.add(0, 3, 0));
    DeliveryTracker.tick(level);
    require(!quest.isCompleted(), "An airborne crate above the pad does not pay");
    placeCargo(cargo, destination);
    DeliveryTracker.tick(level);
    require(
        quest.isCompleted() && FreightQuests.active(player).isEmpty(),
        "Native position check completes the physically placed crate");
    require(cargoTickets() == 0 && compass(player) == null, "Delivery clears ticket and marker");
    require(
        FreightQuests.history(player).getFirst().outcome() == FreightQuests.Outcome.DELIVERED,
        "Explicit completion recorded in freight history");
    var received = payment(player);
    DeliveryTracker.tick(level);
    require(payment(player).equals(received), "The provider cannot pay the same contract twice");
    return new Payment(
        received.emeralds() - previous.emeralds(), received.experience() - previous.experience());
  }

  private void placeCargo(ServerSubLevel cargo, Vec3 position) {
    var pose = cargo.logicalPose();
    var bounds = cargo.boundingBox();
    var translated =
        new Vector3d(pose.position())
            .add(
                position.x - (bounds.minX() + bounds.maxX()) * 0.5,
                position.y - bounds.minY(),
                position.z - (bounds.minZ() + bounds.maxZ()) * 0.5);
    ServerSubLevelContainer.getContainer(level)
        .physicsSystem()
        .getPipeline()
        .teleport(cargo, translated, pose.orientation());
    pose.position().set(translated);
    cargo.updateLastPose();
    cargo.updateBoundingBox();
    cargo.forceUpdateGlobalBounds();
    // The fixture bypasses the physics tick that normally refreshes this sample.
    cargo.latestLinearVelocity.zero();
  }

  private void startLoss(QuestModel quest, Payment intact, Payment damaged) {
    var previous = payment(pilot.player);
    accept(quest);
    var cargo = pickup(quest);
    var container = ServerSubLevelContainer.getContainer(level);
    var rig = attachmentRig(container, cargo);
    var winch =
        ((RopeStrandHolderBlockEntity) level.getBlockEntity(rig.getPlot().getCenterBlock()))
            .getBehavior();
    var holder =
        ((RopeStrandHolderBlockEntity) level.getBlockEntity(crateConnector(cargo))).getBehavior();
    require(winch.createRope(holder, false), "Loss fixture attaches its cargo to a native winch");
    var strand = winch.getOwnedStrand();
    require(strand != null, "Loss fixture owns a real native rope strand");
    DeliveryTracker.tick(level);
    require(cargoTickets() > 0, "Loss fixture starts with its own scoped ticket");
    container.removeSubLevel(cargo, SubLevelRemovalReason.REMOVED);
    pendingLoss = new Loss(rig, winch, strand.getUUID(), previous, intact, damaged);
  }

  private void verifyLossClosed() {
    var loss = pendingLoss;
    try {
      var player = pilot.player;
      require(
          FreightQuests.active(player).isEmpty() && compass(player) == null,
          "Confirmed lost cargo closes the contract and clears the compass");
      require(
          cargoTickets() == 0 && payment(player).equals(loss.previous()),
          "Confirmed loss releases its tickets without payment");
      require(
          !loss.winch().isAttached()
              && ServerLevelRopeManager.getOrCreate(level).getStrand(loss.strand()) == null,
          "Confirmed loss removes the strand and clears the surviving winch");
      require(
          FreightQuests.history(player).getFirst().outcome() == FreightQuests.Outcome.LOST,
          "History records loss as its own outcome");
      LogUtils.getLogger()
          .info(
              "Freight regression passed: seed={}, intact={}, damaged={}, loss closed",
              level.getSeed(),
              loss.intact(),
              loss.damaged());
    } finally {
      ServerSubLevelContainer.getContainer(level)
          .removeSubLevel(loss.rig(), SubLevelRemovalReason.REMOVED);
      close();
    }
  }

  private record Loss(
      ServerSubLevel rig,
      RopeStrandHolderBehavior winch,
      UUID strand,
      Payment previous,
      Payment intact,
      Payment damaged) {}

  private void verifyFreighter() throws CommandSyntaxException {
    var player = pilot.player;
    for (int x = -1; x <= 1; x++) for (int z = 0; z <= 3; z++) level.getChunk(x, z);
    var home = new BlockPos(8, 79, 8);
    level.setBlockAndUpdate(home, Blocks.STONE.defaultBlockState());
    place(player, Vec3.atBottomCenterOf(home.above()));
    var source = level.getServer().createCommandSourceStack().withEntity(player).withPermission(2);
    int result =
        level
            .getServer()
            .getCommands()
            .getDispatcher()
            .execute("aeroscapes_test_ship freight", source);
    require(result == 1, "The explicit freight fixture command succeeded");
    var ship = TestShips.ship(player);
    var winch =
        TestAirshipBlueprint.entity(ship, new BlockPos(0, 0, 7), RopeWinchBlockEntity.class);
    var tools = TestAirshipBlueprint.entity(ship, new BlockPos(1, 1, 6), BarrelBlockEntity.class);
    var coupler = BuiltInRegistries.ITEM.get(ResourceLocation.parse("simulated:rope_coupling"));
    require(
        winch.getBlockPos() != null && tools.getItem(0).is(coupler),
        "Command prepares native rope hardware and consumables");
    var burner =
        TestAirshipBlueprint.entity(
            ship, TestAirshipBlueprint.BURNER, HotAirBurnerBlockEntity.class);
    require(
        burner.getBalloon() instanceof ServerBalloon balloon && balloon.getCapacity() > 54,
        "Freighter resolves the enlarged native envelope and capacity check");
    TestShips.remove(player);
  }

  private ServerSubLevel attachmentRig(ServerSubLevelContainer container, ServerSubLevel cargo) {
    var pose = new Pose3d();
    pose.position().set(cargo.logicalPose().position()).add(0, 4, 0);
    var rig = (ServerSubLevel) container.allocateNewSubLevel(pose);
    var local = rig.getPlot().getCenterBlock();
    rig.getPlot().newEmptyChunk(new ChunkPos(local));
    level.setBlockAndUpdate(local, SimBlocks.ROPE_WINCH.getDefaultState());
    level.setBlockAndUpdate(local.above(), Blocks.OAK_PLANKS.defaultBlockState());
    rig.updateBoundingBox();
    rig.forceUpdateGlobalBounds();
    return rig;
  }

  private BlockPos crateConnector(ServerSubLevel cargo) {
    var center = cargo.getPlot().getCenterBlock();
    for (var block : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 2, 1)))
      if (level.getBlockState(block).is(SimBlocks.ROPE_CONNECTOR.get())) return block.immutable();
    throw new IllegalStateException("Native crate connector not found");
  }

  private int drops(ServerSubLevel cargo, BlockPos block) {
    var local = new AABB(block).inflate(2);
    var global = cargo.logicalPose().transformPosition(Vec3.atCenterOf(block));
    var projected = new AABB(global, global).inflate(2);
    return level.getEntitiesOfClass(ItemEntity.class, local).size()
        + level.getEntitiesOfClass(ItemEntity.class, projected).size();
  }

  private int cargoTickets() {
    try {
      var field = DistanceManager.class.getDeclaredField("tickets");
      field.setAccessible(true);
      var values =
          (Long2ObjectMap<?>) field.get(level.getChunkSource().chunkMap.getDistanceManager());
      int count = 0;
      for (Object set : values.values()) {
        if (!(set instanceof Iterable<?> tickets)) continue;
        for (Object value : tickets) {
          if (value instanceof Ticket<?> ticket
              && ticket.getType().toString().equals("aeroscapes_reimagine_freight_cargo")) count++;
        }
      }
      return count;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException(
          "Could not inspect the pinned freight region tickets", failure);
    }
  }

  private static void place(ServerPlayer player, Vec3 position) {
    player.moveTo(position.x, position.y, position.z, 0, 0);
  }

  private static net.minecraft.world.item.component.LodestoneTracker compass(ServerPlayer player) {
    var inventory = player.getInventory();
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      var stack = inventory.getItem(slot);
      if (FreightText.hasCompassMarker(stack)) return stack.get(DataComponents.LODESTONE_TRACKER);
    }
    return null;
  }

  private static Payment payment(ServerPlayer player) {
    return new Payment(player.getInventory().countItem(Items.EMERALD), player.totalExperience);
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == level.getServer()) close();
  }

  private void close() {
    if (finished) return;
    finished = true;
    ProgressionRegression.listPlayer(level, observer.player, false);
    ProgressionRegression.listPlayer(level, pilot.player, false);
    observer.close();
    pilot.close();
  }

  private record Payment(int emeralds, int experience) {}

  private static void require(boolean condition, String reason) {
    if (!condition) throw new IllegalStateException(reason);
  }
}
