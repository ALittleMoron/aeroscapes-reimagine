package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * Checks the installed hull properties and a native Sable collision after moving and restarting.
 */
public final class AirshipHullRegression {
  private static final String MARKER = "aeroscapes_hull_regression";
  private static final String PANE = "createframed:blue_stained_framed_glass_pane";
  private final ServerLevel level;
  private final boolean reload;
  private final BlockPos source;
  private final int platformY;
  private final List<Part> parts;
  private ServerSubLevel ship;
  private int elapsed;
  private boolean finished;

  private record Part(int x, int y, int z, BlockState state, double mass, double volume) {
    BlockPos at(BlockPos origin) {
      return origin.offset(x, y, z);
    }
  }

  private AirshipHullRegression(ServerLevel level, boolean reload) {
    this.level = level;
    this.reload = reload;
    source = new BlockPos(72, level.getMaxBuildHeight() - 8, 72);
    platformY = source.getY() - 16;
    var door = state("createframed:blue_stained_framed_glass_door");
    var layered = state("copycats:copycat_slope_layer");
    var layers = (IntegerProperty) layered.getBlock().getStateDefinition().getProperty("layers");
    require(layers != null, "Layered copycat has no layers property");
    parts =
        List.of(
            new Part(0, 1, -1, state(PANE), 0.25, 0.25),
            new Part(-2, 1, 1, state("copycats:copycat_slope"), 0.5, 0.5),
            new Part(-1, 1, 1, layered.setValue(layers, 5), 0.625, 0.625),
            new Part(0, 1, 1, state("copycats:copycat_half_panel"), 0.125, 0.125),
            new Part(1, 1, 1, state("createframed:blue_stained_framed_glass_trapdoor"), 0.25, 0.25),
            new Part(
                2,
                1,
                1,
                door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER),
                0.25,
                0.25),
            new Part(
                2,
                2,
                1,
                door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER),
                0.25,
                0.25));
  }

  public static void start(ServerLevel level, String phase) {
    require(phase.equals("prepare") || phase.equals("reload"), "Unknown hull regression phase");
    var fixture = new AirshipHullRegression(level, phase.equals("reload"));
    NeoForge.EVENT_BUS.addListener(fixture::tick);
  }

  private void tick(ServerTickEvent.Post event) {
    if (finished || event.getServer() != level.getServer()) return;
    elapsed++;
    if (!reload && elapsed == 5) prepare();
    if (reload && ship == null) {
      var matches =
          SubLevelContainer.getContainer(level).getAllSubLevels().stream()
              .filter(
                  candidate ->
                      candidate.getUserDataTag() != null
                          && candidate.getUserDataTag().getBoolean(MARKER))
              .toList();
      require(matches.size() <= 1, "Multiple copies of the hull fixture");
      if (!matches.isEmpty()) ship = matches.getFirst();
    }
    if (elapsed < 100) return;
    if (ship == null) {
      require(elapsed < 200, "Saved hull did not reload");
      return;
    }
    verify();
    if (!reload) {
      require(event.getServer().saveEverything(false, true, true), "Native hull save failed");
    }
    finished = true;
    LogUtils.getLogger().info("Airship hull regression passed: {}", reload ? "reload" : "prepare");
  }

  private void prepare() {
    level.setChunkForced(4, 4, true);
    List<BlockPos> blocks = new ArrayList<>();
    for (int x = -3; x <= 3; x++) {
      for (int z = -2; z <= 2; z++) {
        level.setBlockAndUpdate(
            new BlockPos(source.getX() + x, platformY, source.getZ() + z),
            Blocks.STONE.defaultBlockState());
        if (Math.abs(x) <= 2 && Math.abs(z) <= 1) {
          BlockPos pad = source.offset(x, 0, z);
          require(level.isEmptyBlock(pad), "Hull fixture needs empty assembly space");
          level.setBlockAndUpdate(pad, Blocks.STONE.defaultBlockState());
          blocks.add(pad);
        }
      }
    }
    for (Part part : parts) {
      BlockPos pos = part.at(source);
      require(level.isEmptyBlock(pos), "Hull fixture needs empty part position " + pos);
      // Write both door halves before sending any neighbor update.
      level.setBlock(pos, part.state(), 2);
      blocks.add(pos);
    }
    for (Part part : parts) verifyPart(part, source);
    var body =
        SubLevelAssemblyHelper.assembleBlocks(
            level,
            source,
            blocks,
            new BoundingBox3i(
                source.getX() - 2,
                source.getY(),
                source.getZ() - 1,
                source.getX() + 3,
                source.getY() + 3,
                source.getZ() + 2));
    require(body != null && !body.isRemoved(), "Native Sable assembly did not produce a hull");
    require(blocks.stream().allMatch(level::isEmptyBlock), "Source hull blocks survived assembly");
    CompoundTag data = body.getUserDataTag();
    if (data == null) data = new CompoundTag();
    data.putBoolean(MARKER, true);
    body.setUserDataTag(data);
    SubLevelContainer.getContainer(level)
        .addForceLoadTicket(body, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE);
    ship = body;
  }

  private void verify() {
    require(!ship.isRemoved(), "Native hull was removed");
    BlockPos origin = ship.getPlot().getCenterBlock();
    for (Part part : parts) verifyPart(part, origin);
    double expected = 0;
    for (int x = -2; x <= 2; x++) {
      for (int z = -1; z <= 1; z++) {
        BlockPos pos = origin.offset(x, 0, z);
        BlockState state = level.getBlockState(pos);
        require(state.is(Blocks.STONE), "A hull base block is missing at " + pos);
        expected += PhysicsBlockPropertyHelper.getMass(level, pos, state);
      }
    }
    expected += parts.stream().mapToDouble(Part::mass).sum();
    near(ship.getSelfMassTracker().getMass(), expected, 1e-6, "Assembled native hull mass");
    double bottom =
        ship.logicalPose()
            .transformPosition(new Vector3d(origin.getX(), origin.getY(), origin.getZ()))
            .y;
    near(bottom, platformY + 1.0, 0.15, "Hull did not fall onto the fixed platform");
    verifyPaneContact(parts.getFirst().at(origin), 0.5, true);
    verifyPaneContact(parts.getFirst().at(origin), 0.9, false);
  }

  private void verifyPart(Part part, BlockPos origin) {
    BlockPos pos = part.at(origin);
    BlockState actual = level.getBlockState(pos);
    require(actual.is(part.state().getBlock()), "Unexpected hull block at " + pos + ": " + actual);
    if (actual.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
      require(
          actual.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
              == part.state().getValue(BlockStateProperties.DOUBLE_BLOCK_HALF),
          "Door halves lost their state");
    }
    near(
        PhysicsBlockPropertyHelper.getMass(level, pos, actual),
        part.mass(),
        1e-6,
        "Mass of " + actual);
    near(PhysicsBlockPropertyHelper.getVolume(actual), part.volume(), 1e-6, "Volume of " + actual);
  }

  private void verifyPaneContact(BlockPos pane, double localZ, boolean expected) {
    var probe = EntityType.ARMOR_STAND.create(level);
    require(probe != null, "Could not create native pane collision probe");
    var pose = ship.logicalPose();
    var start =
        pose.transformPosition(
            new Vector3d(pane.getX() - 1, pane.getY() + 0.1, pane.getZ() + localZ));
    var motion = new Vector3d(1.55, 0, 0).rotate(pose.orientation());
    probe.setPos(start.x, start.y, start.z);
    probe.move(MoverType.SELF, new Vec3(motion.x, motion.y, motion.z));
    require(
        probe.horizontalCollision == expected,
        "Moved Framed pane collision differed at local Z=" + localZ);
  }

  private static BlockState state(String name) {
    return BuiltInRegistries.BLOCK
        .getOptional(ResourceLocation.parse(name))
        .orElseThrow()
        .defaultBlockState();
  }

  private static void near(double actual, double expected, double tolerance, String label) {
    require(Math.abs(actual - expected) < tolerance, label + ": " + actual + " != " + expected);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
