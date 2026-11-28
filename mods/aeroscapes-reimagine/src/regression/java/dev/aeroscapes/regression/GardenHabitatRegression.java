package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import dev.aeroscapes.atmosphere.SeasonalBirdVisits;
import dev.aeroscapes.atmosphere.SeasonalMigration;
import dev.aeroscapes.season.SeasonRules.CalendarDate;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.athisworkshop.animalhusbandry.block.ChickenNestBlock;

@EventBusSubscriber(modid = "aeroscapes_regression", value = Dist.DEDICATED_SERVER)
public final class GardenHabitatRegression {
  private static final BlockPos GARDEN = new BlockPos(6, 306, 6);
  private static final ChunkPos GARDEN_CHUNK = new ChunkPos(GARDEN);
  private static Trial active;

  private GardenHabitatRegression() {}

  @SubscribeEvent
  public static void onStarted(ServerStartedEvent event) {
    if (!Boolean.getBoolean("aeroscapes.regression.habitats")) return;
    var server = event.getServer();
    server.tell(new TickTask(server.getTickCount(), () -> start(server.overworld())));
  }

  private static void start(ServerLevel level) {
    // A synchronous block-chunk load does not make a remote fixture's entities tick.
    level.getChunkSource().addRegionTicket(TicketType.FORCED, GARDEN_CHUNK, 2, GARDEN_CHUNK);
    try {
      setup(level);
    } catch (RuntimeException failure) {
      releaseTicket(level);
      throw failure;
    }
  }

  private static void setup(ServerLevel level) {
    long previousTime = level.getDayTime();
    level.setDayTime(2_000);
    level.getChunkAt(GARDEN);
    BlockPos bath = GARDEN.north(2);
    var fullBath =
        Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3);
    level.setBlockAndUpdate(bath, fullBath);
    expect(level, bath, SeasonalBirdVisits.Station.BATH);
    level.setBlockAndUpdate(bath.above(3), Blocks.GLASS.defaultBlockState());
    require(SeasonalBirdVisits.station(level, bath).isEmpty(), "Glass roofs exclude indoor baths");
    level.removeBlock(bath.above(3), false);
    expect(level, bath, SeasonalBirdVisits.Station.BATH);
    level.setBlockAndUpdate(bath, Blocks.CAULDRON.defaultBlockState());
    require(SeasonalBirdVisits.station(level, bath).isEmpty(), "Empty cauldrons are not birdbaths");

    BlockPos house = GARDEN.east(2);
    level.setBlockAndUpdate(house.below(), Blocks.OAK_FENCE.defaultBlockState());
    var barrel = Blocks.BARREL.defaultBlockState();
    level.setBlockAndUpdate(house, barrel.setValue(BarrelBlock.FACING, Direction.NORTH));
    expect(level, house, SeasonalBirdVisits.Station.HOUSE);
    level.setBlockAndUpdate(house, barrel.setValue(BarrelBlock.FACING, Direction.UP));
    require(SeasonalBirdVisits.station(level, house).isEmpty(), "Vertical storage stays ordinary");

    var nest = block("animalhusbandry:chicken_nest");
    level.setBlockAndUpdate(GARDEN.below(), Blocks.STONE.defaultBlockState());
    var empty = nest.defaultBlockState();
    var egg = empty.setValue(ChickenNestBlock.HAS_EGG, true);
    level.setBlockAndUpdate(GARDEN, egg);
    require(SeasonalBirdVisits.station(level, GARDEN).isEmpty(), "Native egg nests are reserved");
    level.setBlockAndUpdate(GARDEN, empty);
    expect(level, GARDEN, SeasonalBirdVisits.Station.NEST);

    var remote = new BlockPos(600_000, GARDEN.getY(), 600_000);
    var chunks = level.getChunkSource();
    int remoteChunk = remote.getX() >> 4;
    require(
        chunks.getChunkNow(remoteChunk, remoteChunk) == null, "Remote fixture must be unloaded");
    require(SeasonalBirdVisits.station(level, remote).isEmpty(), "Unloaded stations are ignored");
    require(
        chunks.getChunkNow(remoteChunk, remoteChunk) == null, "A probe does not load its chunk");

    require(
        SeasonalMigration.heading(new CalendarDate(0, 7)).orElseThrow() == Direction.NORTH
            && SeasonalMigration.heading(new CalendarDate(16 * 7, 7)).orElseThrow()
                == Direction.SOUTH
            && SeasonalMigration.heading(new CalendarDate(7 * 7, 7)).isEmpty()
            && SeasonalMigration.heading(new CalendarDate(18 * 7, 7)).isEmpty(),
        "Seasonal migration derives direction from the calendar's current term");

    var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("fowlplay:sparrow"));
    var nativeEntity = type.create(level);
    require(nativeEntity instanceof Mob, "Pinned Fowl Play has a native sparrow");
    var bird = (Mob) nativeEntity;
    require(
        bird != null
            && bird instanceof SeasonalBirdVisits.NativeSleep
            && SeasonalBirdVisits.applies(bird),
        "Native sparrows are in the garden tag with the pinned pose adapter");
    var surface = empty.getCollisionShape(level, GARDEN);
    double height = surface.isEmpty() ? 0 : surface.max(Direction.Axis.Y);
    bird.setPos(GARDEN.getX() + 0.5, GARDEN.getY() + height, GARDEN.getZ() + 0.5);
    bird.setOnGround(true);
    // Keep the sparrow on the nest without freezing its initial Fowl Play avoidance activity.
    bird.getBrain().setActiveActivityIfPossible(Activity.IDLE);
    require(!bird.getBrain().isActive(Activity.AVOID), "The fixture bird starts without avoidance");
    bird.setNoAi(true);
    require(level.addFreshEntity(bird), "Add the native fixture bird");
    // Normal players within Fowl Play's 16-block flee radius would disturb the sparrow.
    BlockPos observer = GARDEN.south(24);
    level.setBlockAndUpdate(observer.below(), Blocks.STONE.defaultBlockState());
    var witness =
        TestShipPlayerSession.create(
            level, UUID.randomUUID(), "GardenObserver", Vec3.atBottomCenterOf(observer), null);
    active = new Trial(level, bird, witness, egg, previousTime);
  }

  @SubscribeEvent
  public static void tick(LevelTickEvent.Post event) {
    Trial trial = active;
    if (trial == null || event.getLevel() != trial.level) return;
    try {
      if (!trial.ready) {
        if (!trial.level.areEntitiesLoaded(GARDEN_CHUNK.toLong())
            || !trial.level.isPositionEntityTicking(GARDEN)) {
          if (++trial.waiting > 440)
            throw timeout(trial, "Garden fixture chunk never became entity-ticking");
          return;
        }
        trial.ready = true;
      }
      if (++trial.elapsed > 440) throw timeout(trial, "Native garden pose timed out");
      if (!trial.observed && trial.bird.isSleeping()) {
        ((SeasonalBirdVisits.NativeSleep) trial.bird).wakeUp();
        require(trial.bird.isSleeping(), "Native daytime wake-up does not end a valid garden rest");
        var saved = trial.bird.saveWithoutId(new CompoundTag());
        require(!saved.getBoolean("sleeping"), "Garden resting does not persist as native sleep");
        trial.observed = true;
        trial.level.setBlockAndUpdate(GARDEN, trial.egg);
      } else if (trial.observed && !trial.bird.isSleeping()) {
        require(
            trial.level.getBlockState(GARDEN) == trial.egg, "The bird leaves the native egg alone");
        LogUtils.getLogger()
            .info("Garden stations, seasonal direction and native nest pose regression passed");
        finish(trial);
      }
    } catch (RuntimeException failure) {
      finish(trial);
      throw failure;
    }
  }

  private static void finish(Trial trial) {
    active = null;
    trial.bird.discard();
    trial.level.setDayTime(trial.previousTime);
    try {
      trial.witness.close();
    } finally {
      releaseTicket(trial.level);
    }
  }

  private static void releaseTicket(ServerLevel level) {
    level.getChunkSource().removeRegionTicket(TicketType.FORCED, GARDEN_CHUNK, 2, GARDEN_CHUNK);
  }

  private static IllegalStateException timeout(Trial trial, String message) {
    var bird = trial.bird;
    var walkTarget =
        bird.getBrain()
            .getMemory(MemoryModuleType.WALK_TARGET)
            .map(target -> target.getTarget().currentBlockPosition())
            .orElse(null);
    return new IllegalStateException(
        message
            + ", firstPoseObserved="
            + trial.observed
            + ", entitiesLoaded="
            + trial.level.areEntitiesLoaded(GARDEN_CHUNK.toLong())
            + ", entityTicking="
            + trial.level.isPositionEntityTicking(GARDEN)
            + ", sparrowTicks="
            + bird.tickCount
            + ", alive="
            + bird.isAlive()
            + ", position="
            + bird.position()
            + ", grounded="
            + bird.onGround()
            + ", persistent="
            + bird.isPersistenceRequired()
            + ", nearestWitness="
            + (trial.level.getNearestPlayer(bird, 32) == trial.witness.player)
            + ", nativeWalkTarget="
            + walkTarget
            + ", dayTime="
            + trial.level.getDayTime());
  }

  private static void expect(
      ServerLevel level, BlockPos position, SeasonalBirdVisits.Station station) {
    require(
        SeasonalBirdVisits.station(level, position).orElse(null) == station,
        "Open station " + station);
  }

  private static Block block(String id) {
    Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    require(block != Blocks.AIR, "Installed block " + id);
    return block;
  }

  private static void require(boolean condition, String description) {
    if (!condition) throw new IllegalStateException(description);
  }

  private static final class Trial {
    private final ServerLevel level;
    private final Mob bird;
    private final TestShipPlayerSession witness;
    private final BlockState egg;
    private final long previousTime;
    private int waiting;
    private int elapsed;
    private boolean ready;
    private boolean observed;

    private Trial(
        ServerLevel level,
        Mob bird,
        TestShipPlayerSession witness,
        BlockState egg,
        long previousTime) {
      this.level = level;
      this.bird = bird;
      this.witness = witness;
      this.egg = egg;
      this.previousTime = previousTime;
    }
  }
}
