package dev.aeroscapes.regression;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class ConstructionSupplyRegression implements Consumer<ServerTickEvent.Post> {
  private static final String GENERATOR = "createcobblestone:mechanical_generator";
  private static final List<String> MATERIALS =
      List.of(
          "minecraft:cobblestone",
          "minecraft:stone",
          "minecraft:basalt",
          "create:limestone",
          "create:scoria");

  private final ServerLevel level;
  private final ChunkPos chunk;
  private final boolean addedTicket;
  private final FakePlayer player;
  private final BlockPos machine;
  private final BlockPos shaft;
  private final BlockPos motor;
  private final BlockPos chute;
  private final BlockPos barrel;
  private final Consumer<ServerStoppingEvent> stopListener = this::stop;
  private int materialIndex;
  private int tick;
  private int quietTicks;
  private int poweredTicks;
  private int before;
  private int stoppedStored;
  private float load;
  private float rpm;
  private boolean disconnected;

  private ConstructionSupplyRegression(ServerLevel level) {
    this.level = level;
    chunk = new ChunkPos(level.getSharedSpawnPos().offset(112, 0, 64));
    machine =
        new BlockPos(
            chunk.getMinBlockX() + 8, level.getMaxBuildHeight() - 12, chunk.getMinBlockZ() + 8);
    shaft = machine.west();
    motor = shaft.west();
    chute = machine.below();
    barrel = chute.below();
    player =
        new FakePlayer(
            level,
            new GameProfile(
                UUID.fromString("edf4e5c2-d700-4702-8f28-a31b2c8ab072"), "SupplyRegression"));
    addedTicket = level.setChunkForced(chunk.x, chunk.z, true);
  }

  static void start(ServerLevel level) {
    verifyRecipe(level);
    var fixture = new ConstructionSupplyRegression(level);
    NeoForge.EVENT_BUS.addListener(fixture);
    NeoForge.EVENT_BUS.addListener(fixture.stopListener);
  }

  private static void verifyRecipe(ServerLevel level) {
    var brass = stack("create:brass_ingot");
    var input =
        CraftingInput.of(
            3,
            3,
            List.of(
                brass.copy(),
                stack("create:electron_tube"),
                brass.copy(),
                new ItemStack(Items.WATER_BUCKET),
                stack("create:mechanical_drill"),
                new ItemStack(Items.LAVA_BUCKET),
                brass.copy(),
                stack("create:brass_casing"),
                brass.copy()));
    var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
    require(
        matches.size() == 1 && matches.getFirst().id().equals(ResourceLocation.parse(GENERATOR)),
        "Expected the distinct Mechanical Generator recipe, got " + matches);
    var recipe = matches.getFirst().value();
    var output = recipe.assemble(input, level.registryAccess());
    require(
        output.is(item(GENERATOR)) && output.getCount() == 1, "Wrong generator crafting output");
    var remainders = recipe.getRemainingItems(input);
    for (int slot = 0; slot < remainders.size(); slot++) {
      var remainder = remainders.get(slot);
      require(
          slot == 3 || slot == 5
              ? remainder.is(Items.BUCKET) && remainder.getCount() == 1
              : remainder.isEmpty(),
          "Unexpected generator crafting remainder in slot " + slot + ": " + remainder);
    }
  }

  @Override
  public void accept(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer()) return;
    try {
      verifyTick();
    } catch (RuntimeException failure) {
      release();
      throw new IllegalStateException(
          "Construction supply fixture failed for "
              + MATERIALS.get(materialIndex)
              + " at tick "
              + tick,
          failure);
    }
  }

  private void verifyTick() {
    require(++tick < 800, "Mechanical Generator never powered or did not drain after disconnect");
    if (tick == 1) {
      place(barrel, Blocks.BARREL.defaultBlockState());
      place(chute, block("create:chute"));
      place(
          machine,
          block(GENERATOR).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
      place(
          motor,
          block("create:creative_motor").setValue(BlockStateProperties.FACING, Direction.EAST));
      beginMaterial();
      return;
    }
    KineticBlockEntity generator = entity(machine, KineticBlockEntity.class);
    if (disconnected) {
      verifyStopped(generator);
      return;
    }
    float speed = Math.abs(generator.getSpeed());
    if (speed == 0 || !generator.hasNetwork()) return;
    float input = Math.abs(entity(shaft, KineticBlockEntity.class).getSpeed());
    require(
        speed == input && !generator.isOverStressed(), "Generator did not follow connected shaft");
    float applied = generator.getOrCreateNetwork().getActualStressOf(generator);
    require(Math.abs(applied - 8 * speed) < 0.01f, "Generator applied wrong stress: " + applied);
    if (poweredTicks++ == 0) {
      before = total(material());
      load = applied;
      rpm = speed;
      return;
    }
    require(speed == rpm && applied == load, "Generator shaft speed or load changed during sample");
    if (poweredTicks < 21) return;
    int output = total(material()) - before;
    require(
        output == Math.round(2.5f * rpm), "Unexpected generated item count in 20 ticks: " + output);
    LogUtils.getLogger()
        .info(
            "Construction supply {}: {} items in 20 ticks at {} RPM and {} SU",
            MATERIALS.get(materialIndex),
            output,
            rpm,
            load);
    require(
        level.setBlockAndUpdate(shaft, Blocks.AIR.defaultBlockState()), "Could not remove shaft");
    disconnected = true;
  }

  private void verifyStopped(KineticBlockEntity generator) {
    require(generator.getSpeed() == 0, "Generator remained powered after shaft was disconnected");
    if (!entity(machine, Container.class).isEmpty()
        || !entity(chute, ChuteBlockEntity.class).getItem().isEmpty()) return;
    int stored = count(entity(barrel, Container.class), material());
    require(stored > 0, "Powered generator output did not reach the barrel through the chute");
    if (quietTicks++ == 0) stoppedStored = stored;
    require(stored == stoppedStored, "Generator output continued without shaft power");
    if (quietTicks < 20) return;
    LogUtils.getLogger()
        .info(
            "Construction supply {} stopped at {} stored items after disconnect",
            MATERIALS.get(materialIndex),
            stored);
    if (materialIndex + 1 == MATERIALS.size()) {
      release();
      LogUtils.getLogger().info("Construction supply regression passed");
      return;
    }
    materialIndex++;
    beginMaterial();
  }

  private void beginMaterial() {
    var material = new ItemStack(material());
    player.setItemInHand(InteractionHand.MAIN_HAND, material);
    var hit = new BlockHitResult(Vec3.atCenterOf(machine), Direction.UP, machine, false);
    var result =
        level
            .getBlockState(machine)
            .useItemOn(material, level, player, InteractionHand.MAIN_HAND, hit);
    require(
        result.consumesAction() && material.getCount() == 1,
        "Could not select the ordinary stone sample");
    place(shaft, block("create:shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
    poweredTicks = 0;
    quietTicks = 0;
    disconnected = false;
  }

  private Item material() {
    return item(MATERIALS.get(materialIndex));
  }

  private int total(Item material) {
    var moved = entity(chute, ChuteBlockEntity.class).getItem();
    return count(entity(barrel, Container.class), material)
        + count(entity(machine, Container.class), material)
        + (moved.is(material) ? moved.getCount() : 0);
  }

  private static int count(Container container, Item item) {
    int total = 0;
    for (int slot = 0; slot < container.getContainerSize(); slot++) {
      var stack = container.getItem(slot);
      if (stack.is(item)) total += stack.getCount();
    }
    return total;
  }

  private void stop(ServerStoppingEvent event) {
    if (event.getServer() == level.getServer()) release();
  }

  private void release() {
    NeoForge.EVENT_BUS.unregister(this);
    NeoForge.EVENT_BUS.unregister(stopListener);
    if (addedTicket) level.setChunkForced(chunk.x, chunk.z, false);
  }

  private void place(BlockPos pos, BlockState state) {
    require(
        level.isEmptyBlock(pos) && level.setBlockAndUpdate(pos, state),
        "Cannot place " + state + " at " + pos);
  }

  private <T> T entity(BlockPos pos, Class<T> kind) {
    var result = level.getBlockEntity(pos);
    require(kind.isInstance(result), "Missing " + kind.getSimpleName() + " at " + pos);
    return kind.cast(result);
  }

  private static BlockState block(String id) {
    return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
  }

  private static ItemStack stack(String id) {
    return new ItemStack(item(id));
  }

  private static Item item(String id) {
    var result = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    require(result != Items.AIR, "Missing item " + id);
    return result;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
