package dev.aeroscapes.regression;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

final class PortWatercraftRegression implements Consumer<ServerTickEvent.Post> {
  private static final String HOSE = "vsfluidlink:";
  private static final String FLOATERS = "sablefloaters:";
  private static final String CHAIN = HOSE + "chain_connector";

  private enum Phase {
    UNLINKED,
    LINKED,
    DISCONNECTED
  }

  private final ServerLevel level;
  private final ChunkPos chunk;
  private final BlockPos shore;
  private final FakePlayer player;
  private final boolean addedChunkTicket;
  private final Consumer<ServerStoppingEvent> stopListener = this::stop;
  private final List<ServerSubLevel> bodies = new ArrayList<>();
  private ServerSubLevel wet;
  private ServerSubLevel dry;
  private BlockPos dockEnd;
  private BlockPos onboardShaft;
  private Phase phase = Phase.UNLINKED;
  private int ticks;
  private int stable;
  private float linkedRpm;
  private double wetLift;

  private PortWatercraftRegression(ServerLevel level) {
    this.level = level;
    chunk = new ChunkPos(level.getSharedSpawnPos().offset(96, 0, 80));
    shore =
        new BlockPos(
            chunk.getMinBlockX() + 5, level.getMaxBuildHeight() - 14, chunk.getMinBlockZ() + 4);
    player =
        new FakePlayer(
            level,
            new GameProfile(
                UUID.fromString("08874278-1712-4d89-95c1-b6a0f9be33e9"), "PortRegression"));
    addedChunkTicket = level.setChunkForced(chunk.x, chunk.z, true);
  }

  static void start(ServerLevel level) {
    verifyRecipes(level);
    var fixture = new PortWatercraftRegression(level);
    NeoForge.EVENT_BUS.addListener(fixture);
    NeoForge.EVENT_BUS.addListener(fixture.stopListener);
  }

  static void verifyRecipes(ServerLevel level) {
    checkCraft(
        level,
        FLOATERS + "wooden_floater",
        FLOATERS + "wooden_floater",
        8,
        Map.of(
            'f', "minecraft:stick",
            'w', "minecraft:oak_slab",
            's', "minecraft:string",
            'b', "minecraft:barrel"),
        "fws",
        "wbw",
        "swf");
    checkCraft(
        level,
        FLOATERS + "reinforces_wooden_floater",
        FLOATERS + "reinforced_wooden_floater",
        4,
        Map.of(
            'f', FLOATERS + "wooden_floater",
            's', "minecraft:stick",
            'n', "minecraft:iron_nugget"),
        "nfn",
        "fsf",
        "nfn");
    checkCraft(
        level,
        FLOATERS + "wooden_floater_bundle",
        FLOATERS + "wooden_floater_bundle",
        1,
        Map.of('f', FLOATERS + "reinforced_wooden_floater", 's', "minecraft:string"),
        "sfs",
        "f f",
        "sfs");
    checkCraft(
        level,
        "subelevators:zinc_elevator_pulley",
        "subelevators:zinc_elevator_pulley",
        1,
        Map.of(
            'z', "create:zinc_ingot",
            'a', "create:andesite_casing",
            'c', "minecraft:dried_kelp_block",
            'i', "create:iron_sheet"),
        "zaz",
        " c ",
        " i ");
    checkConnector(
        level,
        "hose_connector",
        Map.of(
            'b', "create:brass_casing",
            'p', "create:hose_pulley",
            'c', "create:chute",
            's', "create:brass_sheet"),
        "scs",
        "bpb",
        "sbs");
    checkConnector(
        level,
        "item_hose_connector",
        Map.of(
            'f', "create:encased_fan",
            'h', HOSE + "hose_connector",
            's', "create:shaft",
            'b', "create:brass_casing"),
        "fff",
        "shs",
        "bbb");
    checkConnector(
        level,
        "electric_wire_connector",
        Map.of('g', "create:golden_sheet", 'h', HOSE + "hose_connector"),
        "ggg",
        "ghg",
        "ggg");
    checkConnector(
        level,
        "chain_connector",
        Map.of('b', "create:brass_casing", 'c', "minecraft:chain", 's', "create:shaft"),
        "bcb",
        "csc",
        "bcb");
    checkMagnet(level, "hose_connector", "magnet_hose_connector");
    checkMagnet(level, "item_hose_connector", "item_magnet_hose_connector");
    checkMagnet(level, "electric_wire_connector", "electric_magnet_wire_connector");
    checkMagnet(level, "chain_connector", "magnet_chain_connector");
    LogUtils.getLogger().info("Port and watercraft recipes regression passed");
  }

  private static void checkMagnet(ServerLevel level, String base, String output) {
    checkConnector(
        level,
        output,
        Map.of(
            'c', "create:copper_sheet",
            'h', HOSE + base,
            'r', "minecraft:redstone",
            'a', "create:andesite_alloy"),
        "cac",
        "rhr",
        "cac");
  }

  private static void checkConnector(
      ServerLevel level, String output, Map<Character, String> ingredients, String... rows) {
    checkCraft(level, HOSE + "crafting/" + output, HOSE + output, 1, ingredients, rows);
  }

  private static void checkCraft(
      ServerLevel level,
      String recipe,
      String output,
      int count,
      Map<Character, String> ingredients,
      String... rows) {
    var slots = new ArrayList<ItemStack>();
    for (String row : rows) {
      for (char slot : row.toCharArray()) {
        slots.add(slot == ' ' ? ItemStack.EMPTY : stack(ingredients.get(slot)));
      }
    }
    var input = CraftingInput.of(rows[0].length(), rows.length, slots);
    var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
    require(
        matches.size() == 1 && matches.getFirst().id().equals(ResourceLocation.parse(recipe)),
        "Expected one loaded recipe "
            + recipe
            + ", got "
            + matches.stream().map(match -> match.id().toString()).toList());
    var loaded = matches.getFirst().value();
    var result = loaded.assemble(input, level.registryAccess());
    require(
        ItemStack.isSameItem(result, stack(output)) && result.getCount() == count,
        "Unexpected crafting output for " + recipe + ": " + result);
    require(
        loaded.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
        "Unexpected crafting remainder for " + recipe);
  }

  @Override
  public void accept(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer()) return;
    try {
      verifyTick();
    } catch (RuntimeException error) {
      release();
      throw new IllegalStateException(
          "Port and watercraft fixture failed at " + phase + " tick " + ticks, error);
    }
  }

  private void verifyTick() {
    ticks++;
    if (ticks == 1) {
      placeShoreAndDock();
      placeBuoyancyControls();
      return;
    }
    observeBuoyancy();
    float source = rpm(shore);
    float output = rpm(onboardShaft);
    boolean linked = isLinked(shore) && isLinked(dockEnd);
    if (ticks == 20 || ticks % 40 == 0) {
      LogUtils.getLogger()
          .info(
              "Port fixture {} tick {}: shore={} onboard={} linked={} wetImpulse={}",
              phase,
              ticks,
              source,
              output,
              linked,
              wetLift);
    }
    require(ticks <= 180, "Timed out waiting for native shaft transfer or buoyancy");
    switch (phase) {
      case UNLINKED -> {
        if (ticks < 12 || source == 0) return;
        require(output == 0 && !linked, "Detached ship shaft must start at rest");
        click(shore);
        click(dockEnd);
        require(isLinked(shore) && isLinked(dockEnd), "Manual link was not created at the berth");
        phase = Phase.LINKED;
      }
      case LINKED -> {
        require(linked, "Manual link failed to stay connected while both chunks are loaded");
        if (source == 0 || Math.abs(source) != Math.abs(output)) {
          stable = 0;
          return;
        }
        if (++stable < 20) return;
        linkedRpm = output;
        click(dockEnd);
        require(
            !isLinked(shore) && !isLinked(dockEnd), "Manual disconnect did not clear both ends");
        phase = Phase.DISCONNECTED;
        stable = 0;
      }
      case DISCONNECTED -> {
        if (linked || output != 0 || source == 0 || wetLift == 0) {
          stable = 0;
          return;
        }
        if (++stable < 20) return;
        LogUtils.getLogger()
            .info(
                "Port and watercraft regression passed: shore={}, linked onboard={}, detached"
                    + " onboard={}, wet floater impulse={}, dry floater impulse=0",
                source,
                linkedRpm,
                output,
                wetLift);
        release();
      }
    }
  }

  private void placeShoreAndDock() {
    var shoreConnector = state(CHAIN).setValue(BlockStateProperties.FACING, Direction.SOUTH);
    var shipConnector = state(CHAIN).setValue(BlockStateProperties.FACING, Direction.NORTH);
    require(
        ((IRotate) shoreConnector.getBlock()).getRotationAxis(shoreConnector) == Direction.Axis.X
            && ((IRotate) shipConnector.getBlock()).getRotationAxis(shipConnector)
                == Direction.Axis.X,
        "Shore and ship connectors require an east/west shaft with these facings");
    place(shore, shoreConnector);
    place(
        shore.west(), state("create:shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
    place(
        shore.west(2),
        state("create:creative_motor").setValue(BlockStateProperties.FACING, Direction.EAST));
    BlockPos besideShore = shore.south(5);
    var deck = List.of(besideShore.below(), besideShore.east().below());
    for (var block : deck) {
      place(block.below(), Blocks.STONE.defaultBlockState());
      place(block, Blocks.OAK_PLANKS.defaultBlockState());
    }
    place(besideShore, shipConnector);
    place(
        besideShore.east(),
        state("create:shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
    var ship =
        assemble(
            besideShore, List.of(besideShore, besideShore.east(), deck.getFirst(), deck.getLast()));
    dockEnd = ship.getPlot().getCenterBlock();
    onboardShaft = dockEnd.east();
    require(
        !shore.equals(dockEnd)
            && level.getBlockState(dockEnd).is(shipConnector.getBlock())
            && level.getBlockState(onboardShaft).is(state("create:shaft").getBlock()),
        "Cross-sublevel fixture needs the actual relocated connector and its onboard shaft");
  }

  private void placeBuoyancyControls() {
    BlockPos wetSource = shore.offset(6, 0, -1);
    wet = makeFloaterBody(wetSource);
    dry = makeFloaterBody(shore.offset(6, 0, 8));
    for (int x = -2; x <= 2; x++) {
      for (int z = -2; z <= 2; z++) {
        for (int y = -3; y <= 1; y++) {
          level.setBlock(wetSource.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
        }
      }
    }
  }

  private ServerSubLevel makeFloaterBody(BlockPos source) {
    place(source, state(FLOATERS + "wooden_floater_bundle"));
    place(source.above(), Blocks.BARREL.defaultBlockState());
    place(source.above(2), Blocks.STONE.defaultBlockState());
    place(source.above(3), Blocks.STONE.defaultBlockState());
    var body = assemble(source, List.of(source, source.above(), source.above(2), source.above(3)));
    body.enableIndividualQueuedForcesTracking(true);
    return body;
  }

  private void observeBuoyancy() {
    if (ticks > 35) return;
    require(
        !wet.isRemoved() && !dry.isRemoved(), "One buoyancy control disappeared during the check");
    require(liftImpulse(dry) == 0, "Dry floater must not produce lift");
    wetLift = Math.max(wetLift, liftImpulse(wet));
    if (ticks == 35) require(wetLift > 0, "Submerged floater did not supply an upward impulse");
  }

  private static double liftImpulse(ServerSubLevel body) {
    ForceGroup lift = ForceGroups.LIFT.get();
    var groups = body.getQueuedForceGroups();
    if (groups == null) return 0;
    var forces = groups.get(lift);
    if (forces == null) return 0;
    return forces.getRecordedPointForces().stream()
        .mapToDouble(
            point -> body.logicalPose().orientation().transform(point.force(), new Vector3d()).y())
        .sum();
  }

  private ServerSubLevel assemble(BlockPos origin, List<BlockPos> blocks) {
    int x = origin.getX();
    int y = origin.getY();
    int z = origin.getZ();
    var body =
        SubLevelAssemblyHelper.assembleBlocks(
            level, origin, blocks, new BoundingBox3i(x, y - 1, z, x + 2, y + 4, z + 1));
    require(
        body != null && !body.isRemoved() && blocks.stream().allMatch(level::isEmptyBlock),
        "Native Sable assembly did not relocate blocks from " + origin);
    var container = SubLevelContainer.getContainer(level);
    require(
        container != null
            && container.addForceLoadTicket(
                body, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE),
        "Could not hold a Sable loading ticket for " + origin);
    bodies.add(body);
    return body;
  }

  private void click(BlockPos position) {
    InteractionResult result =
        level
            .getBlockState(position)
            .useWithoutItem(
                level,
                player,
                new BlockHitResult(Vec3.atCenterOf(position), Direction.UP, position, false));
    require(
        result.consumesAction(), "Chain connector did not handle empty-hand use at " + position);
  }

  private boolean isLinked(BlockPos position) {
    var state = level.getBlockState(position);
    var linked = state.getBlock().getStateDefinition().getProperty("linked");
    if (linked instanceof BooleanProperty flag) return state.getValue(flag);
    throw new IllegalStateException("Expected native Chain Connector at " + position);
  }

  private float rpm(BlockPos position) {
    if (level.getBlockEntity(position) instanceof KineticBlockEntity kinetics) {
      return kinetics.getSpeed();
    }
    throw new IllegalStateException("Missing Create kinetics at " + position);
  }

  private void place(BlockPos position, BlockState state) {
    require(
        level.isEmptyBlock(position) && level.setBlockAndUpdate(position, state),
        "Cannot place " + state + " at " + position);
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == level.getServer()) release();
  }

  private void release() {
    NeoForge.EVENT_BUS.unregister(this);
    NeoForge.EVENT_BUS.unregister(stopListener);
    var container = SubLevelContainer.getContainer(level);
    if (container != null) {
      for (var body : bodies) {
        body.enableIndividualQueuedForcesTracking(false);
        container.removeForceLoadTicket(
            body, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE);
      }
    }
    bodies.clear();
    if (addedChunkTicket) level.setChunkForced(chunk.x, chunk.z, false);
  }

  private static BlockState state(String id) {
    return BuiltInRegistries.BLOCK
        .getOptional(ResourceLocation.parse(id))
        .orElseThrow()
        .defaultBlockState();
  }

  private static ItemStack stack(String id) {
    return new ItemStack(
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow());
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
