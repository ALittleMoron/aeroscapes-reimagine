package dev.aeroscapes.quests.freight;

import com.ladderstar.adq.ADQConfig;
import com.ladderstar.adq.QuestGenerator;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.worldgen.IslandStopStructure;
import dev.aeroscapes.worldgen.StructureLocateCursor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Bounded, server-thread route selection over named, generated island stops. */
public final class IslandFreightRoutes {
  private static final TagKey<Structure> STOPS =
      TagKey.create(
          Registries.STRUCTURE,
          ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "freight_stops"));
  private static final TicketType<UUID> ENDPOINT_TICKET =
      TicketType.create("aeroscapes_reimagine_freight_endpoint", UUID::compareTo);
  private static final int FULL_TICKET_LEVEL = ChunkLevel.byStatus(ChunkStatus.FULL);
  private static final int SEARCH_ATTEMPTS = 14;
  private static final int LANDING_FALLBACK_ATTEMPTS = 4;
  private static final int SEARCH_RADIUS = 4;
  private static final int SEARCH_TICKS = 1800;
  private static @Nullable Search current;

  private IslandFreightRoutes() {}

  public record Stop(ResourceLocation structure, BlockPos position, @Nullable String villageName) {}

  public record Route(Stop pickup, Stop destination) {}

  public static void find(
      ServerLevel level, @Nullable UUID requester, Consumer<Route> result, Runnable unavailable) {
    var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(STOPS);
    if (structures.isEmpty() || structures.get().size() == 0 || current != null) {
      unavailable.run();
      return;
    }
    var player = requester == null ? null : level.getServer().getPlayerList().getPlayer(requester);
    var players = level.players();
    BlockPos center =
        player != null && player.serverLevel() == level
            ? player.blockPosition()
            : players.isEmpty()
                ? level.getSharedSpawnPos()
                : players.get(level.getRandom().nextInt(players.size())).blockPosition();
    var surfaceStops =
        structures.get().stream()
            .filter(
                holder ->
                    !holder.unwrapKey().orElseThrow().location().getPath().endsWith("_underground"))
            .toList();
    if (surfaceStops.isEmpty()) {
      unavailable.run();
      return;
    }
    var landings =
        surfaceStops.stream()
            .filter(holder -> holder.value() instanceof IslandStopStructure)
            .toList();
    current =
        new Search(
            level,
            HolderSet.direct(surfaceStops),
            HolderSet.direct(landings),
            center,
            result,
            unavailable);
  }

  static void register() {
    NeoForge.EVENT_BUS.addListener(IslandFreightRoutes::tick);
    NeoForge.EVENT_BUS.addListener(IslandFreightRoutes::stop);
  }

  private static void tick(ServerTickEvent.Post event) {
    Search search = current;
    if (search == null || search.level.getServer() != event.getServer()) return;
    try {
      search.tick();
    } catch (RuntimeException failure) {
      LogUtils.getLogger().error("Cannot select a freight route", failure);
      search.finish(null);
    }
  }

  private static void stop(ServerStoppingEvent event) {
    Search search = current;
    if (search != null && search.level.getServer() == event.getServer()) search.finish(null);
  }

  private static final class Search {
    private final ServerLevel level;
    private final HolderSet<Structure> structures;
    private final HolderSet<Structure> landings;
    private final BlockPos center;
    private final Consumer<Route> result;
    private final Runnable unavailable;
    private final RandomSource random = RandomSource.create();
    private final UUID ticketKey = UUID.randomUUID();
    private final Set<ChunkPos> reviewed = new HashSet<>();
    private final Set<ChunkPos> failedPickups = new HashSet<>();
    private final int nearest = ADQConfig.MIN_DISTANCE.get();
    private final int farthest = ADQConfig.MAX_DISTANCE.get();
    private @Nullable Stop pickup;
    private @Nullable ChunkPos pickupChunk;
    private @Nullable StructureLocateCursor cursor;
    private @Nullable Pair<BlockPos, Holder<Structure>> located;
    private @Nullable ChunkPos endpoint;
    private @Nullable CompletableFuture<ChunkResult<ChunkAccess>> future;
    private int attempts;
    private int ticks;

    private Search(
        ServerLevel level,
        HolderSet<Structure> structures,
        HolderSet<Structure> landings,
        BlockPos center,
        Consumer<Route> result,
        Runnable unavailable) {
      this.level = level;
      this.structures = structures;
      this.landings = landings;
      this.center = center;
      this.result = result;
      this.unavailable = unavailable;
    }

    private void tick() {
      if (++ticks > SEARCH_TICKS || farthest < nearest) {
        finish(null);
        return;
      }
      if (endpoint != null) {
        resolveEndpoint();
        return;
      }
      if (cursor == null) {
        int limit = SEARCH_ATTEMPTS + (landings.size() == 0 ? 0 : LANDING_FALLBACK_ATTEMPTS);
        if (attempts >= limit) {
          if (pickup == null) {
            finish(null);
            return;
          }
          failedPickups.add(new ChunkPos(pickup.position()));
          pickup = null;
          pickupChunk = null;
          attempts = 0;
          reviewed.clear();
          reviewed.addAll(failedPickups);
        }
        // Search around the requester for a public pad while nearby residents can be reached.
        // A separate landing-only fallback avoids a distant village ending a mixed ring early.
        boolean preferLanding = pickup == null && attempts == 0 && landings.size() != 0;
        var stops = !preferLanding && attempts < SEARCH_ATTEMPTS ? structures : landings;
        cursor = new StructureLocateCursor(level, stops, nextProbe(), SEARCH_RADIUS);
        attempts++;
      }
      long deadline = System.nanoTime() + 2_000_000L;
      while (!cursor.isComplete() && System.nanoTime() < deadline && cursor.advance()) {
        // Each advance checks one placement and yields for a pending chunk.
      }
      if (!cursor.isComplete()) return;
      located = cursor.result();
      cursor.close();
      cursor = null;
      if (located == null) return;
      ChunkPos chunk = new ChunkPos(located.getFirst());
      if (chunk.equals(pickupChunk)
          || !reviewed.add(chunk)
          || !QuestGenerator.isWellWithinBorder(level, located.getFirst())) return;
      endpoint = chunk;
      level
          .getChunkSource()
          .chunkMap
          .getDistanceManager()
          .addTicket(ENDPOINT_TICKET, chunk, FULL_TICKET_LEVEL, ticketKey);
    }

    private BlockPos nextProbe() {
      var origin = pickup == null ? center : pickup.position();
      if (pickup == null && (attempts == 0 || attempts == SEARCH_ATTEMPTS)) return origin;
      double angle = random.nextDouble() * Math.PI * 2;
      double distance =
          pickup == null
              ? (0.35 + random.nextDouble() * 0.65) * ADQConfig.MIN_PLAYER_RADIUS.get()
              : nearest + (farthest - nearest) * (0.2 + random.nextDouble() * 0.65);
      return origin.offset(
          (int) Math.round(distance * Math.cos(angle)),
          0,
          (int) Math.round(distance * Math.sin(angle)));
    }

    private void resolveEndpoint() {
      var map = level.getChunkSource().chunkMap;
      if (future == null) {
        var holder = map.getVisibleChunkIfPresent(endpoint.toLong());
        if (holder != null && holder.getTicketLevel() <= FULL_TICKET_LEVEL)
          future = holder.scheduleChunkGenerationTask(ChunkStatus.FULL, map);
        return;
      }
      if (!future.isDone()) return;
      Stop stop;
      try {
        var loaded = future.join();
        stop = loaded.isSuccess() ? findPad(loaded.orElse(null), located.getSecond()) : null;
      } finally {
        releaseEndpoint();
      }
      if (stop == null) return;
      if (pickup == null) {
        int minimum = ADQConfig.MIN_START_DISTANCE.get();
        if (horizontalDistance(stop.position(), center) < minimum) return;
        pickup = stop;
        pickupChunk = new ChunkPos(stop.position());
        attempts = 0;
        reviewed.clear();
        return;
      }
      double distance = horizontalDistance(pickup.position(), stop.position());
      if (distance < nearest || distance > farthest) return;
      // A proven village near the requester can receive a return trip from the remote pad.
      if (pickup.villageName() != null
          && stop.villageName() == null
          && horizontalDistance(stop.position(), center) >= ADQConfig.MIN_START_DISTANCE.get()) {
        finish(new Route(stop, pickup));
      } else {
        finish(new Route(pickup, stop));
      }
    }

    private @Nullable Stop findPad(ChunkAccess chunk, Holder<Structure> type) {
      var id = type.unwrapKey().orElseThrow().location();
      var start = chunk.getStartForStructure(type.value());
      if (start == null || !start.isValid()) return null;
      var box = start.getBoundingBox();
      boolean publicPad = type.value() instanceof IslandStopStructure;
      var candidates = new ArrayList<BlockPos>();
      for (int x = 2; x <= 13; x++) {
        for (int z = 2; z <= 13; z++) {
          int worldX = chunk.getPos().getBlockX(x), worldZ = chunk.getPos().getBlockZ(z);
          int floor = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
          if (!box.isInside(worldX, floor, worldZ)) continue;
          var landing = new BlockPos(worldX, floor + 1, worldZ);
          if ((!publicPad || markedDeck(chunk, landing.below()))
              && padAvailable(landing)
              && clearPad(level, chunk, landing, 3, 3, 3)
              && hasOpenApproach(chunk, landing)) candidates.add(landing);
        }
      }
      candidates.sort(Comparator.comparingDouble(pos -> horizontalDistance(pos, box.getCenter())));
      for (var landing : candidates.stream().limit(4).toList()) {
        var village = FreightVillageAccess.namedVillage(level, landing, publicPad ? null : box);
        if (publicPad || village != null) return new Stop(id, landing, village);
      }
      return null;
    }

    private void releaseEndpoint() {
      if (endpoint == null) return;
      level
          .getChunkSource()
          .chunkMap
          .getDistanceManager()
          .removeTicket(ENDPOINT_TICKET, endpoint, FULL_TICKET_LEVEL, ticketKey);
      endpoint = null;
      future = null;
    }

    private void finish(@Nullable Route route) {
      if (current != this) return;
      current = null;
      if (cursor != null) cursor.close();
      releaseEndpoint();
      if (route == null) unavailable.run();
      else result.accept(route);
    }
  }

  private static boolean padAvailable(BlockPos pad) {
    for (var quest : QuestGenerator.getAvailableQuests()) {
      if (!quest.isCompleted()
          && (samePad(pad, quest.getStartingPos()) || samePad(pad, quest.getEndingPos())))
        return false;
    }
    return true;
  }

  private static boolean samePad(BlockPos a, BlockPos b) {
    return Math.abs(a.getX() - b.getX()) < 5
        && Math.abs(a.getY() - b.getY()) < 13
        && Math.abs(a.getZ() - b.getZ()) < 5;
  }

  private static boolean markedDeck(ChunkAccess chunk, BlockPos floor) {
    if (!chunk.getBlockState(floor).is(Blocks.YELLOW_TERRACOTTA)) return false;
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      if (!chunk.getBlockState(floor.relative(direction)).is(Blocks.YELLOW_TERRACOTTA))
        return false;
    }
    return true;
  }

  private static boolean hasOpenApproach(ChunkAccess chunk, BlockPos pad) {
    // A freighter can lower the crate from above an unobstructed vertical column.
    for (int x = pad.getX() - 2; x <= pad.getX() + 2; x++) {
      for (int z = pad.getZ() - 2; z <= pad.getZ() + 2; z++) {
        if (chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) >= pad.getY()) return false;
      }
    }
    return true;
  }

  private static double horizontalDistance(BlockPos a, BlockPos b) {
    return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
  }

  public static boolean clearPad(
      ServerLevel level, ChunkAccess chunk, BlockPos landing, int width, int height, int depth) {
    if (landing.getY() <= level.getMinBuildHeight()
        || landing.getY() + height + 10 >= level.getMaxBuildHeight()) return false;
    var origin = landing.offset(-width / 2, 0, -depth / 2);
    int radius = Math.max(width, depth) / 2 + 1;
    for (var position :
        BlockPos.betweenClosed(origin.below(), origin.offset(width - 1, -1, depth - 1))) {
      if (!chunk.getPos().equals(new ChunkPos(position))) return false;
      var floor = chunk.getBlockState(position);
      if (floor.isAir()
          || floor.is(BlockTags.LEAVES)
          || !floor.getFluidState().isEmpty()
          || !floor.isCollisionShapeFullBlock(level, position)) return false;
    }
    for (var position :
        BlockPos.betweenClosed(
            landing.offset(-radius, 0, -radius), landing.offset(radius, height + 9, radius))) {
      if (!chunk.getPos().equals(new ChunkPos(position)) || !chunk.getBlockState(position).isAir())
        return false;
    }
    return true;
  }
}
