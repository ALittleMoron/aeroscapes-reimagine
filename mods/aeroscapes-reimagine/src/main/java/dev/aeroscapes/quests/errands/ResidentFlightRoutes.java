package dev.aeroscapes.quests.errands;

import dev.aeroscapes.preflight.PreflightSurvey;
import dev.otectus.mcaquests.compat.McaCompat;
import dev.otectus.mcaquests.quest.condition.QuestContext;
import dev.otectus.mcaquests.state.DeadGiversData;
import dev.ryanhcode.sable.Sable;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class ResidentFlightRoutes {
  private static final int MAX_ROUTES = 24;
  private static final int MAX_WALK_FROM_LANDING = 96;
  private static final long MAX_TRIP_TICKS = 24000;
  private static final String ROUTES = "aeroscapes_resident_routes";
  private static final WeakHashMap<ServerPlayer, Journey> JOURNEYS = new WeakHashMap<>();

  private ResidentFlightRoutes() {}

  static void talked(ServerPlayer player, Entity resident) {
    if (player.getAbilities().instabuild
        || player.isSpectator()
        || resident.getPersistentData().contains("aeroscapes_keeper_scene")) return;
    var level = player.serverLevel();
    var origin = JOURNEYS.get(player);
    var next = Endpoint.of(resident, level);
    if (next.isEmpty()) return;
    if (origin != null && origin.arrived(level, player.position(), next.orElseThrow())) {
      remember(player, origin.origin, next.orElseThrow());
    }
    if (origin == null || !origin.origin.sameVillage(next.orElseThrow()) || !origin.inFlight()) {
      JOURNEYS.put(player, new Journey(next.orElseThrow(), player.position(), level.getGameTime()));
    }
  }

  static void tick(PlayerTickEvent.Post event) {
    if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
    var journey = JOURNEYS.get(player);
    if (journey == null) return;
    var level = player.serverLevel();
    if (!journey.origin.dimension.equals(level.dimension().location())
        || player.getAbilities().instabuild
        || player.isSpectator()
        || level.getGameTime() - journey.departure > MAX_TRIP_TICKS) {
      JOURNEYS.remove(player);
      return;
    }
    if (ModList.get().isLoaded("sable") && ModList.get().isLoaded("aeronautics")) {
      if (!Travel.sample(player, journey)) JOURNEYS.remove(player);
    }
  }

  static Optional<ResidentErrandConditions.Recipient> recipient(QuestContext context) {
    var level = context.level();
    var village = McaCompat.getHomeVillageId(context.villager());
    if (village.isEmpty()) return Optional.empty();
    var dead = DeadGiversData.get(level.getServer());
    for (Tag element : persisted(context.player()).getList(ROUTES, Tag.TAG_COMPOUND)) {
      var route = (CompoundTag) element;
      var left = Endpoint.load(route.getCompound("Origin"));
      var right = Endpoint.load(route.getCompound("Destination"));
      if (left.isEmpty() || right.isEmpty()) continue;
      var from = left.orElseThrow();
      var to = right.orElseThrow();
      if (!from.dimension.equals(level.dimension().location())) continue;
      Endpoint destination;
      if (from.village == village.getAsInt()) destination = to;
      else if (to.village == village.getAsInt()) destination = from;
      else continue;
      if (dead.isDead(destination.person)
          || !McaCompat.villageContains(level, destination.village, destination.person)) continue;
      var name = McaCompat.villageName(level, destination.village);
      if (name.isPresent()) {
        return Optional.of(
            new ResidentErrandConditions.Recipient(
                destination.person,
                Component.literal(destination.name),
                name.orElseThrow(),
                destination.position));
      }
    }
    return Optional.empty();
  }

  private static void remember(ServerPlayer player, Endpoint from, Endpoint to) {
    var persisted = persisted(player);
    var routes = persisted.getList(ROUTES, Tag.TAG_COMPOUND);
    for (int i = routes.size() - 1; i >= 0; i--) {
      var known = routes.getCompound(i);
      Endpoint.load(known.getCompound("Origin"))
          .ifPresent(
              a ->
                  Endpoint.load(known.getCompound("Destination"))
                      .ifPresent(
                          b -> {
                            if ((from.sameVillage(a) && to.sameVillage(b))
                                || (from.sameVillage(b) && to.sameVillage(a))) routes.remove(known);
                          }));
    }
    var route = new CompoundTag();
    route.put("Origin", from.save());
    route.put("Destination", to.save());
    routes.addFirst(route);
    if (routes.size() > MAX_ROUTES) routes.removeLast();
    persisted.put(ROUTES, routes);
    player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
  }

  private static CompoundTag persisted(ServerPlayer player) {
    return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
  }

  private record Endpoint(
      ResourceLocation dimension, int village, UUID person, String name, BlockPos position) {
    static Optional<Endpoint> of(Entity entity, ServerLevel level) {
      var village = McaCompat.getHomeVillageId(entity);
      if (village.isEmpty()
          || !McaCompat.isWithinVillage(level, village.getAsInt(), entity.blockPosition(), 4)) {
        return Optional.empty();
      }
      return Optional.of(
          new Endpoint(
              level.dimension().location(),
              village.getAsInt(),
              entity.getUUID(),
              McaCompat.getVillagerDisplayName(entity).getString(),
              entity.blockPosition()));
    }

    boolean sameVillage(Endpoint other) {
      return dimension.equals(other.dimension) && village == other.village;
    }

    CompoundTag save() {
      var tag = new CompoundTag();
      tag.putString("Dimension", dimension.toString());
      tag.putInt("Village", village);
      tag.putUUID("Person", person);
      tag.putString("Name", name);
      tag.putLong("Position", position.asLong());
      return tag;
    }

    static Optional<Endpoint> load(CompoundTag tag) {
      var dimension = ResourceLocation.tryParse(tag.getString("Dimension"));
      if (dimension == null || !tag.hasUUID("Person")) return Optional.empty();
      return Optional.of(
          new Endpoint(
              dimension,
              tag.getInt("Village"),
              tag.getUUID("Person"),
              tag.getString("Name"),
              BlockPos.of(tag.getLong("Position"))));
    }
  }

  private static final class Travel {
    static boolean sample(ServerPlayer player, Journey journey) {
      var level = player.serverLevel();
      var body = PreflightSurvey.aboardBody(player);
      Vec3 position =
          body == null
              ? player.position()
              : Sable.HELPER.projectOutOfSubLevel(level, player.position());
      if (position.distanceToSqr(journey.last) > 48 * 48) return false;
      journey.last = position;
      if (body != null) {
        if (journey.lastFlight == null
            && position.distanceToSqr(Vec3.atBottomCenterOf(journey.origin.position))
                > MAX_WALK_FROM_LANDING * MAX_WALK_FROM_LANDING) return false;
        journey.lastFlight = position;
        BlockPos point = BlockPos.containing(position);
        if (ResidentErrandConditions.loaded(level, point)) {
          int ground =
              level.getHeight(
                  Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, point.getX(), point.getZ());
          if (ground < journey.origin.position.getY() - 24 && point.getY() - ground > 24) {
            journey.crossedGap = true;
          }
        }
      }
      return true;
    }
  }

  private static final class Journey {
    private final Endpoint origin;
    private final long departure;
    private Vec3 last;
    private Vec3 lastFlight;
    private boolean crossedGap;

    private Journey(Endpoint origin, Vec3 position, long departure) {
      this.origin = origin;
      this.last = position;
      this.departure = departure;
    }

    boolean inFlight() {
      return lastFlight != null;
    }

    boolean arrived(ServerLevel level, Vec3 player, Endpoint destination) {
      return crossedGap
          && lastFlight != null
          && !origin.sameVillage(destination)
          && origin.dimension.equals(destination.dimension)
          && level.getGameTime() - departure <= MAX_TRIP_TICKS
          && player.distanceToSqr(last) <= 48 * 48
          && player.distanceToSqr(lastFlight) <= MAX_WALK_FROM_LANDING * MAX_WALK_FROM_LANDING;
    }
  }
}
