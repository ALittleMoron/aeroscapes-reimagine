package dev.aeroscapes.regression;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class WorkshopConstructionRegression implements Consumer<ServerTickEvent.Post> {
  private static final int RPM = 64;
  private static final ResourceLocation COPPER_SHAFT = id("createcasing:copper_encased_shaft");
  private final ServerLevel level;
  private final BlockPos motor;
  private final BlockPos center;
  private final BlockPos relay;
  private final boolean addedTicket;
  private int ticks;
  private int phase;

  private WorkshopConstructionRegression(ServerLevel level) {
    this.level = level;
    BlockPos spawn = level.getSharedSpawnPos();
    motor =
        new BlockPos(
            (spawn.getX() & ~15) + 5, level.getMaxBuildHeight() - 12, (spawn.getZ() & ~15) + 5);
    center = motor.east();
    relay = center.east();
    var shaft = block(id("create:shaft")).setValue(BlockStateProperties.AXIS, Direction.Axis.X);
    require(
        level.getBlockState(motor).isAir()
            && level.getBlockState(center).isAir()
            && level.getBlockState(relay).isAir(),
        "Open locations for the shaft fixture");
    addedTicket = level.setChunkForced(motor.getX() >> 4, motor.getZ() >> 4, true);
    level.setBlockAndUpdate(
        motor,
        block(id("create:creative_motor")).setValue(BlockStateProperties.FACING, Direction.EAST));
    level.setBlockAndUpdate(center, shaft);
    level.setBlockAndUpdate(relay, shaft);
  }

  static void start(ServerLevel level) {
    verifyCrafts(level);
    NeoForge.EVENT_BUS.addListener(
        ServerTickEvent.Post.class, new WorkshopConstructionRegression(level));
  }

  private static void verifyCrafts(ServerLevel level) {
    checkCraft(
        level,
        dyed("dndecor:large_fan", "minecraft:red_dye"),
        8,
        "dndecor:red_large_fan",
        Set.of("dndecor:crafting/red_large_fan"));
    checkCraft(
        level,
        dyed("create:flywheel", "minecraft:black_dye"),
        8,
        "dndecor:black_flywheel",
        Set.of("dndecor:crafting/black_flywheel"));
    var girder = stack("create:metal_girder");
    var empty = ItemStack.EMPTY;
    var recipes =
        Set.of("dndecor:crafting/diagonal_girder", "dndecor:crafting/mirrored_diagonal_girder");
    checkCraft(
        level,
        CraftingInput.of(2, 2, List.of(empty, girder, girder, empty)),
        2,
        "dndecor:diagonal_girder",
        recipes);
    checkCraft(
        level,
        CraftingInput.of(2, 2, List.of(girder, empty, empty, girder)),
        2,
        "dndecor:diagonal_girder",
        recipes);
  }

  private static CraftingInput dyed(String base, String dye) {
    var part = stack(base);
    return CraftingInput.of(
        3, 3, List.of(part, part, part, part, stack(dye), part, part, part, part));
  }

  private static void checkCraft(
      ServerLevel level,
      CraftingInput input,
      int count,
      String output,
      Set<String> expectedRecipes) {
    var manager = level.getRecipeManager();
    var matches = manager.getRecipesFor(RecipeType.CRAFTING, input, level);
    var actual =
        matches.stream()
            .map(RecipeHolder::id)
            .map(ResourceLocation::toString)
            .collect(Collectors.toSet());
    require(
        actual.equals(expectedRecipes), "Loaded workbench matches for " + output + ": " + actual);
    for (var match : matches) {
      var ret = match.value().assemble(input, level.registryAccess());
      require(ret.is(stack(output).getItem()) && ret.getCount() == count, "Crafted " + output);
      require(
          match.value().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
          "No remainders from " + match.id());
    }
    var selected = manager.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
    require(expectedRecipes.contains(selected.id().toString()), "Workbench selects " + output);
  }

  @Override
  public void accept(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer()) return;
    require(++ticks < 180, "Timed out waiting for the cased shaft network, phase " + phase);
    if (ticks == 4) {
      var driver = (CreativeMotorBlockEntity) level.getBlockEntity(motor);
      require(driver != null, "Creative motor block entity exists");
      driver.generatedSpeed.setValue(RPM);
      driver.updateGeneratedRotation();
    }
    if (phase == 0 && speed(center) == RPM && speed(relay) == RPM) {
      var casing = stack("create:copper_casing");
      var player =
          new FakePlayer(
              level,
              new GameProfile(
                  UUID.fromString("6df9de95-fa18-4be0-82f9-00bd8daf59e2"), "CasingCheck"));
      player.setItemInHand(InteractionHand.MAIN_HAND, casing);
      var hit =
          new BlockHitResult(Vec3.atCenterOf(center).add(0, 0.5, 0), Direction.UP, center, false);
      require(
          level
              .getBlockState(center)
              .useItemOn(casing, level, player, InteractionHand.MAIN_HAND, hit)
              .consumesAction(),
          "Apply copper casing to the spinning shaft");
      var cased = level.getBlockState(center);
      require(
          BuiltInRegistries.BLOCK.getKey(cased.getBlock()).equals(COPPER_SHAFT)
              && cased.getValue(BlockStateProperties.AXIS) == Direction.Axis.X,
          "Create Encased variant retains the shaft axis");
      phase = 1;
    } else if (phase == 1 && speed(center) == RPM && speed(relay) == RPM) {
      level.setBlockAndUpdate(motor, Blocks.AIR.defaultBlockState());
      phase = 2;
    } else if (phase == 2 && speed(center) == 0 && speed(relay) == 0) {
      level.setBlockAndUpdate(relay, Blocks.AIR.defaultBlockState());
      level.setBlockAndUpdate(center, Blocks.AIR.defaultBlockState());
      if (addedTicket) level.setChunkForced(motor.getX() >> 4, motor.getZ() >> 4, false);
      NeoForge.EVENT_BUS.unregister(this);
      System.getLogger(WorkshopConstructionRegression.class.getName())
          .log(System.Logger.Level.INFO, "Workshop construction regression passed");
    }
  }

  private float speed(BlockPos pos) {
    return level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic
        ? Math.abs(kinetic.getSpeed())
        : Float.NaN;
  }

  private static ItemStack stack(String value) {
    return new ItemStack(BuiltInRegistries.ITEM.getOptional(id(value)).orElseThrow());
  }

  private static BlockState block(ResourceLocation value) {
    return BuiltInRegistries.BLOCK.getOptional(value).orElseThrow().defaultBlockState();
  }

  private static ResourceLocation id(String value) {
    return ResourceLocation.parse(value);
  }

  private static void require(boolean value, String message) {
    if (!value) throw new IllegalStateException(message);
  }
}
