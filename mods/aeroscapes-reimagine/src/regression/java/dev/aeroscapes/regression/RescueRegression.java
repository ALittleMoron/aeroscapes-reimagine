package dev.aeroscapes.regression;

import com.chaosthedude.explorerscompass.ExplorersCompass;
import com.chaosthedude.explorerscompass.util.CompassState;
import com.chaosthedude.explorerscompass.util.StructureUtils;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.qualityoflife.CompassSearch;
import dev.aeroscapes.qualityoflife.CompassSearchNetwork;
import dev.aeroscapes.quests.QuestJournal;
import dev.aeroscapes.quests.QuestJournalProtocol.Result;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.rescue.RescueCamps;
import dev.aeroscapes.quests.rescue.RescueNetwork;
import dev.aeroscapes.quests.rescue.RescueProgress;
import dev.aeroscapes.quests.rescue.RescueResident;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Use only on a dedicated disposable world. Prepare and reload use the same save. */
final class RescueRegression {
  private static final ResourceLocation CAMP =
      ResourceLocation.parse("aeroscapes_reimagine:rescue_camp");
  private static final ResourceLocation WATER =
      ResourceLocation.parse("legendarysurvivaloverhaul:purified_water_bottle");
  private static final UUID FIRST = UUID.fromString("5af990a7-c780-4927-8a91-c4fb0e23acc2");
  private static final UUID SECOND = UUID.fromString("d8b5c336-b5aa-4721-a706-1edc96b59d91");
  private static final Path WITNESS = Path.of("aeroscapes-rescue-witness.nbt");

  private RescueRegression() {}

  static void start(ServerLevel level, String phase) {
    require(phase.equals("prepare") || phase.equals("reload"), "Expected prepare or reload");
    require(
        phase.equals("reload") == Files.isRegularFile(WITNESS),
        "Wrong phase for this witness world");
    var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var structure = registry.getHolder(CAMP).orElseThrow();
    require(
        StructureUtils.getAllowedStructureKeys(level).contains(CAMP),
        "Explorer's Compass does not list the camp ID");
    var chunks = level.getChunkSource();
    var origin = level.getSharedSpawnPos();
    var result =
        chunks
            .getGenerator()
            .findNearestMapStructure(level, HolderSet.direct(structure), origin, 16, false);
    require(
        result != null && result.getSecond().equals(structure),
        "Native locate found no camp near " + origin);
    verifyLocateCommand(level, origin);
    var located = result.getFirst();
    var start = level.getChunk(located).getStartForStructure(structure.value());
    require(start != null && start.isValid(), "Missing natural camp start at " + located);
    var site = site(level, start);
    checkFootprint(level, site);
    var chunk = new ChunkPos(site.anchor());
    boolean forcedByProbe = level.setChunkForced(chunk.x, chunk.z, true);
    var wait = new WaitForResident(level, phase, site, located, chunk, forcedByProbe);
    NeoForge.EVENT_BUS.addListener(wait.tick);
  }

  private static Site site(ServerLevel level, StructureStart start) {
    var piece =
        start.getPieces().getFirst().createTag(StructurePieceSerializationContext.fromLevel(level));
    return new Site(
        BlockPos.of(piece.getLong("anchor")), Direction.from2DDataValue(piece.getInt("facing")));
  }

  private static void verifyLocateCommand(ServerLevel level, BlockPos origin) {
    var server = level.getServer();
    try {
      server
          .getCommands()
          .getDispatcher()
          .execute(
              "locate structure " + CAMP,
              server
                  .createCommandSourceStack()
                  .withLevel(level)
                  .withPosition(Vec3.atCenterOf(origin)));
    } catch (CommandSyntaxException failure) {
      throw new IllegalStateException("Native /locate structure failed for " + CAMP, failure);
    }
  }

  private record Site(BlockPos anchor, Direction forward) {
    BlockPos pos(int x, int y, int z) {
      return anchor.relative(forward, z).relative(forward.getCounterClockWise(), x).above(y);
    }
  }

  private static void checkFootprint(ServerLevel level, Site site) {
    for (int x = -1; x <= 1; x++) {
      for (int z = 2; z <= 4; z++) {
        var floor = site.pos(x, 0, z);
        require(
            level.getBlockState(floor).is(Blocks.COARSE_DIRT),
            "Missing approach floor at " + floor);
        checkAirAbove(level, floor);
      }
    }
    var outside = site.pos(0, 0, 5);
    var outsideFloor = ground(level, outside) ? outside : outside.below();
    require(ground(level, outsideFloor), "No walkable exit from camp at " + outside);
    checkAirAbove(level, outsideFloor);
    var banner = level.getBlockState(site.pos(-2, 7, -1));
    require(
        banner.is(Blocks.RED_WALL_BANNER)
            && banner.getValue(WallBannerBlock.FACING) == site.forward()
            && level.getBlockState(site.pos(-2, 7, -2)).is(Blocks.STRIPPED_SPRUCE_LOG),
        "Signal banner is missing or detached from its mast");
    var slope = level.getBlockState(site.pos(0, 3, -1));
    var lantern = level.getBlockState(site.pos(1, 3, 1));
    require(
        slope.is(Blocks.DEEPSLATE_TILE_STAIRS)
            && slope.getValue(StairBlock.FACING) == site.forward()
            && lantern.is(Blocks.LANTERN)
            && lantern.getValue(LanternBlock.HANGING)
            && lantern.canSurvive(level, site.pos(1, 3, 1)),
        "The roof slope or its entrance lantern is wrong");
    checkAirAbove(level, site.pos(0, 0, 1));
  }

  private static void checkAirAbove(ServerLevel level, BlockPos floor) {
    var space = new AABB(floor).move(0, 1, 0).expandTowards(0, 0.9, 0).deflate(0.05);
    require(
        level.noBlockCollision(null, space) && !level.containsAnyLiquid(space),
        "Blocked approach at " + floor);
  }

  private static boolean ground(ServerLevel level, BlockPos floor) {
    var state = level.getBlockState(floor);
    return state.isFaceSturdy(level, floor, Direction.UP) && state.getFluidState().isEmpty();
  }

  private static final class WaitForResident {
    private final ServerLevel level;
    private final String phase;
    private final Site site;
    private final BlockPos located;
    private final ChunkPos chunk;
    private final boolean forcedByProbe;
    private final Consumer<ServerTickEvent.Post> tick = this::tick;
    private int remainingTicks = 100;

    private WaitForResident(
        ServerLevel level,
        String phase,
        Site site,
        BlockPos located,
        ChunkPos chunk,
        boolean forcedByProbe) {
      this.level = level;
      this.phase = phase;
      this.site = site;
      this.located = located;
      this.chunk = chunk;
      this.forcedByProbe = forcedByProbe;
    }

    private void tick(ServerTickEvent.Post event) {
      if (event.getServer() != level.getServer()) return;
      var residents =
          level.getEntitiesOfClass(RescueResident.class, new AABB(site.anchor()).inflate(8));
      if (residents.isEmpty() && --remainingTicks > 0) return;
      NeoForge.EVENT_BUS.unregister(tick);
      try {
        require(
            residents.size() == 1, "Expected one naturally placed resident near " + site.anchor());
        var resident = residents.getFirst();
        var savedResident = resident.saveWithoutId(new CompoundTag());
        require(
            BlockPos.of(savedResident.getLong("Camp")).equals(site.anchor()),
            "Resident has a different camp identity");
        require(
            BlockPos.of(savedResident.getLong("Signal")).equals(site.pos(-2, 7, -1)),
            "Resident signal does not address the pennant");
        UUID residentId = resident.getUUID();
        if (phase.equals("prepare")) prepare(level, site, resident);
        else reload(level, site, resident);
        new CompassCheck(level, () -> report(residentId)).start();
      } finally {
        if (forcedByProbe) level.setChunkForced(chunk.x, chunk.z, false);
      }
    }

    private void report(UUID resident) {
      LogUtils.getLogger()
          .info(
              "Rescue regression passed: phase={} seed={} locate={} anchor={} facing={} resident={}",
              phase,
              level.getSeed(),
              located,
              site.anchor(),
              site.forward(),
              resident);
    }
  }

  private static final class CompassCheck {
    private final ServerLevel level;
    private final Runnable complete;
    private final Map<UUID, ServerPlayer> playerIndex;
    private final TestShipPlayerSession session;
    private final ItemStack stack = new ItemStack(ExplorersCompass.explorersCompass);
    private final Consumer<ServerTickEvent.Post> tick = this::tick;
    private int remainingTicks = 600;

    private CompassCheck(ServerLevel level, Runnable complete) {
      this.level = level;
      this.complete = complete;
      playerIndex = playerIndex(level.getServer().getPlayerList());
      session =
          TestShipPlayerSession.create(
              level,
              UUID.randomUUID(),
              "RescueCompass",
              Vec3.atBottomCenterOf(level.getSharedSpawnPos()),
              null);
    }

    private void start() {
      var player = session.player;
      // The player is in the level. The search also checks its server-wide UUID index.
      playerIndex.put(player.getUUID(), player);
      try {
        player.getInventory().setItem(0, stack);
        CompassSearch.request(
            player, new CompassSearchNetwork.Request(false, CAMP, false, false, false));
        NeoForge.EVENT_BUS.addListener(tick);
      } catch (RuntimeException | Error failure) {
        cleanup();
        throw failure;
      }
    }

    private void tick(ServerTickEvent.Post event) {
      if (event.getServer() != level.getServer()) return;
      var item = ExplorersCompass.explorersCompass;
      var state = item.getState(stack);
      if (state == CompassState.SEARCHING && --remainingTicks > 0) return;
      NeoForge.EVENT_BUS.unregister(tick);
      try {
        require(
            state == CompassState.FOUND && item.getStructureKey(stack).equals(CAMP),
            "Explorer's Compass found no rescue camp: " + state);
        var point = new BlockPos(item.getFoundStructureX(stack), 0, item.getFoundStructureZ(stack));
        var structure =
            level
                .registryAccess()
                .registryOrThrow(Registries.STRUCTURE)
                .getHolder(CAMP)
                .orElseThrow();
        var start = level.getChunk(point).getStartForStructure(structure.value());
        require(
            start != null && start.isValid(),
            "Explorer's Compass returned no natural rescue start at " + point);
        checkFootprint(level, site(level, start));
        LogUtils.getLogger()
            .info(
                "Explorer's Compass found a usable natural rescue camp: seed={} locate={}",
                level.getSeed(),
                point);
      } finally {
        cleanup();
      }
      complete.run();
    }

    private void cleanup() {
      CompassSearch.cancel(session.player);
      playerIndex.remove(session.player.getUUID(), session.player);
      session.close();
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, ServerPlayer> playerIndex(PlayerList list) {
      try {
        var field = PlayerList.class.getDeclaredField("playersByUUID");
        field.setAccessible(true);
        return (Map<UUID, ServerPlayer>) field.get(list);
      } catch (ReflectiveOperationException failure) {
        throw new IllegalStateException(
            "Cannot start the compass fixture in this player list", failure);
      }
    }
  }

  private static void prepare(ServerLevel level, Site site, RescueResident resident) {
    var position = Vec3.atBottomCenterOf(site.pos(0, 1, 1));
    try (var first = TestShipPlayerSession.create(level, FIRST, "RescueFirst", position, null);
        var second = TestShipPlayerSession.create(level, SECOND, "RescueSecond", position, null)) {
      first.player.getInventory().clearContent();
      second.player.getInventory().clearContent();
      for (int index = 0; index < 24; index++) resident.tick();
      var flare = first.takeRescueFlare();
      require(
          flare != null
              && flare.getParticle() instanceof DustParticleOptions dust
              && dust.getColor().x() > dust.getColor().y() * 2
              && flare.getY() > site.pos(-2, 7, -1).getY(),
          "No distinct red dust pulse from the mast");

      var offer = talk(first, resident, RescueCamps.Phase.OFFER);
      var secondOffer = talk(second, resident, RescueCamps.Phase.OFFER);
      require(
          RescueProgress.snapshot(first.player).active().isEmpty(),
          "Speaking adds a rescue before agreeing");
      second.receivePlayPayload(new RescueNetwork.Choose(offer.request()), "1");
      require(
          RescueProgress.snapshot(second.player).active().isEmpty(),
          "Other player's offer token was accepted");
      var firstDialogue = choose(first, offer, RescueCamps.Phase.ACTIVE);
      var firstAttempt = active(first);
      var journal = QuestJournal.snapshot(first.player, 1, Result.NONE);
      var accepted =
          journal.active().stream()
              .filter(row -> row.key().source() == Source.RESCUES)
              .findFirst()
              .orElseThrow();
      require(
          accepted.key().acceptance().equals(firstAttempt.acceptance().toString()),
          "The journal shows the confirmed rescue acceptance");
      require(
          !QuestJournal.abandon(second.player, accepted.key()),
          "Another player cannot abandon a rescue through the journal");
      choose(first, firstDialogue, RescueCamps.Phase.ACTIVE);
      require(
          first.player.getInventory().countItem(Items.EMERALD) == 0,
          "Insufficient supplies caused a payout");
      supply(first);
      require(
          QuestJournal.abandon(first.player, accepted.key()), "Canceling the active rescue failed");
      require(
          RescueProgress.snapshot(first.player).active().isEmpty()
              && first.player.getInventory().countItem(Items.BREAD) == RescueCamps.FOOD_COUNT
              && first.player.getInventory().countItem(water()) == RescueCamps.WATER_COUNT,
          "Abandonment consumed supplies or left an active entry");

      var retry =
          choose(first, talk(first, resident, RescueCamps.Phase.OFFER), RescueCamps.Phase.ACTIVE);
      var current = active(first);
      require(
          !current.acceptance().equals(firstAttempt.acceptance()), "Reacceptance reused the token");
      require(
          !RescueProgress.cancel(first.player, site.anchor(), firstAttempt.acceptance()),
          "Stale cancellation canceled a new rescue");
      require(
          current.waterHeld() == RescueCamps.WATER_COUNT
              && current.foodHeld() == RescueCamps.FOOD_COUNT,
          "Progress does not reflect carried supplies");
      choose(first, retry, RescueCamps.Phase.RESOLVED);
      first.receivePlayPayload(new RescueNetwork.Choose(retry.request()), "1");
      verifyCompleted(first);
      talk(first, resident, RescueCamps.Phase.RESOLVED);
      choose(second, secondOffer, RescueCamps.Phase.ACTIVE);
      require(
          active(second).site().equals(site.anchor()),
          "Second player's independent acceptance failed");
      supply(second);
      require(
          second.player.getInventory().countItem(Items.EMERALD) == 0,
          "First player's payout affected the second player");
      var tag = new CompoundTag();
      tag.putUUID("resident", resident.getUUID());
      tag.putUUID("pending", active(second).acceptance());
      tag.put("first", first.player.saveWithoutId(new CompoundTag()));
      tag.put("second", second.player.saveWithoutId(new CompoundTag()));
      try {
        NbtIo.writeCompressed(tag, WITNESS);
      } catch (IOException failure) {
        throw new UncheckedIOException(failure);
      }
    }
  }

  private static void reload(ServerLevel level, Site site, RescueResident resident) {
    CompoundTag saved;
    try {
      saved = NbtIo.readCompressed(WITNESS, NbtAccounter.unlimitedHeap());
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    require(
        saved.getUUID("resident").equals(resident.getUUID()),
        "Natural resident identity changed after restart");
    var position = Vec3.atBottomCenterOf(site.pos(0, 1, 1));
    try (var first =
            TestShipPlayerSession.create(
                level, FIRST, "RescueFirst", position, saved.getCompound("first"));
        var second =
            TestShipPlayerSession.create(
                level, SECOND, "RescueSecond", position, saved.getCompound("second"))) {
      verifyCompleted(first);
      var recent = RescueProgress.snapshot(first.player).recent();
      require(
          recent.size() == 2 && recent.get(1).outcome() == RescueProgress.Outcome.ABANDONED,
          "Expected recent completion and abandonment after restart");
      talk(first, resident, RescueCamps.Phase.RESOLVED);
      require(
          active(second).acceptance().equals(saved.getUUID("pending")),
          "Active token did not survive restart");
      require(
          active(second).foodHeld() == RescueCamps.FOOD_COUNT,
          "Saved food did not appear in progress");
      choose(second, talk(second, resident, RescueCamps.Phase.ACTIVE), RescueCamps.Phase.RESOLVED);
      verifyCompleted(second);
    }
  }

  private static RescueNetwork.Dialogue talk(
      TestShipPlayerSession session, RescueResident resident, RescueCamps.Phase expected) {
    session.player.interactOn(resident, InteractionHand.MAIN_HAND);
    var dialogue = session.takePayload(RescueNetwork.Dialogue.class);
    require(
        dialogue.phase() == expected && dialogue.replyTo() == null,
        "Unexpected dialogue after speaking: " + dialogue);
    return dialogue;
  }

  private static RescueNetwork.Dialogue choose(
      TestShipPlayerSession session, RescueNetwork.Dialogue before, RescueCamps.Phase expected) {
    session.receivePlayPayload(new RescueNetwork.Choose(before.request()), "1");
    var dialogue = session.takePayload(RescueNetwork.Dialogue.class);
    require(
        dialogue.phase() == expected && Objects.equals(dialogue.replyTo(), before.request()),
        "Unexpected dialogue after choice: " + dialogue);
    return dialogue;
  }

  private static RescueProgress.Active active(TestShipPlayerSession session) {
    var active = RescueProgress.snapshot(session.player).active();
    require(active.size() == 1, "Expected one active private rescue");
    return active.getFirst();
  }

  private static void verifyCompleted(TestShipPlayerSession session) {
    var snapshot = RescueProgress.snapshot(session.player);
    require(
        snapshot.active().isEmpty()
            && snapshot.recent().getFirst().outcome() == RescueProgress.Outcome.COMPLETED,
        "Expected a confirmed completion and no active rescue");
    var inventory = session.player.getInventory();
    require(
        inventory.countItem(water()) == 0
            && inventory.countItem(Items.BREAD) == 0
            && inventory.countItem(Items.EMERALD) == RescueCamps.REWARD_COUNT,
        "Supplies or payout were incorrect");
  }

  private static void supply(TestShipPlayerSession session) {
    var inventory = session.player.getInventory();
    inventory.setItem(0, new ItemStack(Items.BREAD, 1));
    inventory.setItem(7, new ItemStack(Items.BREAD, RescueCamps.FOOD_COUNT - 1));
    inventory.setItem(
        inventory.getContainerSize() - 1, new ItemStack(water(), RescueCamps.WATER_COUNT));
  }

  private static net.minecraft.world.item.Item water() {
    return BuiltInRegistries.ITEM.getOptional(WATER).orElseThrow();
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
