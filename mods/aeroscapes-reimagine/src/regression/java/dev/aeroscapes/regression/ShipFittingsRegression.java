package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.index.SimBlocks;
import dev.simulated_team.simulated.index.SimDataComponents;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class ShipFittingsRegression {
  private static final String ENGINE = "create_simulated_additions:ckbgi_2_engine";
  private static final String DYE_SAVED_DATA = "dev.matejhozlar.dyeableropes.DyedStrandSavedData";
  private static final String EXPECTED_STRAND = "aeroscapes:fittings_strand";
  private static final String[] MODES = {"Clockwise", "Neutral", "Counter-Clockwise"};
  private static final float[] SPEEDS = {32, 0, -32};
  private static final DyeColor[] ROPE_COLORS = {DyeColor.RED, DyeColor.BLUE};

  private final ServerLevel level;
  private final String phase;
  private final ChunkPos chunk;
  private final BlockPos engine;
  private final BlockPos firstWinch;
  private final int startTick;
  private final boolean addedTicket;
  private final Method getDyeData;
  private final Method getColor;
  private final Consumer<ServerTickEvent.Post> tickListener = this::tick;
  private final Consumer<ServerStoppingEvent> stopListener = this::stop;
  private BlockPos shaft;
  private BlockPos fan;
  private int mode;
  private int stableTicks;

  private ShipFittingsRegression(ServerLevel level, String phase)
      throws ReflectiveOperationException {
    this.level = level;
    this.phase = phase;
    chunk = new ChunkPos(level.getSharedSpawnPos().offset(64, 0, 64));
    engine =
        new BlockPos(
            chunk.getMinBlockX() + 4, level.getMaxBuildHeight() - 14, chunk.getMinBlockZ() + 4);
    firstWinch = engine.south(3);
    startTick = level.getServer().getTickCount();
    Class<?> dyeData = Class.forName(DYE_SAVED_DATA);
    getDyeData = dyeData.getMethod("get", ServerLevel.class);
    getColor = dyeData.getMethod("getColor", UUID.class);
    addedTicket = level.setChunkForced(chunk.x, chunk.z, true);
  }

  static void start(ServerLevel level, String phase) {
    require("prepare".equals(phase) || "reload".equals(phase), "Expected prepare or reload");
    try {
      var regression = new ShipFittingsRegression(level, phase);
      NeoForge.EVENT_BUS.addListener(regression.tickListener);
      NeoForge.EVENT_BUS.addListener(regression.stopListener);
    } catch (ReflectiveOperationException exception) {
      throw new IllegalStateException(
          "Pinned Dyeable Ropes saved data API is unavailable", exception);
    }
  }

  private void tick(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer()) return;
    int elapsed = event.getServer().getTickCount() - startTick;
    try {
      if (elapsed > 240) {
        throw new IllegalStateException(
            "Ship fittings " + phase + " timed out at direction index " + mode);
      }
      if ("reload".equals(phase)) {
        if (verifyRopes()) finish();
        return;
      }
      if (elapsed == 1) {
        buildFixture();
        return;
      }
      if (elapsed < 10) return;
      var generator = kinetic(engine);
      var output = kinetic(shaft);
      var load = kinetic(fan);
      if (elapsed == 10) select(generator, mode);
      float expected = SPEEDS[mode];
      if (generator.getGeneratedSpeed() != expected
          || generator.getSpeed() != expected
          || output.getSpeed() != expected
          || load.getSpeed() != expected
          || load.isOverStressed()) {
        stableTicks = 0;
        return;
      }
      if (++stableTicks < 8) return;
      LogUtils.getLogger()
          .info("Vertical I2 delivered {} RPM to its shaft and fan ({})", expected, MODES[mode]);
      stableTicks = 0;
      if (++mode < MODES.length) {
        select(generator, mode);
        return;
      }
      require(verifyRopes(), "Both dyed ropes must remain attached before saving");
      level.getServer().saveEverything(false, true, false);
      finish();
    } catch (ReflectiveOperationException | RuntimeException exception) {
      release();
      throw new IllegalStateException("Ship fittings regression failed during " + phase, exception);
    }
  }

  private void buildFixture() {
    require(level.getBlockState(engine).isAir(), "Prepare on a clean disposable fixture location");
    var anchor = engine.west();
    level.setBlockAndUpdate(anchor, Blocks.STONE.defaultBlockState());
    try (var session =
        TestShipPlayerSession.create(
            level,
            UUID.randomUUID(),
            "ShipFittings",
            Vec3.atBottomCenterOf(engine.north(2)),
            null)) {
      var player = session.player;
      player.setGameMode(GameType.SURVIVAL);
      player.setXRot(90);
      var engineItem = item(ENGINE);
      require(use(player, engineItem, anchor, Direction.EAST), "Place the I2 with its block item");
      require(engineItem.isEmpty(), "Survival placement used one engine");
      var state = level.getBlockState(engine);
      require(
          BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(ENGINE)
              && state.getValue(BlockStateProperties.FACING) == Direction.UP
              && state.getBlock() instanceof IRotate,
          "Native placement made an upward vertical I2");
      var rotation = (IRotate) state.getBlock();
      require(rotation.getRotationAxis(state) == Direction.Axis.Y, "I2 rotates on the Y axis");
      var output =
          rotation.hasShaftTowards(level, engine, state, Direction.UP)
              ? Direction.UP
              : Direction.DOWN;
      require(
          rotation.hasShaftTowards(level, engine, state, output)
              && !rotation.hasShaftTowards(level, engine, state, output.getOpposite()),
          "I2 has one native vertical output");
      shaft = engine.relative(output);
      fan = shaft.relative(output);
      var shaftState =
          BuiltInRegistries.BLOCK
              .get(ResourceLocation.parse("create:shaft"))
              .defaultBlockState()
              .setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
      var fanState =
          BuiltInRegistries.BLOCK
              .get(ResourceLocation.parse("create:encased_fan"))
              .defaultBlockState()
              .setValue(BlockStateProperties.FACING, output);
      level.setBlockAndUpdate(shaft, shaftState);
      level.setBlockAndUpdate(fan, fanState);
      require(kinetic(fan).calculateStressApplied() > 0, "Fan provides a real kinetic load");
      var coal = new ItemStack(Items.COAL);
      use(player, coal, engine, Direction.NORTH);
      var fuel = level.getCapability(Capabilities.ItemHandler.BLOCK, engine, null);
      require(
          player.getMainHandItem().isEmpty()
              && fuel != null
              && fuel.getStackInSlot(0).is(Items.COAL),
          "Native right click moved the coal into the I2 fuel slot");
      for (int i = 0; i < ROPE_COLORS.length; i++) tieRope(player, winch(i), ROPE_COLORS[i]);
    }
  }

  private void tieRope(ServerPlayer player, BlockPos winchPos, DyeColor dye) {
    var connectorPos = winchPos.east(3);
    level.setBlockAndUpdate(winchPos, SimBlocks.ROPE_WINCH.getDefaultState());
    level.setBlockAndUpdate(connectorPos, SimBlocks.ROPE_CONNECTOR.getDefaultState());
    player.setPos(Vec3.atBottomCenterOf(winchPos.east().north()));
    var rope = item("dyeable_ropes:" + dye.getName() + "_rope");
    require(
        use(player, rope, winchPos, Direction.UP)
            && winchPos.equals(rope.get(SimDataComponents.ROPE_FIRST_CONNECTION)),
        "Native item selected the first " + dye + " endpoint");
    require(
        use(player, rope, connectorPos, Direction.UP) && rope.isEmpty(),
        "Native item joined the second " + dye + " endpoint and consumed one rope");
    var winch = holder(winchPos);
    var strand = winch.getBehavior().getOwnedStrand();
    require(
        strand != null && holder(connectorPos).getBehavior().getAttachedStrand() == strand,
        "Both endpoints hold the " + dye + " strand");
    var winchEntity = (BlockEntity) winch;
    winchEntity.getPersistentData().putUUID(EXPECTED_STRAND, strand.getUUID());
    winchEntity.setChanged();
  }

  private boolean verifyRopes() throws ReflectiveOperationException {
    var manager = ServerLevelRopeManager.getOrCreate(level);
    var saved = getDyeData.invoke(null, level);
    UUID first = null;
    for (int i = 0; i < ROPE_COLORS.length; i++) {
      var winch = holder(winch(i));
      var connector = holder(winch(i).east(3));
      var marker = ((BlockEntity) winch).getPersistentData();
      require(marker.hasUUID(EXPECTED_STRAND), "Missing prepared strand marker");
      var id = marker.getUUID(EXPECTED_STRAND);
      if (first == null) first = id;
      else require(!first.equals(id), "The red and blue ropes have distinct UUIDs");
      var strand = manager.getStrand(id);
      if (strand == null
          || winch.getBehavior().getOwnedStrand() == null
          || connector.getBehavior().getAttachedStrand() == null) return false;
      require(
          winch.getBehavior().getOwnedStrand() == strand
              && connector.getBehavior().getAttachedStrand() == strand
              && id.equals(strand.getUUID()),
          "The physical rope manager, winch and connector agree on " + id);
      var color = getColor.invoke(saved, id);
      require(
          color == ROPE_COLORS[i], "Expected " + ROPE_COLORS[i] + " for " + id + ", got " + color);
    }
    return true;
  }

  private static boolean use(
      ServerPlayer player, ItemStack held, BlockPos clicked, Direction face) {
    player.setItemInHand(InteractionHand.MAIN_HAND, held);
    var hit =
        new BlockHitResult(
            Vec3.atCenterOf(clicked)
                .add(face.getStepX() * .5, face.getStepY() * .5, face.getStepZ() * .5),
            face,
            clicked,
            false);
    return player
        .gameMode
        .useItemOn(player, player.serverLevel(), held, InteractionHand.MAIN_HAND, hit)
        .consumesAction();
  }

  private static ItemStack item(String id) {
    var key = ResourceLocation.parse(id);
    require(BuiltInRegistries.ITEM.containsKey(key), "Missing pinned item " + id);
    return new ItemStack(BuiltInRegistries.ITEM.get(key));
  }

  private BlockPos winch(int i) {
    return firstWinch.south(3 * i);
  }

  private RopeStrandHolderBlockEntity holder(BlockPos pos) {
    if (level.getBlockEntity(pos) instanceof RopeStrandHolderBlockEntity holder) return holder;
    throw new IllegalStateException("Missing native rope holder at " + pos);
  }

  private KineticBlockEntity kinetic(BlockPos pos) {
    if (level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic) return kinetic;
    throw new IllegalStateException("Missing kinetic block entity at " + pos);
  }

  private static void select(KineticBlockEntity engine, int mode)
      throws ReflectiveOperationException {
    engine.getClass().getMethod("setScrollValue", int.class).invoke(engine, mode);
    Object label = engine.getClass().getMethod("getScrollValueOptionLabel").invoke(engine);
    require(MODES[mode].equals(label), "Expected scroll mode " + MODES[mode] + ", got " + label);
  }

  private void finish() {
    LogUtils.getLogger()
        .info("Ship fittings regression passed: {} (red and blue physical strands)", phase);
    release();
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == level.getServer()) release();
  }

  private void release() {
    if (addedTicket) level.setChunkForced(chunk.x, chunk.z, false);
    NeoForge.EVENT_BUS.unregister(tickListener);
    NeoForge.EVENT_BUS.unregister(stopListener);
  }

  private static void require(boolean condition, String detail) {
    if (!condition) throw new IllegalStateException(detail);
  }
}
