package dev.aeroscapes.worldgen;

import static dev.aeroscapes.worldgen.AirborneExpedition.nativeState;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.map.BalloonMap;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.map.SavedBalloon;
import dev.eriksonn.aeronautics.content.blocks.hot_air.hot_air_burner.HotAirBurnerBlockEntity;
import dev.eriksonn.aeronautics.content.blocks.hot_air.lifting_gas.LiftingGasData;
import dev.eriksonn.aeronautics.content.blocks.hot_air.lifting_gas.LiftingGasHolder;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.portable_engine.PortableEngineBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

final class StarterShipBlueprint {
  static final BlockPos DECK = new BlockPos(0, 1, -2);
  static final BlockPos GANGWAY = new BlockPos(3, 1, -2);
  static final BlockPos MOORING = new BlockPos(3, 1, -3);
  static final BlockPos MOORING_TOOLS = new BlockPos(2, 1, -3);
  static final BlockPos BONUS_CHEST = new BlockPos(-2, 1, -3);
  private static final BlockPos BURNER = new BlockPos(0, 1, 0);
  private static final BlockPos LIFT = new BlockPos(0, 1, -1);
  private static final int LIFT_SIGNAL = 8;
  private static final List<Integer> DRIVE_SIDES = List.of(-2, 2);

  private StarterShipBlueprint() {}

  static Map<BlockPos, BlockState> blocks(boolean docked) {
    Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    for (int z = -6; z <= 6; z++) {
      int width = Math.abs(z) >= 6 ? 1 : Math.abs(z) == 5 ? 2 : 3;
      for (int x = -width; x <= width; x++) {
        put(blocks, x, 0, z, Blocks.SPRUCE_PLANKS);
        if (Math.abs(x) < width) put(blocks, x, -1, z, Blocks.DARK_OAK_PLANKS);
        else if (z > -6 && z < 5 && (x != 3 || (z != -2 && z != -3)))
          put(blocks, x, 1, z, Blocks.SPRUCE_FENCE);
      }
    }
    put(blocks, 0, 1, -6, Blocks.CHAIN);
    put(blocks, 0, 2, -6, Blocks.LANTERN);
    for (int x : new int[] {-3, 3}) {
      for (int z : new int[] {-4, 2}) {
        for (int y = 1; y < 4; y++) put(blocks, x, y, z, Blocks.STRIPPED_SPRUCE_LOG);
      }
    }
    for (int z : new int[] {-4, 2})
      for (int x = -3; x <= 3; x++)
        blocks.put(
            new BlockPos(x, 4, z),
            Blocks.STRIPPED_SPRUCE_LOG
                .defaultBlockState()
                .setValue(
                    net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
    for (int y = 4; y <= 12; y++) {
      for (int x = -4; x <= 4; x++) {
        for (int z = -7; z <= 7; z++) {
          // The burner ray enters here and finds the airtight ceiling from inside.
          if (!(x == 0 && y == 4 && z == 0) && enclosed(x, y, z) && skin(x, y, z))
            blocks.put(
                new BlockPos(x, y, z),
                nativeState(
                    y == 8 || y == 9
                        ? docked ? "aeronautics:light_blue_envelope" : "aeronautics:orange_envelope"
                        : "aeronautics:white_envelope"));
        }
      }
    }
    blocks.put(BURNER, nativeState("aeronautics:adjustable_burner", "variant", "fire"));
    blocks.put(LIFT, nativeState("simulated:throttle_lever", "facing", "north", "face", "floor"));
    if (docked) {
      blocks.put(MOORING, nativeState("simulated:rope_connector", "facing", "east"));
      blocks.put(MOORING_TOOLS, Blocks.BARREL.defaultBlockState());
    } else {
      blocks.put(GANGWAY, Blocks.SPRUCE_FENCE.defaultBlockState());
      blocks.put(MOORING, Blocks.SPRUCE_FENCE.defaultBlockState());
    }
    for (int x : DRIVE_SIDES) {
      int side = Integer.signum(x);
      for (int z = 4; z <= 6; z++) {
        put(blocks, 3 * side, 0, z, Blocks.SPRUCE_SLAB);
        put(blocks, 4 * side, 0, z, Blocks.SPRUCE_SLAB);
      }
      blocks.put(engine(x), nativeState("simulated:red_portable_engine", "facing", "south"));
      blocks.put(
          new BlockPos(x, 1, 3), nativeState("create:clutch", "axis", "z", "powered", "true"));
      blocks.put(
          new BlockPos(x, 2, 3),
          nativeState("minecraft:lever", "face", "floor", "facing", "north", "powered", "true"));
      blocks.put(new BlockPos(x, 1, 4), nativeState("create:large_cogwheel", "axis", "z"));
      blocks.put(new BlockPos(3 * side, 2, 4), nativeState("create:cogwheel", "axis", "z"));
      blocks.put(new BlockPos(3 * side, 2, 5), nativeState("create:large_cogwheel", "axis", "z"));
      blocks.put(new BlockPos(4 * side, 1, 5), nativeState("create:cogwheel", "axis", "z"));
      blocks.put(
          new BlockPos(4 * side, 1, 6),
          nativeState("aeronautics:andesite_propeller", "facing", "south", "reversed", "false"));
    }
    return blocks;
  }

  static void place(ServerSubLevel ship, Map<BlockPos, BlockState> blocks) {
    var origin = ship.getPlot().getCenterBlock();
    blocks.keySet().stream()
        .map(relative -> new ChunkPos(origin.offset(relative)))
        .distinct()
        .forEach(ship.getPlot()::newEmptyChunk);
    var level = ship.getLevel();
    blocks.forEach(
        (relative, state) -> {
          if (!level.setBlock(origin.offset(relative), state, Block.UPDATE_ALL))
            throw new IllegalStateException("Cannot place starter airship block at " + relative);
        });
  }

  static void initialize(ServerSubLevel ship, boolean docked) {
    var level = ship.getLevel();
    if (docked) {
      var tools = entity(ship, MOORING_TOOLS, BarrelBlockEntity.class);
      tools.setItem(0, new ItemStack(Items.SHEARS));
    }
    for (int x : DRIVE_SIDES) {
      var engine = entity(ship, engine(x), PortableEngineBlockEntity.class);
      if (!engine.inventory.insertSlot(new ItemStack(Items.COAL_BLOCK, 2), 0, false).isEmpty())
        throw new IllegalStateException("Starter airship engine rejected its fuel");
      engine.tick();
      engine.tick();
    }
    var burner = entity(ship, BURNER, HotAirBurnerBlockEntity.class);
    var lever = entity(ship, LIFT, ThrottleLeverBlockEntity.class);
    lever.setSignal(LIFT_SIGNAL);
    burner.updateSignal();
    burner.setSignalStrength(LIFT_SIGNAL);
    burner.tick();
    burner.tickBalloonLogic();
    if (!(burner.getBalloon() instanceof ServerBalloon balloon))
      throw new IllegalStateException("Starter airship envelope failed native inflation");
    var center = balloon.getCenter();
    var world = ship.logicalPose().transformPosition(new Vector3d(center.x, center.y, center.z));
    double pressure = DimensionPhysicsData.getAirPressure(level, world);
    double strength = burner.getLiftingGasType().getLiftStrength();
    double neutral = ship.getMassTracker().getMass() / (strength * pressure);
    if (!Double.isFinite(neutral) || neutral <= 0 || neutral * 1.15 > balloon.getCapacity())
      throw new IllegalStateException("Starter airship needs a lower clear altitude");
    var amount = burner.getBehaviour(ScrollValueBehaviour.TYPE);
    amount.setValue((int) Math.ceil(neutral * 15.0 / LIFT_SIGNAL));
    balloon.loadFrom(
        new SavedBalloon(
            new BoundingBox3i(balloon.getBounds()),
            balloon.getControllerPos(),
            List.of(
                new LiftingGasHolder(
                    burner.getLiftingGasType(), new LiftingGasData(neutral, neutral, 0)))));
    balloon.tick();
    BalloonMap.MAP.get(level).markDirty();
  }

  private static boolean enclosed(int x, int y, int z) {
    double width = x / 4.35;
    double height = (y - 8) / 4.35;
    double length = z / 7.35;
    return width * width + height * height + length * length <= 1;
  }

  private static boolean skin(int x, int y, int z) {
    return !enclosed(x - 1, y, z)
        || !enclosed(x + 1, y, z)
        || !enclosed(x, y - 1, z)
        || !enclosed(x, y + 1, z)
        || !enclosed(x, y, z - 1)
        || !enclosed(x, y, z + 1);
  }

  private static BlockPos engine(int x) {
    return new BlockPos(x, 1, 2);
  }

  private static void put(Map<BlockPos, BlockState> blocks, int x, int y, int z, Block block) {
    blocks.put(new BlockPos(x, y, z), block.defaultBlockState());
  }

  private static <T extends BlockEntity> T entity(
      ServerSubLevel ship, BlockPos relative, Class<T> type) {
    var found = ship.getLevel().getBlockEntity(ship.getPlot().getCenterBlock().offset(relative));
    if (!type.isInstance(found))
      throw new IllegalStateException("Missing native starter-airship fitting at " + relative);
    return type.cast(found);
  }
}
