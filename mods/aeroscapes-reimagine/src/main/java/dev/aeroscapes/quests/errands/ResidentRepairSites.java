package dev.aeroscapes.quests.errands;

import static dev.aeroscapes.quests.errands.ResidentErrandConditions.loaded;

import dev.aeroscapes.quests.errands.ResidentErrandConditions.Need;
import dev.otectus.mcaquests.compat.McaCompat;
import dev.otectus.mcaquests.compat.TownsteadBridge;
import dev.otectus.mcaquests.compat.mca.McaHandles;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.LoggerFactory;

final class ResidentRepairSites {
  private static final String KITCHEN_ROOM = "compat/farmersdelight/kitchen_l1";
  private static final ResourceLocation COOKING_POT =
      ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot");
  private static final SavedData.Factory<Claims> CLAIMS_FACTORY =
      new SavedData.Factory<>(Claims::new, Claims::load);

  private ResidentRepairSites() {}

  static Optional<BlockPos> find(ServerLevel level, Entity giver, Need need) {
    if (!(giver instanceof Mob resident)) return Optional.empty();
    var village = McaCompat.getHomeVillageId(giver);
    if (village.isEmpty()) return Optional.empty();
    if (need == Need.KITCHEN && !TownsteadBridge.Holder.get().isAvailable())
      return Optional.empty();
    // CTOV can place an open well just beyond MCA's registered building bounds.
    int margin = need == Need.WELL ? 12 : 4;
    return markers(level, giver.blockPosition(), 42)
        .filter(anchor -> McaCompat.isWithinVillage(level, village.getAsInt(), anchor, margin))
        .filter(anchor -> !claims(level).paid.contains(anchor.asLong()))
        .filter(anchor -> needsRepair(level, anchor, need))
        .sorted(Comparator.comparingDouble(point -> point.distSqr(giver.blockPosition())))
        .filter(anchor -> ResidentErrandConditions.walk(level, resident, anchor, 2))
        .findFirst();
  }

  private static java.util.stream.Stream<BlockPos> markers(
      ServerLevel level, BlockPos center, int radius) {
    return level
        .getPoiManager()
        .getInRange(poi -> poi.is(PoiTypes.FISHERMAN), center, radius, PoiManager.Occupancy.ANY)
        .map(record -> record.getPos())
        .filter(point -> loaded(level, point));
  }

  static Optional<BlockPos> site(ServerLevel level, BlockPos anchor, Need need) {
    if (!loaded(level, anchor)) return Optional.empty();
    var barrel = level.getBlockState(anchor);
    if (!barrel.is(Blocks.BARREL)) return Optional.empty();
    var facing = barrel.getValue(BarrelBlock.FACING);
    if (facing.getAxis() == Direction.Axis.Y) return Optional.empty();
    var mark = need == Need.KITCHEN ? Blocks.POLISHED_GRANITE : Blocks.POLISHED_ANDESITE;
    if (!level.getBlockState(anchor.below()).is(mark)) return Optional.empty();
    var station = anchor.relative(facing, 2);
    if (!loaded(level, station)) return Optional.empty();
    if (need == Need.KITCHEN) {
      if (!BuiltInRegistries.BLOCK
          .getKey(level.getBlockState(station).getBlock())
          .equals(COOKING_POT)) return Optional.empty();
      return Optional.of(station.below());
    }
    var work = station;
    if (!level.getBlockState(work.below()).is(Blocks.STONE_BRICKS)
        || !level.getBlockState(work.relative(facing.getOpposite())).is(Blocks.STONE_BRICKS)
        || !level
            .getBlockState(work.relative(facing.getCounterClockWise()))
            .is(Blocks.STONE_BRICKS)) {
      return Optional.empty();
    }
    return Optional.of(work);
  }

  private static boolean needsRepair(ServerLevel level, BlockPos anchor, Need need) {
    return site(level, anchor, need)
        .map(
            work ->
                need == Need.WELL
                    ? wellWater(level, anchor, work, false) && !wellWater(level, anchor, work, true)
                    : level.getBlockState(work).isAir())
        .orElse(false);
  }

  private static boolean wellWater(
      ServerLevel level, BlockPos barrel, BlockPos first, boolean requireSources) {
    var facing = level.getBlockState(barrel).getValue(BarrelBlock.FACING);
    var second = first.relative(facing);
    var across = facing.getClockWise();
    return List.of(first, second, first.relative(across), second.relative(across)).stream()
        .allMatch(
            pos -> {
              if (!loaded(level, pos)
                  || !level
                      .getBlockState(pos.below())
                      .isFaceSturdy(level, pos.below(), Direction.UP)) {
                return false;
              }
              var fluid = level.getFluidState(pos);
              if (requireSources) return fluid.is(FluidTags.WATER) && fluid.isSource();
              return level.getBlockState(pos).isAir() || level.getBlockState(pos).is(Blocks.WATER);
            });
  }

  static boolean usable(ServerLevel level, BlockPos anchor, Need need) {
    return site(level, anchor, need)
        .map(
            work -> {
              if (need == Need.WELL) return wellWater(level, anchor, work, true);
              var heat = level.getBlockState(work);
              return heat.getBlock() instanceof CampfireBlock && heat.getValue(CampfireBlock.LIT);
            })
        .orElse(false);
  }

  static boolean paid(ServerLevel level, BlockPos anchor) {
    return claims(level).paid.contains(anchor.asLong());
  }

  static boolean claim(ServerLevel level, BlockPos anchor) {
    var claims = claims(level);
    if (!claims.paid.add(anchor.asLong())) return false;
    claims.setDirty();
    return true;
  }

  static boolean cooked(ServerLevel level, BlockPos anchor, Entity resident) {
    var registered = TownsteadBridge.Holder.get().buildingAt(level, resident.blockPosition());
    return resident.distanceToSqr(anchor.getCenter()) < 64
        && registered
            .filter(
                room ->
                    room.family().endsWith("kitchen")
                        && room.min().getX() <= anchor.getX()
                        && room.max().getX() >= anchor.getX()
                        && room.min().getY() <= anchor.getY()
                        && room.max().getY() >= anchor.getY()
                        && room.min().getZ() <= anchor.getZ()
                        && room.max().getZ() >= anchor.getZ())
            .isPresent();
  }

  static boolean scanKitchen(ServerLevel level, BlockPos anchor) {
    var target = site(level, anchor, Need.KITCHEN);
    if (target.isEmpty()) return false;
    var manager = McaHandles.villageManager(level);
    if (manager == null) return false;
    var facing = level.getBlockState(anchor).getValue(BarrelBlock.FACING);
    var probe = target.orElseThrow().above().relative(facing);
    try {
      var managerType = manager.getClass();
      var nearest =
          (Optional<?>)
              managerType
                  .getMethod("findNearestVillage", BlockPos.class, int.class)
                  .invoke(manager, probe, 64);
      var village = nearest.orElse(null);
      var room =
          village == null
              ? Optional.empty()
              : (Optional<?>)
                  village
                      .getClass()
                      .getMethod("getFunctionalRoomAt", Level.class, BlockPos.class)
                      .invoke(village, level, probe);
      if (room.isPresent()) {
        var registered = room.orElseThrow();
        var roomType = registered.getClass();
        var category = roomType.getMethod("getType").invoke(registered);
        if (category.equals(KITCHEN_ROOM)) return true;
        if (!category.equals("building")
            || Boolean.TRUE.equals(roomType.getMethod("isTypeForced").invoke(registered)))
          return false;
        int id = (Integer) roomType.getMethod("getId").invoke(registered);
        // An ordinary building report returns early for an existing room. The blueprint
        // update scans that room's current blocks and validates the selected room type.
        var update =
            managerType.getMethod(
                "analyzeRegisteredRoomUpdate", village.getClass(), int.class, BlockPos.class);
        var scan = update.invoke(manager, village, id, probe);
        if (!matchesKitchen(scan)) {
          // A room registered with an empty hearth can lack that column in its saved floor.
          // The structure rescan rebuilds the floor from live geometry before reclassification.
          int structureId = (Integer) roomType.getMethod("getStructureId").invoke(registered);
          var refreshed =
              managerType
                  .getMethod("rescanStructure", village.getClass(), int.class)
                  .invoke(manager, village, structureId);
          if (!succeeded(refreshed)) return false;
          scan = update.invoke(manager, village, id, probe);
        }
        return commitKitchen(manager, scan, "commitRegisteredRoomUpdate");
      }
      var scan =
          managerType.getMethod("analyzeRoomAddition", BlockPos.class).invoke(manager, probe);
      return commitKitchen(manager, scan, "commitRoomAddition");
    } catch (ReflectiveOperationException error) {
      LoggerFactory.getLogger(ResidentRepairSites.class)
          .warn("Could not update the MCA kitchen", error);
      return false;
    }
  }

  private static boolean commitKitchen(Object manager, Object scan, String method)
      throws ReflectiveOperationException {
    if (!matchesKitchen(scan)) return false;
    Object result =
        manager
            .getClass()
            .getMethod(method, scan.getClass(), String.class)
            .invoke(manager, scan, KITCHEN_ROOM);
    return succeeded(result);
  }

  private static boolean matchesKitchen(Object scan) throws ReflectiveOperationException {
    return Boolean.TRUE.equals(
        scan.getClass().getMethod("matchesType", String.class).invoke(scan, KITCHEN_ROOM));
  }

  private static boolean succeeded(Object result) {
    return result instanceof Enum<?> status && status.name().equals("SUCCESS");
  }

  private static Claims claims(ServerLevel level) {
    return level
        .getDataStorage()
        .computeIfAbsent(CLAIMS_FACTORY, "aeroscapes_resident_repair_claims");
  }

  private static final class Claims extends SavedData {
    private final Set<Long> paid = new HashSet<>();

    static Claims load(CompoundTag data, HolderLookup.Provider provider) {
      var claims = new Claims();
      for (long pos : data.getLongArray("PaidSites")) claims.paid.add(pos);
      return claims;
    }

    @Override
    public CompoundTag save(CompoundTag data, HolderLookup.Provider provider) {
      data.putLongArray("PaidSites", paid.stream().sorted().mapToLong(Long::longValue).toArray());
      return data;
    }
  }
}
