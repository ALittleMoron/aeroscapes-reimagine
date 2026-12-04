package dev.aeroscapes.regression;

import com.mrh0.createaddition.blocks.connector.base.AbstractConnectorBlock;
import com.mrh0.createaddition.blocks.connector.base.ConnectorMode;
import com.mrh0.createaddition.blocks.electric_motor.ElectricMotorBlockEntity;
import com.mrh0.createaddition.blocks.electric_pump.ElectricPumpBlock;
import com.mrh0.createaddition.blocks.electric_pump.ElectricPumpBlockEntity;
import com.mrh0.createaddition.blocks.servo_motor.ServoMotorBlock;
import com.mrh0.createaddition.blocks.servo_motor.ServoMotorBlockEntity;
import com.mrh0.createaddition.energy.IWireNode;
import com.mrh0.createaddition.energy.WireType;
import com.mrh0.createaddition.energy.network.WireGraph;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/** Advances real Create shafts, Crafts & Additions wires, redstone, and pipe networks. */
final class WiredWorkshopTickRegression {
  private WiredWorkshopTickRegression() {}

  static void start(ServerLevel level, String scenario) {
    BlockPos spawn = level.getSharedSpawnPos();
    BlockPos origin =
        new BlockPos(
            (spawn.getX() & ~15) + 4, level.getMaxBuildHeight() - 12, (spawn.getZ() & ~15) + 6);
    level.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
    switch (scenario) {
      case "dynamo", "alternator", "mixed" -> new ClosedLoop(level, origin, scenario).start();
      case "prepare", "reload" -> new Workshop(level, origin, scenario).start();
      default -> throw new IllegalArgumentException("Unknown wired workshop scenario " + scenario);
    }
  }

  private abstract static class Fixture implements Consumer<ServerTickEvent.Post> {
    final ServerLevel level;
    final BlockPos origin;
    final String scenario;
    int ticks;

    Fixture(ServerLevel level, BlockPos origin, String scenario) {
      this.level = level;
      this.origin = origin;
      this.scenario = scenario;
    }

    void start() {
      NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, this);
    }

    @Override
    public final void accept(ServerTickEvent.Post event) {
      if (event.getServer() == level.getServer()) {
        require(++ticks < 1200, "Wired workshop timeout (" + scenario + ")");
        tick();
      }
    }

    abstract void tick();

    BlockPos at(int x, int y, int z) {
      return origin.offset(x, y, z);
    }

    void place(BlockPos pos, BlockState state) {
      require(level.getBlockState(pos).isAir(), "Obstructed fixture position " + pos);
      require(level.setBlockAndUpdate(pos, state), "Cannot place " + state + " at " + pos);
    }

    void shaft(BlockPos pos, Direction.Axis axis) {
      place(pos, block("create:shaft").setValue(BlockStateProperties.AXIS, axis));
    }

    void connector(BlockPos pos, Direction towardsBlock, ConnectorMode mode) {
      BlockState state =
          block("createaddition:connector")
              .setValue(AbstractConnectorBlock.FACING, towardsBlock)
              .setValue(AbstractConnectorBlock.MODE, mode);
      require(state.canSurvive(level, pos), "Invalid connector support at " + pos);
      place(pos, state);
    }

    void link(BlockPos first, BlockPos second) {
      var a = IWireNode.getWireNode(level, first);
      var b = IWireNode.getWireNode(level, second);
      require(a != null && b != null, "Missing native wire nodes");
      int aSlot = a.getAvailableNode();
      int bSlot = b.getAvailableNode();
      require(aSlot >= 0 && bSlot >= 0, "Connector is full");
      var result = IWireNode.connect(level, first, aSlot, second, bSlot, WireType.COPPER);
      require(a.hasConnectionTo(second) && b.hasConnectionTo(first), "Copper wire " + result);
    }

    <T> T entity(BlockPos pos, Class<T> type) {
      BlockEntity result = level.getBlockEntity(pos);
      require(type.isInstance(result), "Expected " + type.getSimpleName() + " at " + pos);
      return type.cast(result);
    }

    int energy(BlockPos pos, Direction side) {
      var storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
      require(storage != null, "No energy capability at " + pos + " side " + side);
      return storage.getEnergyStored();
    }

    void done() {
      NeoForge.EVENT_BUS.unregister(this);
      System.out.println("Wired workshop tick regression passed: " + scenario);
    }
  }

  private record Generator(BlockPos pos, Direction output, int rpm) {}

  private static final class ClosedLoop extends Fixture {
    final List<Generator> generators = new ArrayList<>();
    final List<BlockPos> cables = new ArrayList<>();
    final BlockPos motor = at(0, 0, 0);
    // The accumulator pushes through its top and bottom faces.
    final BlockPos battery = motor.below();
    final BlockPos incoming = battery.west();
    final BlockPos external = battery.below();
    boolean disconnected;
    int fullTicks;
    int stoppedTicks;
    long firstSample;
    long returnedEnergy;

    ClosedLoop(ServerLevel level, BlockPos origin, String scenario) {
      super(level, origin, scenario);
    }

    @Override
    void start() {
      place(motor, facing("createaddition:electric_motor", Direction.EAST));
      place(battery, block("createaddition:modular_accumulator"));
      place(external, block("createaddition:creative_energy"));
      connector(incoming, Direction.EAST, ConnectorMode.Push);
      place(at(-2, -1, -2), Blocks.STONE.defaultBlockState());
      connector(at(-2, 0, -2), Direction.DOWN, ConnectorMode.None);
      cables.add(incoming);
      cables.add(at(-2, 0, -2));
      int dynamos = scenario.equals("dynamo") ? 4 : scenario.equals("mixed") ? 2 : 0;
      for (int index = 1; index <= dynamos; index++) {
        int x = index * 2;
        shaft(at(x - 1, 0, 0), Direction.Axis.X);
        place(
            at(x, 0, 0),
            block("create:gearbox").setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        addGenerator(at(x, 0, -1), Direction.NORTH, 256, "steampowered:alternator");
      }
      if (scenario.equals("alternator")) {
        shaft(at(1, 0, 0), Direction.Axis.X);
        addGenerator(at(2, 0, 0), Direction.EAST, 256, "createaddition:alternator");
      } else if (scenario.equals("mixed")) {
        place(
            at(5, 0, 0),
            block("create:cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        place(
            at(5, 1, -1),
            block("create:large_cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        shaft(at(6, 1, -1), Direction.Axis.X);
        addGenerator(at(7, 1, -1), Direction.EAST, 128, "createaddition:alternator");
      }
      super.start();
    }

    private void addGenerator(BlockPos pos, Direction output, int rpm, String id) {
      place(pos, facing(id, output));
      BlockPos endpoint = pos.relative(output);
      connector(endpoint, output.getOpposite(), ConnectorMode.Pull);
      cables.add(endpoint);
      generators.add(new Generator(pos, output, rpm));
    }

    @Override
    void tick() {
      var engine = entity(motor, ElectricMotorBlockEntity.class);
      if (ticks == 4) {
        for (int index = 1; index < cables.size(); index++) {
          link(cables.get(index - 1), cables.get(index));
        }
        require(engine.setRPM(256), "Set intended motor RPM");
        logState("links connected and motor set", engine);
      }
      if (ticks == 40 || ticks == 120 || ticks == 1199) {
        logState("sample", engine);
      }
      if (!disconnected) {
        if (ticks == 8) {
          require(level.removeBlock(external, false), "Remove external FE source after precharge");
          require(
              level.getCapability(Capabilities.EnergyStorage.BLOCK, external, Direction.UP) == null,
              "External source capability was removed");
          disconnected = true;
          logState("external source removed", engine);
          long charged = totalEnergy();
          require(
              charged >= 15_000 && charged <= 40_000,
              "Expected finite native precharge of 15000 to 40000 FE, got " + charged);
        }
        return;
      }
      boolean atFullSpeed =
          atSpeed(engine, 256)
              && generators.stream()
                  .allMatch(
                      generator ->
                          atSpeed(
                              entity(generator.pos(), KineticBlockEntity.class), generator.rpm()));
      if (atFullSpeed) {
        if (++fullTicks == 1) {
          firstSample = totalEnergy();
          logState("first full-speed tick", engine);
        }
        var wire = IWireNode.getWireNode(level, incoming).getNetwork(0);
        if (wire != null) {
          returnedEnergy += Math.min(wire.getPulled(), wire.getPushed());
        }
        if (fullTicks == 40) {
          int expectedReturn =
              scenario.equals("dynamo") ? 408 : scenario.equals("mixed") ? 384 : 360;
          require(
              returnedEnergy >= 20L * expectedReturn, "Observed generator feedback into battery");
          require(totalEnergy() < firstSample, "Closed shaft loses total stored energy");
          System.out.println(
              "Wired energy "
                  + scenario
                  + ": initial="
                  + firstSample
                  + ", final="
                  + totalEnergy()
                  + ", feedback="
                  + returnedEnergy);
        }
      }
      if (engine.getSpeed() == 0 && fullTicks >= 40) {
        if (++stoppedTicks == 30) {
          done();
        }
      } else {
        stoppedTicks = 0;
      }
    }

    private void logState(String phase, ElectricMotorBlockEntity engine) {
      var node = IWireNode.getWireNode(level, incoming);
      var wire = node == null ? null : node.getNetwork(0);
      var readings = new ArrayList<String>();
      for (var generator : generators) {
        var machine = entity(generator.pos(), KineticBlockEntity.class);
        readings.add(
            generator.pos().toShortString()
                + " "
                + kineticState(machine)
                + " FE="
                + energy(generator.pos(), generator.output()));
      }
      System.out.printf(
          "Wired %s %s tick %d: sourceRemoved=%s batteryFE=%d motorFE=%d motor=%s firstShaft=%s"
              + " generators=%s wire=%s totalFE=%d fullTicks=%d returnedFE=%d%n",
          scenario,
          phase,
          ticks,
          disconnected,
          energy(battery, Direction.UP),
          energy(motor, Direction.DOWN),
          kineticState(engine),
          kineticState(entity(at(1, 0, 0), KineticBlockEntity.class)),
          readings,
          wire == null
              ? "unavailable"
              : "pushed="
                  + wire.getPushed()
                  + ", pulled="
                  + wire.getPulled()
                  + ", buffered="
                  + wire.getBuff(),
          totalEnergy(),
          fullTicks,
          returnedEnergy);
    }

    private String kineticState(KineticBlockEntity kinetic) {
      return "rpm="
          + kinetic.getSpeed()
          + ", theoretical="
          + kinetic.getTheoreticalSpeed()
          + ", stressed="
          + kinetic.isOverStressed();
    }

    private long totalEnergy() {
      long total = energy(battery, Direction.UP) + energy(motor, Direction.DOWN);
      for (var generator : generators) {
        total += energy(generator.pos(), generator.output());
      }
      var serialized = WireGraph.get(level).save(new CompoundTag(), level.registryAccess());
      var buffers = serialized.getList("Buffers", Tag.TAG_COMPOUND);
      for (int index = 0; index < buffers.size(); index++) {
        var buffer = buffers.getCompound(index);
        total += buffer.getInt("In") + buffer.getInt("Out");
      }
      return total;
    }
  }

  private static final class Workshop extends Fixture {
    final BlockPos drive = at(0, 0, 0);
    final BlockPos alternator = at(2, 0, 0);
    final BlockPos pump = at(6, 0, 2);
    final BlockPos sourceTank = at(4, 0, 2);
    final BlockPos destinationTank = at(8, 0, 2);
    final BlockPos servo = at(8, 0, 6);
    final BlockPos comparator = at(9, 0, 6);
    final BlockPos signalContainer = at(10, 0, 6);
    final BlockPos generatorWire = at(2, 1, 0);
    final BlockPos pumpWire = at(6, 1, 2);
    int phase;
    int pausedAt;
    int pauseDestination;
    final BlockPos pumpLock = pump.north();

    Workshop(ServerLevel level, BlockPos origin, String scenario) {
      super(level, origin, scenario);
    }

    @Override
    void start() {
      if (scenario.equals("prepare")) {
        WiredWorkshopDataRegression.verify(level, at(1, 0, 5));
        place(drive, facing("create:creative_motor", Direction.EAST));
        shaft(at(1, 0, 0), Direction.Axis.X);
        place(alternator, facing("createaddition:alternator", Direction.EAST));
        connector(generatorWire, Direction.DOWN, ConnectorMode.Pull);
        place(sourceTank, block("create:fluid_tank"));
        place(destinationTank, block("create:fluid_tank"));
        pipe(at(5, 0, 2));
        pipe(at(7, 0, 2));
        place(pump, facing("createaddition:electric_pump", Direction.EAST));
        connector(pumpWire, Direction.DOWN, ConnectorMode.Push);
        place(
            servo,
            ServoMotorBlock.withOrientation(
                block("createaddition:servo_motor"), Direction.UP, Direction.EAST));
        // Move the servo's energy connector to the north face. The rotor lives above it.
        place(at(8, 1, 6), Blocks.OAK_PLANKS.defaultBlockState());
        connector(at(8, 0, 5), Direction.SOUTH, ConnectorMode.Push);
        place(comparator.below(), Blocks.STONE.defaultBlockState());
        place(signalContainer, Blocks.BARREL.defaultBlockState());
        place(
            comparator,
            Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST));
      }
      super.start();
    }

    private void pipe(BlockPos pos) {
      place(
          pos,
          block("create:fluid_pipe")
              .setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.EAST), true)
              .setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(Direction.WEST), true));
    }

    @Override
    void tick() {
      boolean reload = scenario.equals("reload");
      var bearing = entity(servo, ServoMotorBlockEntity.class);
      if (ticks == 4 && !reload) {
        var driver = entity(drive, CreativeMotorBlockEntity.class);
        driver.generatedSpeed.setValue(64);
        driver.updateGeneratedRotation();
        link(generatorWire, pumpWire);
        link(pumpWire, at(8, 0, 5));
        bearing.setMaxAngleDegrees(90);
      }
      if (ticks == 10) {
        if (reload) {
          require(bearing.getMaxAngleDegrees() == 90, "Servo limit persisted");
          require(close(bearing.getCurrentAngle(), 30), "Servo position persisted");
        }
        var source = entity(sourceTank, FluidTankBlockEntity.class).getTankInventory();
        var destination = entity(destinationTank, FluidTankBlockEntity.class).getTankInventory();
        destination.setFluid(FluidStack.EMPTY);
        source.setFluid(new FluidStack(Fluids.WATER, 1000));
        signal(8);
      }
      if (ticks == 50 && !reload) {
        bearing.triggerAssemble();
      }
      if (ticks < 70) {
        return;
      }
      switch (phase) {
        case 0 -> {
          if (close(bearing.getCurrentAngle(), 30)) {
            require(close(bearing.getTargetAngle(), 30), "Five redstone strength is 30 degrees");
            signal(18);
            ++phase;
          }
        }
        case 1 -> {
          if (close(bearing.getCurrentAngle(), 60)) {
            require(close(bearing.getTargetAngle(), 60), "Ten redstone strength is 60 degrees");
            signal(0);
            ++phase;
          }
        }
        case 2 -> {
          var destination = entity(destinationTank, FluidTankBlockEntity.class).getTankInventory();
          var source = entity(sourceTank, FluidTankBlockEntity.class).getTankInventory();
          var pumpEntity = entity(pump, ElectricPumpBlockEntity.class);
          if (close(bearing.getCurrentAngle(), 0) && destination.getFluidAmount() > 0) {
            require(close(bearing.getTargetAngle(), 0), "Zero redstone returns to neutral");
            require(
                pumpEntity.isActive() && !pumpEntity.hasSource(), "Pump moves water with no shaft");
            require(
                source.getFluidAmount() + destination.getFluidAmount() == 1000,
                "No fluid created or deleted in a closed pipe");
            place(pumpLock, Blocks.REDSTONE_BLOCK.defaultBlockState());
            destination.setFluid(FluidStack.EMPTY);
            source.setFluid(new FluidStack(Fluids.WATER, 1000));
            pausedAt = ticks;
            ++phase;
          }
        }
        case 3 -> {
          var destination = entity(destinationTank, FluidTankBlockEntity.class).getTankInventory();
          if (ticks == pausedAt + 4) {
            pauseDestination = destination.getFluidAmount();
          }
          if (ticks == pausedAt + 12) {
            var pumpEntity = entity(pump, ElectricPumpBlockEntity.class);
            require(
                level.getBlockState(pump).getValue(ElectricPumpBlock.POWERED)
                    && !pumpEntity.isActive(),
                "Redstone stops the wired pump");
            require(
                destination.getFluidAmount() == pauseDestination && pauseDestination < 1000,
                "Redstone pauses water transfer");
            require(level.removeBlock(pumpLock, false), "Clear pump redstone signal");
            ++phase;
          }
        }
        case 4 -> {
          var destination = entity(destinationTank, FluidTankBlockEntity.class).getTankInventory();
          if (destination.getFluidAmount() > pauseDestination) {
            if (reload) {
              done();
            } else {
              signal(8);
              ++phase;
            }
          }
        }
        case 5 -> {
          if (close(bearing.getCurrentAngle(), 30)) {
            done();
          }
        }
        default -> throw new IllegalStateException("Unknown workshop phase " + phase);
      }
    }

    private void signal(int filledSlots) {
      var barrel = entity(signalContainer, BarrelBlockEntity.class);
      for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
        barrel.setItem(
            slot, slot < filledSlots ? new ItemStack(Items.COBBLESTONE, 64) : ItemStack.EMPTY);
      }
      barrel.setChanged();
      level.updateNeighbourForOutputSignal(signalContainer, Blocks.BARREL);
    }
  }

  private static BlockState block(String id) {
    var location = ResourceLocation.parse(id);
    require(BuiltInRegistries.BLOCK.containsKey(location), "Missing registered block " + id);
    return BuiltInRegistries.BLOCK.get(location).defaultBlockState();
  }

  private static BlockState facing(String name, Direction direction) {
    return block(name).setValue(BlockStateProperties.FACING, direction);
  }

  private static boolean atSpeed(KineticBlockEntity block, int rpm) {
    return close(Math.abs(block.getSpeed()), rpm) && !block.isOverStressed();
  }

  private static boolean close(float actual, float target) {
    return Math.abs(actual - target) < 0.05f;
  }

  private static void require(boolean condition, String message) {
    if (!condition) {
      throw new IllegalStateException(message);
    }
  }
}
