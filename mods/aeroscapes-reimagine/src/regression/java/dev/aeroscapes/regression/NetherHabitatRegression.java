package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.slf4j.Logger;

/** Checks representative natural Nether caverns on the dedicated server's actual seed. */
final class NetherHabitatRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final int STRIDE = 128;
  private static final int MAX_RADIUS = 8192;
  private static final int MAX_CHUNKS_PER_HABITAT = 8;
  private static final int CEILING = 127;
  private static final List<Integer> SEARCH_HEIGHTS = List.of(32, 52, 72, 96);
  private static final Set<String> VANILLA =
      Set.of(
          "basalt_deltas", "crimson_forest", "nether_wastes", "soul_sand_valley", "warped_forest");
  private static final Set<String> BETTER_NETHER =
      Set.of(
          "bone_reef",
          "crimson_glowing_woods",
          "crimson_pinewood",
          "flooded_deltas",
          "gloomwood",
          "gravel_desert",
          "magma_land",
          "nether_grasslands",
          "nether_jungle",
          "nether_mushroom_forest",
          "nether_mushroom_forest_edge",
          "nether_swampland",
          "nether_swampland_terraces",
          "old_fungiwoods",
          "old_swampland",
          "old_warped_woods",
          "poor_nether_grasslands",
          "soul_plain",
          "sulfuric_bone_reef",
          "upside_down_forest",
          "upside_down_forest_cleared",
          "wart_forest",
          "wart_forest_edge");
  private static final Set<String> LUMINOUS = Set.of("ash_forest", "fungal_plains");
  private static final ResourceLocation ASH = ResourceLocation.parse("luminous_nether:ash_forest");
  private static final ResourceLocation FUNGAL =
      ResourceLocation.parse("luminous_nether:fungal_plains");
  private static final ResourceLocation GLOOMWOOD =
      ResourceLocation.parse("betternether:gloomwood");
  private static final List<ResourceLocation> TARGETS =
      List.of(
          ResourceLocation.withDefaultNamespace("nether_wastes"),
          ASH,
          FUNGAL,
          GLOOMWOOD,
          ResourceLocation.parse("betternether:nether_jungle"));
  private static final Set<ResourceLocation> CEILING_FLORA =
      Set.of(
          ResourceLocation.parse("luminous_nether:ash_vines"),
          ResourceLocation.parse("luminous_nether:driprot_vine"),
          ResourceLocation.parse("luminous_nether:driprot"),
          ResourceLocation.parse("betternether:ceiling_mushrooms"),
          ResourceLocation.parse("betternether:black_vine"),
          ResourceLocation.parse("betternether:blooming_vine"),
          ResourceLocation.parse("betternether:eye_vine"),
          ResourceLocation.parse("betternether:golden_vine"),
          ResourceLocation.parse("betternether:gloomsculk_vine"),
          ResourceLocation.parse("betternether:gloomwisp_vine"),
          ResourceLocation.parse("betternether:lumabus_vine"),
          ResourceLocation.parse("betternether:golden_lumabus_vine"),
          ResourceLocation.parse("betternether:whispering_gourd_vine"));
  private static final Set<ResourceLocation> ORES =
      Set.of(
          ResourceLocation.withDefaultNamespace("nether_quartz_ore"),
          ResourceLocation.withDefaultNamespace("ancient_debris"),
          ResourceLocation.parse("createmetallurgy:wolframite_ore"));

  private record Surface(
      BlockPos floor, ResourceLocation block, BlockPos neighbor, BlockPos roof) {}

  private record Material(BlockPos position, ResourceLocation block) {}

  private record Flora(BlockPos plant, ResourceLocation block, BlockPos attachment) {}

  private static final class Habitat {
    final List<BlockPos> candidates = new ArrayList<>();
    Surface surface;
    Flora flora;
    Material providerBlock;
    boolean bedrock;
  }

  private NetherHabitatRegression() {}

  static void verify(ServerLevel level) {
    if (level == null) throw new IllegalStateException("Missing Minecraft Nether level");
    if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)
        || !generator.generatorSettings().is(NoiseGeneratorSettings.NETHER)) {
      throw new IllegalStateException(
          "Expected the Minecraft Nether noise settings, found "
              + level.getChunkSource().getGenerator());
    }
    var noise = generator.generatorSettings().value();
    require(
        noise.noiseSettings().minY() == 0
            && noise.noiseSettings().height() == CEILING + 1
            && level.dimensionType().logicalHeight() == CEILING + 1
            && noise.seaLevel() == 32
            && noise.defaultBlock().is(Blocks.NETHERRACK)
            && noise.defaultFluid().is(Blocks.LAVA),
        "Expected ordinary Nether noise bounds, rock and lava");

    var source = generator.getBiomeSource();
    Set<ResourceLocation> expected = new TreeSet<>();
    VANILLA.forEach(name -> expected.add(ResourceLocation.withDefaultNamespace(name)));
    BETTER_NETHER.forEach(
        name -> expected.add(ResourceLocation.fromNamespaceAndPath("betternether", name)));
    LUMINOUS.forEach(
        name -> expected.add(ResourceLocation.fromNamespaceAndPath("luminous_nether", name)));
    Set<ResourceLocation> possible = new TreeSet<>();
    source.possibleBiomes().forEach(holder -> possible.add(biomeId(holder)));
    Set<ResourceLocation> missingPossible = new TreeSet<>(expected);
    missingPossible.removeAll(possible);
    LOGGER.info(
        "Nether habitat seed={} source={} possible={} missingPossible={}",
        level.getSeed(),
        source.getClass().getName(),
        possible,
        missingPossible);

    Map<ResourceLocation, Habitat> habitats = new LinkedHashMap<>();
    TARGETS.forEach(id -> habitats.put(id, new Habitat()));
    Map<ResourceLocation, BlockPos> climate = new TreeMap<>();
    search(source, level.getChunkSource().randomState().sampler(), expected, habitats, climate);
    Set<ResourceLocation> unseen = new TreeSet<>(expected);
    unseen.removeAll(climate.keySet());
    LOGGER.info("Nether habitat climate witnesses={} unseenInBoundedSearch={}", climate, unseen);

    Map<ResourceLocation, BlockPos> ores = new TreeMap<>();
    Set<ResourceLocation> missingSurface = new TreeSet<>();
    boolean bedrock = false;
    boolean betterNetherFlora = false;
    for (var entry : habitats.entrySet()) {
      ResourceLocation biome = entry.getKey();
      Habitat habitat = entry.getValue();
      boolean provider = !biome.getNamespace().equals("minecraft");
      boolean betterNether = biome.getNamespace().equals("betternether");
      boolean sampleFlora = biome.equals(ASH) || (betterNether && !betterNetherFlora);
      for (BlockPos candidate : habitat.candidates) {
        inspect(level, biome, habitat, candidate, ores);
        if (habitat.surface != null
            && (!provider || habitat.providerBlock != null)
            && (!sampleFlora || habitat.flora != null)
            && (provider || ores.keySet().containsAll(ORES))) break;
      }
      if (habitat.surface == null || (provider && habitat.providerBlock == null)) {
        missingSurface.add(biome);
      }
      bedrock |= habitat.bedrock;
      betterNetherFlora |= betterNether && habitat.flora != null;
      LOGGER.info(
          "Nether habitat FULL biome={} candidates={} surface={} providerBlock={} hangingFlora={}"
              + " bedrockColumn={}",
          biome,
          habitat.candidates,
          habitat.surface,
          habitat.providerBlock,
          habitat.flora,
          habitat.bedrock);
    }
    Set<ResourceLocation> missingOre = new TreeSet<>(ORES);
    missingOre.removeAll(ores.keySet());
    LOGGER.info("Nether habitat FULL ore witnesses={} unseenInSample={}", ores, missingOre);
    require(missingPossible.isEmpty(), "Nether biome source omits " + missingPossible);
    require(
        missingSurface.isEmpty(),
        "No representative natural FULL cavern surface for " + missingSurface);
    require(bedrock, "No generated column has both ordinary Nether bedrock limits");
    require(
        habitats.get(ASH).flora != null, "No attached natural Ash Forest ceiling flora in sample");
    require(betterNetherFlora, "No attached natural BetterNether ceiling flora in sample");
    require(missingOre.isEmpty(), "No natural block witness for Nether ores " + missingOre);
    LOGGER.info("Nether habitat regression passed: seed={}", level.getSeed());
  }

  private static void search(
      BiomeSource source,
      Climate.Sampler sampler,
      Set<ResourceLocation> expected,
      Map<ResourceLocation, Habitat> habitats,
      Map<ResourceLocation, BlockPos> climate) {
    for (int radius = 0; radius <= MAX_RADIUS; radius += STRIDE) {
      for (int x = -radius; x <= radius; x += STRIDE) {
        for (int z = -radius; z <= radius; z += STRIDE) {
          if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
          for (int y : SEARCH_HEIGHTS) {
            BlockPos point = new BlockPos(x + 8, y, z + 8);
            ResourceLocation biome =
                biomeId(source.getNoiseBiome((x + 8) >> 2, y >> 2, (z + 8) >> 2, sampler));
            climate.putIfAbsent(biome, point);
            Habitat habitat = habitats.get(biome);
            if (habitat != null
                && habitat.candidates.size() < MAX_CHUNKS_PER_HABITAT
                && habitat.candidates.stream()
                    .noneMatch(p -> p.getX() == point.getX() && p.getZ() == point.getZ())) {
              habitat.candidates.add(point);
            }
          }
        }
      }
      if (climate.keySet().containsAll(expected)
          && habitats.values().stream()
              .allMatch(h -> h.candidates.size() == MAX_CHUNKS_PER_HABITAT)) return;
    }
  }

  private static void inspect(
      ServerLevel level,
      ResourceLocation biome,
      Habitat habitat,
      BlockPos candidate,
      Map<ResourceLocation, BlockPos> ores) {
    ChunkPos position = new ChunkPos(candidate);
    LevelChunk chunk = level.getChunk(position.x, position.z);
    LOGGER.info(
        "Nether habitat FULL sample seed={} source={} chunk={} storedAtSource={}",
        level.getSeed(),
        biome,
        position,
        storedBiome(chunk, candidate));
    BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    for (int x = position.getMinBlockX() + 2; x <= position.getMaxBlockX() - 2; x++) {
      for (int z = position.getMinBlockZ() + 2; z <= position.getMaxBlockZ() - 2; z++) {
        habitat.bedrock |=
            chunk.getBlockState(cursor.set(x, 0, z)).is(Blocks.BEDROCK)
                && chunk.getBlockState(cursor.set(x, CEILING, z)).is(Blocks.BEDROCK);
        for (int y = 1; y < CEILING - 1; y++) {
          cursor.set(x, y, z);
          BlockState state = chunk.getBlockState(cursor);
          if (state.isAir()) continue;
          ResourceLocation block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
          if (ORES.contains(block)) ores.putIfAbsent(block, cursor.immutable());
          if (!storedBiome(chunk, cursor).equals(biome)) continue;
          if (habitat.providerBlock == null
              && !biome.getNamespace().equals("minecraft")
              && block.getNamespace().equals(biome.getNamespace())) {
            habitat.providerBlock = new Material(cursor.immutable(), block);
          }
          if (habitat.surface == null
              && naturalFloor(biome, block)
              && state.isFaceSturdy(chunk, cursor, Direction.UP)
              && chunk.getBlockState(cursor.above()).isAir()
              && chunk.getBlockState(cursor.above(2)).isAir()
              && biomeId(level.getBiome(cursor.above())).equals(biome)) {
            BlockPos neighbor = walkableNeighbor(chunk, cursor);
            BlockPos roof = cavernRoof(chunk, cursor);
            if (neighbor != null && roof != null) {
              habitat.surface = new Surface(cursor.immutable(), block, neighbor, roof);
            }
          }
          if (habitat.flora == null
              && block.getNamespace().equals(biome.getNamespace())
              && CEILING_FLORA.contains(block)) {
            habitat.flora = attachedFlora(chunk, cursor, block);
          }
        }
      }
    }
  }

  private static boolean naturalFloor(ResourceLocation biome, ResourceLocation block) {
    if (biome.equals(ASH) || biome.equals(FUNGAL)) {
      return block.getNamespace().equals("luminous_nether")
          && (biome.equals(ASH)
              ? block.getPath().equals("solid_ash") || block.getPath().equals("charred_netherrack")
              : block.getPath().equals("fungirack") || block.getPath().equals("golden_nylium"));
    }
    return block.equals(ResourceLocation.withDefaultNamespace("netherrack"))
        || block.equals(ResourceLocation.withDefaultNamespace("basalt"))
        || block.equals(ResourceLocation.withDefaultNamespace("blackstone"))
        || block.equals(ResourceLocation.withDefaultNamespace("gravel"))
        || (biome.getNamespace().equals("betternether")
            && block.getNamespace().equals("betternether"));
  }

  private static BlockPos walkableNeighbor(LevelChunk chunk, BlockPos floor) {
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      BlockPos adjacent = floor.relative(direction);
      if (chunk.getBlockState(adjacent).isFaceSturdy(chunk, adjacent, Direction.UP)
          && chunk.getBlockState(adjacent.above()).isAir()
          && chunk.getBlockState(adjacent.above(2)).isAir()) return adjacent;
    }
    return null;
  }

  private static BlockPos cavernRoof(LevelChunk chunk, BlockPos floor) {
    for (int y = floor.getY() + 3; y <= CEILING; y++) {
      BlockPos roof = floor.atY(y);
      if (chunk.getBlockState(roof).isFaceSturdy(chunk, roof, Direction.DOWN)) return roof;
    }
    return null;
  }

  private static Flora attachedFlora(LevelChunk chunk, BlockPos plant, ResourceLocation block) {
    if (!chunk.getBlockState(plant.below()).isAir()) return null;
    for (int y = plant.getY() + 1; y <= Math.min(plant.getY() + 24, CEILING - 1); y++) {
      BlockPos support = plant.atY(y);
      BlockState state = chunk.getBlockState(support);
      ResourceLocation above = BuiltInRegistries.BLOCK.getKey(state.getBlock());
      if (above.getNamespace().equals(block.getNamespace()) && CEILING_FLORA.contains(above))
        continue;
      return state.isFaceSturdy(chunk, support, Direction.DOWN)
          ? new Flora(plant.immutable(), block, support)
          : null;
    }
    return null;
  }

  private static ResourceLocation storedBiome(LevelChunk chunk, BlockPos point) {
    return biomeId(chunk.getNoiseBiome(point.getX() >> 2, point.getY() >> 2, point.getZ() >> 2));
  }

  private static ResourceLocation biomeId(Holder<Biome> holder) {
    return holder.unwrapKey().orElseThrow().location();
  }

  private static void require(boolean passed, String failure) {
    if (!passed) throw new IllegalStateException(failure);
  }
}
