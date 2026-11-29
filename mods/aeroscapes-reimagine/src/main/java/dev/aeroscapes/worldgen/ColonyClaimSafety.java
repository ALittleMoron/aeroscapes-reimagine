package dev.aeroscapes.worldgen;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ColonyClaimSafety {
  private static final TagKey<Structure> VILLAGES =
      TagKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace("village"));
  private static final ResourceLocation SKY_VILLAGE =
      ResourceLocation.fromNamespaceAndPath("skyvillages", "skyvillage");
  private static final int VILLAGE_MARGIN = 32;
  // Vanilla follows start references up to eight chunks. Add two chunks for village access.
  private static final int POSSIBLE_VILLAGE_REACH = 10;

  private ColonyClaimSafety() {}

  public static int foundingRadius() {
    for (ModConfig config : ModConfigs.getModConfigs("minecolonies")) {
      if (config.getType() != ModConfig.Type.SERVER
          || !(config.getSpec() instanceof ModConfigSpec spec)) continue;
      var radius = spec.getValues().get(java.util.List.of("claims", "initialColonySize"));
      if (radius instanceof ModConfigSpec.IntValue value) return value.get();
    }
    throw new IllegalStateException("Missing MineColonies initial claim configuration");
  }

  public static boolean canFound(ServerLevel level, BlockPos townHall, int radius) {
    var center = new ChunkPos(townHall);
    var area =
        new ClaimArea(center.x - radius, center.z - radius, center.x + radius, center.z + radius);
    Object manager = call(ColonyApi.MANAGER, null);
    for (int x = area.minX(); x <= area.maxX(); x++)
      for (int z = area.minZ(); z <= area.maxZ(); z++)
        if (owner(manager, level, new ChunkPos(x, z)) != 0) return false;
    return !protectsVillage(level, area);
  }

  public static boolean canExpand(ServerLevel level, ChunkPos chunk, Object colony) {
    int owner = owner(call(ColonyApi.MANAGER, null), level, chunk);
    if (owner != 0 && owner != (int) call(ColonyApi.COLONY_ID, colony)) return false;
    return !protectsVillage(level, new ClaimArea(chunk.x, chunk.z, chunk.x, chunk.z));
  }

  private static int owner(Object manager, ServerLevel level, ChunkPos chunk) {
    Object claim = call(ColonyApi.CLAIM, manager, level.dimension(), chunk);
    return claim == null ? 0 : (int) call(ColonyApi.OWNER, claim);
  }

  private static boolean protectsVillage(ServerLevel level, ClaimArea area) {
    if (level.dimension() != Level.OVERWORLD) return false;
    if (net.neoforged.fml.ModList.get().isLoaded("mca")) {
      var manager = (Iterable<?>) call(VillageApi.MANAGER, null, level);
      for (Object village : manager) {
        if ((boolean) call(VillageApi.IS_VILLAGE, village)
            && call(VillageApi.BOUNDS, village) instanceof BoundingBox bounds
            && area.intersects(bounds)) return true;
      }
    }
    if (!level.getServer().getWorldData().worldGenOptions().generateStructures()) return false;
    var chunks = level.getChunkSource();
    var state = chunks.getGeneratorState();
    for (var set : state.possibleStructureSets()) {
      var entries =
          set.value().structures().stream().filter(entry -> isVillage(entry.structure())).toList();
      if (entries.isEmpty()
          || !(set.value().placement() instanceof RandomSpreadStructurePlacement spread)) continue;
      int spacing = spread.spacing();
      int xMin = Math.floorDiv(area.minX() - POSSIBLE_VILLAGE_REACH, spacing);
      int zMin = Math.floorDiv(area.minZ() - POSSIBLE_VILLAGE_REACH, spacing);
      int xMax = Math.floorDiv(area.maxX() + POSSIBLE_VILLAGE_REACH, spacing);
      int zMax = Math.floorDiv(area.maxZ() + POSSIBLE_VILLAGE_REACH, spacing);
      for (int x = xMin; x <= xMax; x++) {
        for (int z = zMin; z <= zMax; z++) {
          var start =
              spread.getPotentialStructureChunk(state.getLevelSeed(), x * spacing, z * spacing);
          if (!area.near(start) || !spread.isStructureChunk(state, start.x, start.z)) continue;
          var chunk = level.getChunk(start.x, start.z, ChunkStatus.STRUCTURE_STARTS);
          for (var entry : entries) {
            var village = chunk.getStartForStructure(entry.structure().value());
            if (village != null && village.isValid() && area.intersects(village.getBoundingBox()))
              return true;
          }
        }
      }
    }
    return false;
  }

  private static boolean isVillage(Holder<Structure> structure) {
    return structure.is(VILLAGES) || structure.is(SKY_VILLAGE);
  }

  private record ClaimArea(int minX, int minZ, int maxX, int maxZ) {
    boolean intersects(BoundingBox bounds) {
      return (minX << 4) <= bounds.maxX() + VILLAGE_MARGIN
          && ((maxX << 4) + 15) >= bounds.minX() - VILLAGE_MARGIN
          && (minZ << 4) <= bounds.maxZ() + VILLAGE_MARGIN
          && ((maxZ << 4) + 15) >= bounds.minZ() - VILLAGE_MARGIN;
    }

    boolean near(ChunkPos chunk) {
      return chunk.x >= minX - POSSIBLE_VILLAGE_REACH
          && chunk.x <= maxX + POSSIBLE_VILLAGE_REACH
          && chunk.z >= minZ - POSSIBLE_VILLAGE_REACH
          && chunk.z <= maxZ + POSSIBLE_VILLAGE_REACH;
    }
  }

  private static Method method(String owner, String name, Class<?>... arguments) {
    try {
      return Class.forName(owner).getMethod(name, arguments);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException(
          "Cannot find settlement method " + owner + "." + name, failure);
    }
  }

  private static Object call(Method method, Object receiver, Object... arguments) {
    try {
      return method.invoke(receiver, arguments);
    } catch (IllegalAccessException | InvocationTargetException failure) {
      throw new IllegalStateException("Cannot read settlement claims through " + method, failure);
    }
  }

  private static final class ColonyApi {
    private static final String MANAGER_CLASS = "com.minecolonies.api.colony.IColonyManager";
    private static final Method MANAGER = method(MANAGER_CLASS, "getInstance");
    private static final Method CLAIM =
        method(MANAGER_CLASS, "getClaimData", ResourceKey.class, ChunkPos.class);
    private static final Method OWNER =
        method("com.minecolonies.api.colony.claim.IChunkClaimData", "getOwningColony");
    private static final Method COLONY_ID = method("com.minecolonies.core.colony.Colony", "getID");
  }

  private static final class VillageApi {
    private static final String VILLAGE_CLASS = "net.conczin.mca.server.world.data.Village";
    private static final Method MANAGER =
        method("net.conczin.mca.server.world.data.VillageManager", "get", ServerLevel.class);
    private static final Method IS_VILLAGE = method(VILLAGE_CLASS, "isVillage");
    private static final Method BOUNDS = method(VILLAGE_CLASS, "getBox");
  }
}
