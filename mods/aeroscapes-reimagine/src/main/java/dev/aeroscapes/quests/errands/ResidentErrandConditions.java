package dev.aeroscapes.quests.errands;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.aeroscapes.season.SeasonRules;
import dev.otectus.mcaquests.api.McaQuestsApi;
import dev.otectus.mcaquests.compat.McaCompat;
import dev.otectus.mcaquests.quest.condition.QuestCondition;
import dev.otectus.mcaquests.quest.condition.QuestConditionType;
import dev.otectus.mcaquests.quest.condition.QuestContext;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public record ResidentErrandConditions(Need need) implements QuestCondition {
  private static QuestConditionType<ResidentErrandConditions> type;

  static void register() {
    MapCodec<ResidentErrandConditions> codec =
        Codec.STRING
            .xmap(
                value -> Need.valueOf(value.toUpperCase(Locale.ROOT)),
                need -> need.name().toLowerCase(Locale.ROOT))
            .fieldOf("need")
            .xmap(ResidentErrandConditions::new, ResidentErrandConditions::need);
    type = McaQuestsApi.registerCondition(ResidentQuests.id("resident_need"), codec);
  }

  @Override
  public QuestConditionType<?> type() {
    return type;
  }

  @Override
  public boolean test(QuestContext context) {
    return switch (need) {
      case WINTER -> season(context.level()).equals("winter");
      case HUNT -> hunt(context.level(), context.villager());
      case ESCORT -> escort(context.level(), context.villager());
      case LOCAL_MESSAGE, ISLAND_MESSAGE, FAMILY_REMEDY -> recipient(context, need).isPresent();
      case WELL, KITCHEN ->
          ResidentRepairSites.find(context.level(), context.villager(), need).isPresent();
      case KEEPSAKE -> keepsake(context.level(), context.villager()).isPresent();
    };
  }

  @Override
  public Component describe() {
    return ResidentQuests.line("condition." + need.name().toLowerCase(Locale.ROOT));
  }

  static String season(ServerLevel level) {
    return SeasonRules.calendar(level)
        .map(
            date ->
                switch (date.dayOfYear() / date.daysPerTerm() / 6) {
                  case 0 -> "spring";
                  case 1 -> "summer";
                  case 2 -> "autumn";
                  default -> "winter";
                })
        .orElse("ordinary");
  }

  private static boolean hunt(ServerLevel level, Entity giver) {
    return level
        .getEntitiesOfClass(
            Zombie.class,
            giver.getBoundingBox().inflate(32, 8, 32),
            zombie ->
                zombie.getType() == net.minecraft.world.entity.EntityType.ZOMBIE
                    && zombie.isAlive()
                    && walk(level, zombie, giver.blockPosition(), 2))
        .stream()
        .findAny()
        .isPresent();
  }

  private static boolean escort(ServerLevel level, Entity giver) {
    return giver instanceof Mob mob
        && McaCompat.getHomePos(giver)
            .filter(home -> distance(giver, home, 10, 37))
            .filter(home -> level.getBlockState(home).is(net.minecraft.tags.BlockTags.BEDS))
            .filter(home -> walk(level, mob, home, 2))
            .isPresent();
  }

  static Optional<BlockPos> keepsake(ServerLevel level, Entity giver) {
    return McaCompat.getHomePos(giver)
        .filter(point -> loaded(level, point))
        .filter(home -> level.getBlockState(home).is(net.minecraft.tags.BlockTags.BEDS))
        .filter(home -> giver instanceof Mob mob && walk(level, mob, home, 2));
  }

  static Optional<Recipient> recipient(QuestContext context, Need need) {
    Entity giver = context.villager();
    ServerLevel level = context.level();
    var home = McaCompat.getHomeVillageId(giver);
    if (home.isEmpty() || !(giver instanceof Mob mob)) return Optional.empty();
    Predicate<Entity> participant =
        resident ->
            !resident.getUUID().equals(giver.getUUID())
                && resident.isAlive()
                && McaCompat.isMcaVillager(resident);
    if (need == Need.FAMILY_REMEDY) {
      return McaCompat.relativeCandidates(level, giver, "any").stream()
          .filter(candidate -> candidate.matches("infected"))
          .map(candidate -> level.getEntity(candidate.uuid()))
          .filter(resident -> resident != null && participant.test(resident))
          .filter(
              resident ->
                  distance(giver, resident.blockPosition(), 0, 42)
                      && walk(level, mob, resident.blockPosition(), 2))
          .min(Comparator.comparingDouble(giver::distanceToSqr))
          .flatMap(ResidentErrandConditions::named);
    }
    if (need == Need.LOCAL_MESSAGE) {
      return McaCompat.loadedVillageResidents(level, home.getAsInt()).stream()
          .filter(participant)
          .filter(
              resident ->
                  distance(giver, resident.blockPosition(), 7, 40)
                      && walk(level, mob, resident.blockPosition(), 1))
          .min(Comparator.comparingDouble(giver::distanceToSqr))
          .flatMap(ResidentErrandConditions::named);
    }
    if (context.stableRandom("island_dispatch").nextInt(8) != 0) return Optional.empty();
    var known = ResidentFlightRoutes.recipient(context);
    if (known.isPresent()) return known;
    return level
        .getEntitiesOfClass(Mob.class, giver.getBoundingBox().inflate(144, 48, 144), participant)
        .stream()
        .filter(resident -> distance(giver, resident.blockPosition(), 54, 144))
        .filter(resident -> context.data().knownPlaces().person(resident.getUUID()).isPresent())
        .filter(
            resident ->
                McaCompat.getHomeVillageId(resident).stream()
                    .anyMatch(value -> value != home.getAsInt()))
        .sorted(Comparator.comparingDouble(giver::distanceToSqr))
        .limit(8)
        .filter(resident -> certifiedRoute(level, mob, resident))
        .findFirst()
        .flatMap(ResidentErrandConditions::named);
  }

  private static Optional<Recipient> named(Entity resident) {
    return McaCompat.getHomeVillageName(resident)
        .filter(name -> !name.isBlank())
        .map(
            village ->
                new Recipient(
                    resident.getUUID(),
                    McaCompat.getVillagerDisplayName(resident),
                    village,
                    resident.blockPosition()));
  }

  private static boolean distance(Entity entity, BlockPos point, int min, int max) {
    double square = entity.distanceToSqr(Vec3.atBottomCenterOf(point));
    return square >= min * min && square <= max * max;
  }

  static boolean loaded(ServerLevel level, BlockPos pos) {
    return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
  }

  static boolean walk(ServerLevel level, Mob mob, BlockPos destination, int approach) {
    if (!loaded(level, destination)) return false;
    var path = mob.getNavigation().createPath(destination, approach);
    return path != null && path.canReach();
  }

  private static boolean certifiedRoute(ServerLevel level, Mob from, Mob to) {
    Optional<BlockPos> origin = landing(level, from);
    if (origin.isEmpty()) return false;
    Optional<BlockPos> destination = landing(level, to);
    if (destination.isEmpty()) return false;
    BlockPos a = origin.get();
    BlockPos b = destination.get();
    int travelY = Math.max(a.getY(), b.getY()) + 12;
    if (!columnClear(level, a, travelY) || !columnClear(level, b, travelY)) return false;
    int steps = Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ()));
    int gap = 0;
    boolean crossedGap = false;
    for (int i = 0; i <= steps; i++) {
      double t = (double) i / steps;
      int x = (int) Math.round(a.getX() + t * (b.getX() - a.getX()));
      int z = (int) Math.round(a.getZ() + t * (b.getZ() - a.getZ()));
      var point = new BlockPos(x, travelY, z);
      if (!airspace(level, point)) return false;
      int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
      gap = surface < Math.min(a.getY(), b.getY()) - 24 ? gap + 1 : 0;
      crossedGap |= gap >= 12;
    }
    return crossedGap;
  }

  private static Optional<BlockPos> landing(ServerLevel level, Mob resident) {
    BlockPos center = resident.blockPosition();
    for (BlockPos point :
        BlockPos.spiralAround(
            center, 12, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH)) {
      if (!loaded(level, point)) continue;
      int y =
          level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, point.getX(), point.getZ());
      if (Math.abs(y - center.getY()) > 6) continue;
      BlockPos pad = point.atY(y);
      boolean solid = true;
      for (BlockPos floor : BlockPos.betweenClosed(pad.offset(-2, -1, -2), pad.offset(2, -1, 2))) {
        if (!loaded(level, floor)
            || !level
                .getBlockState(floor)
                .isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)) {
          solid = false;
          break;
        }
      }
      if (solid && airspace(level, pad) && walk(level, resident, pad, 1)) return Optional.of(pad);
    }
    return Optional.empty();
  }

  private static boolean columnClear(ServerLevel level, BlockPos from, int top) {
    for (int y = from.getY(); y <= top; y += 3) {
      if (!airspace(level, from.atY(y))) return false;
    }
    return true;
  }

  private static boolean airspace(ServerLevel level, BlockPos point) {
    if (!level.isInWorldBounds(point.above(3))) return false;
    for (BlockPos block : BlockPos.betweenClosed(point.offset(-2, 0, -2), point.offset(2, 3, 2))) {
      if (!loaded(level, block) || !level.getBlockState(block).isAir()) return false;
    }
    return true;
  }

  public enum Need {
    WINTER,
    HUNT,
    ESCORT,
    LOCAL_MESSAGE,
    ISLAND_MESSAGE,
    FAMILY_REMEDY,
    KEEPSAKE,
    WELL,
    KITCHEN
  }

  record Recipient(java.util.UUID person, Component name, String village, BlockPos position) {}
}
