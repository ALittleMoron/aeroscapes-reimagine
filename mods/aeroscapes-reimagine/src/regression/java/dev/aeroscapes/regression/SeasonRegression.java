package dev.aeroscapes.regression;

import com.agricraft.agricraft.api.AgriApi;
import com.agricraft.agricraft.api.genetic.AgriGenome;
import com.agricraft.agricraft.common.block.CropState;
import com.agricraft.agricraft.common.block.entity.CropBlockEntity;
import com.agricraft.agricraft.common.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.teamtea.eclipticseasons.api.EclipticSeasonsApi;
import com.teamtea.eclipticseasons.api.constant.solar.SolarTerm;
import com.teamtea.eclipticseasons.api.data.crop.GrowParameter;
import com.teamtea.eclipticseasons.common.core.SolarHolders;
import com.teamtea.eclipticseasons.common.core.crop.CropGrowthHandler;
import com.teamtea.eclipticseasons.common.hook.ESEventHook;
import com.teamtea.eclipticseasons.config.CommonConfig;
import dev.aeroscapes.season.AgriCraftSeasonIntegration;
import dev.aeroscapes.season.SeasonRules;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import vectorwing.farmersdelight.common.block.BuddingTomatoBlock;

@EventBusSubscriber(modid = "aeroscapes_regression", value = Dist.DEDICATED_SERVER)
public final class SeasonRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static CropFixture fixture;

  private SeasonRegression() {}

  @SubscribeEvent
  public static void onStarted(ServerStartedEvent event) {
    if (!Boolean.getBoolean("aeroscapes.regression.seasonData")) return;
    var level = event.getServer().overworld();
    var calendar = SeasonRules.calendar(level).orElseThrow();
    var api = EclipticSeasonsApi.getInstance();
    require(calendar.daysPerTerm() == 7, "The running world uses seven days per term");
    require(
        calendar.dayOfYear() == Math.floorMod(api.getSolarDays(level), 168),
        "The inventory calendar reads the same day as the native provider");
    int expectedDay = Integer.getInteger("aeroscapes.regression.seasonExpectedDay", -1);
    if (expectedDay >= 0) {
      require(
          api.getSolarDays(level) == expectedDay,
          "The live calendar has the expected initial or restored day");
    }

    var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
    var jungle = CropGrowthHandler.getclimateTypeHolder(biomes.getHolderOrThrow(Biomes.JUNGLE));
    var frostFree = ResourceLocation.parse("aeroscapes_reimagine:frost_free");
    require(jungle != null && jungle.is(frostFree), "Frost-free climate wins for the jungle");
    var plains = CropGrowthHandler.getclimateTypeHolder(biomes.getHolderOrThrow(Biomes.PLAINS));
    require(plains != null && !plains.is(frostFree), "Plains keep a distinct seasonal climate");

    for (String crop :
        List.of(
            "minecraft:sweet_berry_bush",
            "farmersdelight:budding_tomatoes",
            "farmersdelight:tomatoes",
            "farmersdelight:cabbages",
            "farmersdelight:onions",
            "farmersdelight:rice",
            "farmersdelight:rice_panicles")) {
      var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(crop)).orElseThrow();
      require(
          CropGrowthHandler.getControlMap(block) != null, "Native crop rules loaded for " + crop);
    }
    require(CommonConfig.Crop.enableCrop.get(), "Seasonal crop rules are active");
    require(CommonConfig.Temperature.snowDown.get(), "Physical snowfall enabled");
    require(CommonConfig.Temperature.iceMelt.get(), "Seasonal thaw enabled");
    require(!CommonConfig.Temperature.heatStroke.get(), "Thermal effects are handled by LSO");
    LOGGER.info("Season provider data regression passed at day {}", api.getSolarDays(level));
    if (Boolean.getBoolean("aeroscapes.regression.seasonCrops")
        || Boolean.getBoolean("aeroscapes.regression.seasonAliases")) {
      require(api.getSolarDays(level) == 0, "The crop fixture starts on day 0");
      require(
          CommonConfig.isForceCropCompatMode(),
          "The pack routes ordinary random ticks through Ecliptic's force-compatibility hook");
      fixture = new CropFixture(level, biomes.getHolderOrThrow(Biomes.PLAINS));
    }
  }

  @SubscribeEvent
  public static void onTick(ServerTickEvent.Post event) {
    if (fixture == null || fixture.level.getServer() != event.getServer()) return;
    try {
      if (fixture.tick()) {
        fixture.close();
        fixture = null;
        if (Boolean.getBoolean("aeroscapes.regression.seasonCrops")) {
          LOGGER.info("Season crop regression passed");
        }
      }
    } catch (RuntimeException failure) {
      fixture.close();
      fixture = null;
      throw failure;
    }
  }

  private enum Bed {
    OUTDOOR,
    CANOPY,
    CLOSED,
    OPEN_DOOR,
    DIM,
    SUMMER
  }

  /** Operates in an empty sky volume of the disposable fixture world. */
  private static final class CropFixture {
    private static final int TRIALS = 32;
    private static final int MAX_LIGHT_WAIT = 100;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Bed[] BEDS = Bed.values();

    private final ServerLevel level;
    private final BlockPos pos;
    private final LevelChunkSection section;
    private final Holder<Biome> originalBiome;
    private final BuddingTomatoBlock tomato;
    private final AgriGenome sticksTomato;
    private final FakePlayer player;
    private final boolean[][] closedDoorGrowth = new boolean[TRIALS][4];
    private int bed;
    private int wait;

    private CropFixture(ServerLevel level, Holder<Biome> plains) {
      this.level = level;
      var spawn = level.getSharedSpawnPos();
      var chunk =
          level
              .getChunkSource()
              .getChunkNow(
                  SectionPos.blockToSectionCoord(spawn.getX()),
                  SectionPos.blockToSectionCoord(spawn.getZ()));
      require(chunk != null, "The spawn fixture chunk is already loaded");
      pos = chunk.getPos().getBlockAt(8, level.getMaxBuildHeight() - 28, 8);
      require(
          BlockPos.betweenClosedStream(pos.offset(-3, -1, -3), pos.offset(3, 4, 3))
                  .allMatch(p -> level.getBlockState(p).isAir())
              && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ())
                  < pos.getY(),
          "The fixture requires free sky above the natural spawn");
      section = chunk.getSection(level.getSectionIndex(pos.getY()));
      originalBiome = CropGrowthHandler.getCropBiome(level, pos);
      var buddingTomatoes =
          vectorwing.farmersdelight.common.registry.ModBlocks.BUDDING_TOMATO_CROP.get();
      if (!(buddingTomatoes instanceof BuddingTomatoBlock crop)) {
        throw new IllegalStateException("Expected Farmer's Delight's native budding tomato block");
      }
      tomato = crop;
      sticksTomato =
          new AgriGenome(
              AgriApi.getPlant(
                      ResourceLocation.parse("farmersdelight:tomato"), level.registryAccess())
                  .orElseThrow());
      player =
          new FakePlayer(
              level,
              new GameProfile(
                  UUID.fromString("fb463014-927c-4b04-a718-e3dca1bdb65a"), "SeasonCrops"));
      try {
        setBiome(plains);
        require(
            CropGrowthHandler.getCropBiome(level, pos).is(Biomes.PLAINS),
            "Crop fixture uses the real plains climate");
        build(Bed.OUTDOOR);
      } catch (RuntimeException failure) {
        close();
        throw failure;
      }
    }

    private void setBiome(Holder<Biome> biome) {
      int qx = QuartPos.fromBlock(pos.getX());
      int qy = QuartPos.fromBlock(pos.getY());
      int qz = QuartPos.fromBlock(pos.getZ());
      section.fillBiomesFromNoise(
          (x, y, z, sampler) ->
              x == qx && y == qy && z == qz ? biome : section.getNoiseBiome(x & 3, y & 3, z & 3),
          level.getChunkSource().randomState().sampler(),
          qx & ~3,
          qy & ~3,
          qz & ~3);
    }

    private void build(Bed room) {
      clear();
      boolean roof = room != Bed.OUTDOOR && room != Bed.SUMMER;
      boolean walls = roof && room != Bed.CANOPY;
      for (var p : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 4, 2))) {
        boolean perimeter =
            Math.abs(p.getX() - pos.getX()) == 2 || Math.abs(p.getZ() - pos.getZ()) == 2;
        if (p.getY() == pos.getY() - 1
            || (roof && p.getY() == pos.getY() + 4)
            || (walls && perimeter)) place(p, Blocks.STONE.defaultBlockState());
      }
      if (roof) place(pos.above(room == Bed.DIM ? 4 : 3), Blocks.SEA_LANTERN.defaultBlockState());
      if (room == Bed.CLOSED || room == Bed.OPEN_DOOR) {
        var door =
            Blocks.OAK_DOOR
                .defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.OPEN, room == Bed.OPEN_DOOR);
        var doorPos = pos.south(2);
        place(
            doorPos, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        place(
            doorPos.above(),
            door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
      }
      place(
          pos.below(),
          Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
    }

    private boolean tick() {
      Bed room = BEDS[bed];
      int above = level.getRawBrightness(pos.above(), 0);
      int plant = level.getRawBrightness(pos, 0);
      int sky = level.getBrightness(LightLayer.SKY, pos.above());
      int block = level.getBrightness(LightLayer.BLOCK, pos.above());
      boolean openSky = room == Bed.OUTDOOR || room == Bed.SUMMER;
      boolean ready =
          room == Bed.DIM
              ? above == 12 && plant >= 10 && sky <= 12 && block == 12
              : above > 12 && plant >= 10 && (openSky ? sky > 12 : block > 12);
      if (++wait < 4 || !ready) {
        require(
            wait <= MAX_LIGHT_WAIT,
            "Lighting did not settle for "
                + room
                + ": "
                + above
                + "/"
                + plant
                + "/"
                + sky
                + "/"
                + block);
        return false;
      }

      var calendar = SolarHolders.getSaveData(level);
      int originalDay = calendar.getSolarTermsDay();
      try {
        if (room == Bed.OUTDOOR && Boolean.getBoolean("aeroscapes.regression.seasonAliases")) {
          verifyAliases();
          if (!Boolean.getBoolean("aeroscapes.regression.seasonCrops")) return true;
        }
        if (room == Bed.SUMMER) calendar.setSolarTermsDay(9 * 7);
        verify(room);
      } finally {
        calendar.setSolarTermsDay(originalDay);
      }
      bed++;
      wait = 0;
      if (bed == BEDS.length) return true;
      build(BEDS[bed]);
      return false;
    }

    private void verify(Bed room) {
      var seedling = tomato.getStateForAge(0);
      place(pos, seedling);
      int[] seeds =
          room == Bed.OUTDOOR ? new int[] {zeroSeasonRoll()} : IntStream.range(0, TRIALS).toArray();
      boolean doorway = room == Bed.CLOSED || room == Bed.OPEN_DOOR;
      boolean grows = room == Bed.CLOSED || room == Bed.SUMMER;
      int[] counts = new int[4];
      int[] lostGrowth = new int[4];
      int escapingRays = 0;
      for (int seed : seeds) {
        if (doorway) {
          place(pos, seedling);
          boolean allowed = nativeAllows(seedling, seed);
          if (room == Bed.CLOSED) {
            require(allowed, "The shut door must contain the seeded greenhouse rays: " + seed);
          } else if (!allowed) {
            escapingRays++;
          }
          verifyCropStickDecision(sticksTomato, seed, allowed, allowed, room.toString());
        }
        for (int route = 0; route < counts.length; route++) {
          boolean advanced =
              route < 2
                  ? ordinaryGrowth(seedling, seed, route == 1)
                  : cropStickGrowth(sticksTomato, seed, route == 3);
          if (advanced) counts[route]++;
          if (room == Bed.CLOSED) closedDoorGrowth[seed][route] = advanced;
          if (room == Bed.OPEN_DOOR && closedDoorGrowth[seed][route] && !advanced) {
            lostGrowth[route]++;
          }
        }
      }
      if (room == Bed.OPEN_DOOR) {
        require(escapingRays > 0, "Opening the real door must let sampled rays escape");
        LOGGER.info(
            "The open door exposes an escaping ray for {} of {} seeds. Previously growing "
                + "attempts now denied (ordinary tick, bone meal, crop-stick tick, crop-stick bone "
                + "meal): {}/{}/{}/{}",
            escapingRays,
            TRIALS,
            lostGrowth[0],
            lostGrowth[1],
            lostGrowth[2],
            lostGrowth[3]);
      }
      for (int route = 0; route < counts.length; route++) {
        if (room == Bed.OPEN_DOOR) {
          require(
              lostGrowth[route] > 0,
              room + " route " + route + " denies at least one paired closed-door growth");
        } else {
          require(
              (counts[route] > 0) == grows,
              room
                  + " route "
                  + route
                  + " grew "
                  + counts[route]
                  + " times in "
                  + seeds.length
                  + " attempts");
        }
      }
      LOGGER.info(
          "Season crop regression {} passed (ordinary tick, bone meal, crop-stick tick, crop-stick"
              + " bone meal): {}/{}/{}/{} of {}",
          room,
          counts[0],
          counts[1],
          counts[2],
          counts[3],
          seeds.length);
    }

    private void verifyAliases() {
      var farmland = Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7);
      try {
        verifyAlias(
            "minecraft:melon",
            Blocks.MELON_STEM,
            farmland,
            SolarTerm.BEGINNING_OF_SPRING,
            SolarTerm.GRAIN_IN_EAR,
            1.025F);
        verifyAlias(
            "minecraft:pumpkin",
            Blocks.PUMPKIN_STEM,
            farmland,
            SolarTerm.SUMMER_SOLSTICE,
            SolarTerm.AUTUMNAL_EQUINOX,
            1.025F);
        verifyAlias(
            "minecraft:sweet_berries",
            Blocks.SWEET_BERRY_BUSH,
            Blocks.PODZOL.defaultBlockState(),
            SolarTerm.SUMMER_SOLSTICE,
            SolarTerm.BEGINNING_OF_SPRING,
            0.64F);
        verifyTorchflowerControls();
      } finally {
        place(pos, Blocks.AIR.defaultBlockState());
        place(pos.below(), farmland);
      }
      LOGGER.info("Season crop alias regression passed");
    }

    private void verifyAlias(
        String plantId,
        Block block,
        BlockState soil,
        SolarTerm stoppedTerm,
        SolarTerm fertileTerm,
        float fertileChance) {
      var plant =
          AgriApi.getPlant(ResourceLocation.parse(plantId), level.registryAccess()).orElseThrow();
      var genome = new AgriGenome(plant);
      place(pos, Blocks.AIR.defaultBlockState());
      place(pos.below(), soil);
      verifyAliasTerm(plantId, genome, block.defaultBlockState(), stoppedTerm, 0);
      verifyAliasTerm(plantId, genome, block.defaultBlockState(), fertileTerm, fertileChance);
    }

    private void verifyAliasTerm(
        String plantId, AgriGenome genome, BlockState state, SolarTerm term, float chance) {
      var calendar = SolarHolders.getSaveData(level);
      int previousDay = calendar.getSolarTermsDay();
      var api = EclipticSeasonsApi.getInstance();
      int days = api.getLastingDaysOfEachTerm(level);
      try {
        calendar.setSolarTermsDay(term.ordinal() * days);
        require(
            api.getSolarTerm(level) == term,
            "The native provider exposes the requested current term");
        String caseName = plantId + " in " + term;
        var direct = nativeParameter(state, term);
        require(
            direct != null && direct.grow_chance() == chance && direct.fertile_chance() == chance,
            caseName + " resolves the pinned native growth and fertilizer values");

        int naturalGrowths = 0;
        int fertilizedGrowths = 0;
        int zeroSeed = zeroSeasonRoll();
        for (int trial = 0; trial <= TRIALS; trial++) {
          int seed = trial == TRIALS ? zeroSeed : trial;
          level.getRandom().setSeed(seed);
          int roll = level.getRandom().nextInt(1000);
          boolean naturalAllowed = direct.grow_chance() > 0 && direct.grow_chance() * 1000 >= roll;
          boolean fertilizerAllowed =
              direct.fertile_chance() > 0 && direct.fertile_chance() * 1000 >= roll;

          place(pos, state);
          require(
              nativeAllows(state, seed) == naturalAllowed,
              caseName
                  + " Ecliptic random-tick hook matches roll "
                  + roll
                  + " (seed "
                  + seed
                  + ")");
          ordinaryRandomTick(state, seed);
          require(
              (!level.getBlockState(pos).equals(state)) == naturalAllowed,
              caseName + " ordinary block tick matches roll " + roll + " (seed " + seed + ")");
          place(pos, state);
          level.getRandom().setSeed(seed);
          var meal = new ItemStack(Items.BONE_MEAL);
          BoneMealItem.applyBonemeal(meal, level, pos, player);
          require(
              (!level.getBlockState(pos).equals(state)) == fertilizerAllowed,
              caseName + " ordinary fertilizer matches roll " + roll + " (seed " + seed + ")");

          verifyCropStickDecision(genome, seed, naturalAllowed, fertilizerAllowed, caseName);
          if (cropStickGrowth(genome, seed, false)) naturalGrowths++;
          if (cropStickGrowth(genome, seed, true)) fertilizedGrowths++;
        }
        require(
            (naturalGrowths > 0) == (chance > 0) && (fertilizedGrowths > 0) == (chance > 0),
            caseName + " has a live allowed control for both crop-stick paths");
        LOGGER.info(
            "Season crop alias {} passed, provider={}, crop-stick tick={}, fertilizer={}",
            caseName,
            chance,
            naturalGrowths,
            fertilizedGrowths);
      } finally {
        calendar.setSolarTermsDay(previousDay);
      }
    }

    private void verifyTorchflowerControls() {
      for (SolarTerm term : SolarTerm.values()) {
        if (term == SolarTerm.NONE) continue;
        var immature = nativeParameter(Blocks.TORCHFLOWER_CROP.defaultBlockState(), term);
        var flowering = nativeParameter(Blocks.TORCHFLOWER.defaultBlockState(), term);
        require(
            immature != null
                && flowering != null
                && immature.grow_chance() == flowering.grow_chance()
                && immature.fertile_chance() == flowering.fertile_chance(),
            "Immature and mature torchflowers share native growth and fertilizer values in "
                + term);
      }
      LOGGER.info("Native torchflower crop and flower share eligibility in all 24 terms");
    }

    private GrowParameter nativeParameter(BlockState state, SolarTerm term) {
      var climate =
          CropGrowthHandler.getclimateTypeHolder(CropGrowthHandler.getCropBiome(level, pos));
      var temperate = CropGrowthHandler.getDefaultAgroClimaticZoneHolder(level);
      var controls = CropGrowthHandler.getControlMap(state.getBlock());
      require(controls != null, state.getBlock() + " has registered native crop controls");
      return CropGrowthHandler.getSeasonGrowParameter(
          state,
          CropGrowthHandler.getCropGrowControl(controls, climate),
          CropGrowthHandler.getCropGrowControl(controls, temperate),
          term,
          climate);
    }

    private boolean nativeAllows(BlockState state, int seed) {
      level.getRandom().setSeed(seed);
      return ESEventHook.canExtraCropGrow(level, pos, state, true);
    }

    private void ordinaryRandomTick(BlockState state, int seed) {
      level.getRandom().setSeed(seed);
      // Eliminate the block's own growth roll while still running Ecliptic's BlockStateBase hook.
      state.randomTick(
          level,
          pos,
          new LegacyRandomSource(0) {
            @Override
            public int nextInt(int bound) {
              return 0;
            }
          });
    }

    private int zeroSeasonRoll() {
      for (int seed = 0; seed < 20_000; seed++) {
        level.getRandom().setSeed(seed);
        if (level.getRandom().nextInt(1000) == 0) return seed;
      }
      throw new IllegalStateException("No native zero season roll in the bounded fixture range");
    }

    private boolean ordinaryGrowth(BlockState seedling, int seed, boolean fertilized) {
      place(pos, seedling);
      level.getRandom().setSeed(seed);
      if (fertilized) {
        BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, pos, player);
      } else {
        ordinaryRandomTick(seedling, seed);
      }
      var result = level.getBlockState(pos);
      return (result.is(tomato) && result.getValue(tomato.getAgeProperty()) > 0)
          || result.is(vectorwing.farmersdelight.common.registry.ModBlocks.TOMATO_CROP.get());
    }

    private void verifyCropStickDecision(
        AgriGenome genome,
        int seed,
        boolean naturalAllowed,
        boolean fertilizerAllowed,
        String context) {
      var crop = plantCropSticks(genome);
      level.getRandom().setSeed(seed);
      require(
          AgriCraftSeasonIntegration.canGrow(crop, false) == naturalAllowed,
          context + " crop-stick seasonal growth matches the native decision for seed " + seed);
      level.getRandom().setSeed(seed);
      require(
          AgriCraftSeasonIntegration.canGrow(crop, true) == fertilizerAllowed,
          context + " crop-stick seasonal fertilizer matches the native decision for seed " + seed);
    }

    private CropBlockEntity plantCropSticks(AgriGenome genome) {
      place(pos, Blocks.AIR.defaultBlockState());
      place(
          pos,
          ModBlocks.CROP
              .get()
              .defaultBlockState()
              .setValue(
                  com.agricraft.agricraft.common.block.CropBlock.CROP_STATE,
                  CropState.SINGLE_STICKS));
      if (!(level.getBlockEntity(pos) instanceof CropBlockEntity crop)) {
        throw new IllegalStateException("Native crop stick block entity exists");
      }
      crop.plantGenome(genome, null);
      return crop;
    }

    private boolean cropStickGrowth(AgriGenome genome, int seed, boolean fertilized) {
      var crop = plantCropSticks(genome);
      require(
          crop.getFertilityResponse().isFertile(),
          "AgriCraft's independent soil and light requirements pass for " + crop.getPlantId());
      int before = crop.getGrowthStage().index();
      level.getRandom().setSeed(seed);
      if (fertilized) {
        var meal = new ItemStack(Items.BONE_MEAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, meal);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(meal, level, player, InteractionHand.MAIN_HAND, hit);
      } else {
        crop.applyGrowthTick();
      }
      return crop.getGrowthStage().index() > before;
    }

    private void place(BlockPos p, BlockState state) {
      level.setBlock(p, state, FLAGS);
    }

    private void clear() {
      for (var p : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 4, 2))) {
        if (!level.getBlockState(p).isAir()) place(p, Blocks.AIR.defaultBlockState());
      }
    }

    private void close() {
      clear();
      setBiome(originalBiome);
    }
  }

  private static void require(boolean condition, String description) {
    if (!condition) throw new IllegalStateException(description);
  }
}
