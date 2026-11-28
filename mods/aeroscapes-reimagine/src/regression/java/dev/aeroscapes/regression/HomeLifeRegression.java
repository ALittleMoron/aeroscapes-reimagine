package dev.aeroscapes.regression;

import com.agricraft.agricraft.api.AgriApi;
import com.agricraft.agricraft.api.crop.AgriCrop;
import com.agricraft.agricraft.api.crop.AgriGrowthStage;
import com.agricraft.agricraft.api.genetic.AgriGenome;
import com.agricraft.agricraft.common.block.CropBlock;
import com.agricraft.agricraft.common.block.CropState;
import com.agricraft.agricraft.common.block.CropStickVariant;
import com.agricraft.agricraft.common.registry.ModBlocks;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.races.ProfessionEffects;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = "aeroscapes_regression", value = Dist.DEDICATED_SERVER)
public final class HomeLifeRegression {
  private static final BlockPos TABLE = new BlockPos(7, 310, 8);
  private static final BlockPos GARDEN = new BlockPos(7, 310, 11);
  private static final BlockPos PATH = new BlockPos(7, 310, 14);
  private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

  private HomeLifeRegression() {}

  @SubscribeEvent
  public static void onStarted(ServerStartedEvent event) {
    if (!Boolean.getBoolean("aeroscapes.regression.homeLife")) return;
    var server = event.getServer();
    server.tell(new TickTask(server.getTickCount(), () -> verify(server.overworld())));
  }

  private static void verify(ServerLevel level) {
    level.getChunkAt(TABLE);
    try (var session =
        TestShipPlayerSession.create(
            level,
            UUID.randomUUID(),
            "HomeLifeTest",
            Vec3.atBottomCenterOf(TABLE.above(2)),
            null)) {
      plateRecipes(level);
      meals(level, session.player);
      flowers(level, session.player);
      paths(level, session.player);
    }
    LogUtils.getLogger()
        .info("Household meal display, flower clipping and path wear regression passed");
  }

  private static void plateRecipes(ServerLevel level) {
    var slab = new ItemStack(Items.OAK_SLAB);
    var empty = ItemStack.EMPTY;
    recipe(
        level,
        CraftingInput.of(2, 2, List.of(slab, slab, slab, empty)),
        "displaydelight:food_plate",
        2);
    recipe(
        level,
        CraftingInput.of(2, 2, List.of(slab, slab, empty, slab)),
        "displaydelight:food_plate",
        2);
    recipe(
        level, CraftingInput.of(2, 1, List.of(slab, slab)), "displaydelight:small_food_plate", 2);
    recipe(
        level,
        CraftingInput.of(3, 2, List.of(slab, empty, slab, empty, slab, empty)),
        "handcrafted:wood_cup",
        3);
  }

  private static void recipe(ServerLevel level, CraftingInput input, String id, int count) {
    var match =
        level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
    var result = match.value().assemble(input, level.registryAccess());
    require(
        match.id().equals(ResourceLocation.parse(id))
            && result.is(item(id))
            && result.getCount() == count,
        "Crafting retains the distinct recipe for " + id);
  }

  private static void meals(ServerLevel level, ServerPlayer player) {
    var stew = item("farmersdelight:beef_stew");
    var displayed = block("displaydelight:beef_stew");
    var position = TABLE.above();
    level.setBlockAndUpdate(TABLE, Blocks.OAK_PLANKS.defaultBlockState());
    level.removeBlock(position, false);
    require(
        level
            .getRecipeManager()
            .byKey(ResourceLocation.parse("farmersdelight:cooking/beef_stew"))
            .isPresent(),
        "Farmer's Delight keeps its native stew recipe");

    var ordinary = new ItemStack(stew);
    player.setItemInHand(HAND, ordinary.copyWithCount(2));
    player.setShiftKeyDown(true);
    try {
      rightClick(player, TABLE);
      require(level.getBlockState(position).is(displayed), "Stew can be served on the table");
      require(player.getMainHandItem().getCount() == 1, "Serving spends exactly one stew");
    } finally {
      player.setShiftKeyDown(false);
    }

    var drops =
        spawnedAt(
            level,
            position,
            () ->
                require(
                    level.destroyBlock(position, true, player),
                    "Break the served bowl to take it"));
    require(drops.size() == 1, "Taking the display spawns one drop, got " + drops);
    var retrieved = drops.getFirst();
    require(
        retrieved.getCount() == 1 && ItemStack.isSameItemSameComponents(ordinary, retrieved),
        "Taking the display returns exactly one original bowl, got " + retrieved);
    require(
        spawnedAt(
                level,
                position,
                () ->
                    require(
                        !level.destroyBlock(position, true, player),
                        "The same bowl cannot be taken twice"))
            .isEmpty(),
        "No extra item is spawned after taking the bowl");

    var food = retrieved.get(DataComponents.FOOD);
    require(food != null, "The returned stew has the original food properties");
    var hunger = player.getFoodData();
    hunger.setFoodLevel(3);
    hunger.setSaturation(0);
    var emptyBowl = retrieved.finishUsingItem(level, player);
    require(emptyBowl.is(Items.BOWL) && emptyBowl.getCount() == 1, "Eating returns one empty bowl");
    require(
        hunger.getFoodLevel() == Math.min(20, 3 + food.nutrition())
            && hunger.getSaturationLevel() == Math.min(hunger.getFoodLevel(), food.saturation()),
        "Eating the returned stew restores its native hunger and saturation");

    var prepared = ProfessionEffects.prepare(new ItemStack(stew), 3);
    require(ProfessionEffects.preparedTraits(prepared) == 3, "Set up a skilled serving");
    player.setItemInHand(HAND, prepared);
    player.setShiftKeyDown(true);
    try {
      rightClick(player, TABLE);
      require(
          level.getBlockState(position).isAir()
              && player.getMainHandItem().getCount() == 1
              && ProfessionEffects.preparedTraits(player.getMainHandItem()) == 3,
          "Serving cannot silently erase cooking talents");
    } finally {
      player.setShiftKeyDown(false);
    }
  }

  private static void flowers(ServerLevel level, ServerPlayer player) {
    BlockPos cross = GARDEN.above();
    level.setBlockAndUpdate(cross.below(), Blocks.PODZOL.defaultBlockState());
    AgriCrop pumpkin = parent(level, cross.west(), "minecraft:pumpkin");
    AgriCrop wheat = parent(level, cross.east(), "minecraft:wheat");
    var species = ResourceLocation.withDefaultNamespace("dandelion");
    require(
        AgriApi.getMutationRegistry(level.registryAccess()).orElseThrow().stream()
            .anyMatch(
                mutation ->
                    mutation.child().equals(species)
                        && mutation.parent1().toString().equals(pumpkin.getPlantId())
                        && mutation.parent2().toString().equals(wheat.getPlantId())),
        "The loaded AgriCraft recipe crosses pumpkin and wheat into dandelions");

    var engine = AgriApi.getMutationHandler().getActiveCrossBreedEngine();
    AgriCrop child = crop(level, cross, CropState.DOUBLE_STICKS);
    var random = RandomSource.create(30944);
    for (int trial = 0; trial < 256 && !species.toString().equals(child.getPlantId()); trial++) {
      if (child.hasPlant()) {
        child.removeGenome();
        child = crop(level, cross, CropState.DOUBLE_STICKS);
      }
      engine.breedSelected(child, List.of(pumpkin, wheat), random);
    }
    require(
        species.toString().equals(child.getPlantId()),
        "The native cross yielded a genetic dandelion");

    Item clipper = item("agricraft:clipper");
    player.setItemInHand(HAND, new ItemStack(clipper));
    ItemStack flower = ItemStack.EMPTY;
    for (int attempt = 0; attempt < 32 && flower.isEmpty(); attempt++) {
      mature(child);
      var drops =
          spawnedAt(
              level,
              cross,
              () ->
                  require(
                      clipper.useOn(new UseOnContext(player, HAND, top(cross))).consumesAction(),
                      "AgriCraft clippers accept a mature dandelion"));
      for (var drop : drops) {
        if (drop.is(Items.DANDELION)) flower = drop.copyWithCount(1);
      }
    }
    require(!flower.isEmpty(), "Clipping produces the ordinary decorative flower");
    var pot = cross.north();
    level.setBlockAndUpdate(pot.below(), Blocks.STONE.defaultBlockState());
    level.setBlockAndUpdate(pot, Blocks.FLOWER_POT.defaultBlockState());
    player.setItemInHand(HAND, flower);
    require(
        level.getBlockState(pot).useItemOn(flower, level, player, HAND, top(pot)).consumesAction()
            && level.getBlockState(pot).is(Blocks.POTTED_DANDELION)
            && player.getMainHandItem().isEmpty(),
        "The clipped flower can be used in an ordinary pot");
  }

  private static AgriCrop parent(ServerLevel level, BlockPos position, String species) {
    level.setBlockAndUpdate(position.below(), Blocks.FARMLAND.defaultBlockState());
    var crop = crop(level, position, CropState.SINGLE_STICKS);
    crop.plantGenome(
        new AgriGenome(AgriApi.getPlant(species, level.registryAccess()).orElseThrow()));
    mature(crop);
    return crop;
  }

  private static AgriCrop crop(ServerLevel level, BlockPos position, CropState state) {
    level.setBlockAndUpdate(
        position,
        ModBlocks.CROP
            .get()
            .defaultBlockState()
            .setValue(CropBlock.CROP_STATE, state)
            .setValue(CropBlock.STICK_VARIANT, CropStickVariant.WOODEN));
    return AgriApi.getCrop(level, position).orElseThrow();
  }

  private static void mature(AgriCrop crop) {
    int stages = crop.getPlant().getInitialGrowthStage().total();
    crop.setGrowthStage(new AgriGrowthStage(stages - 1, stages));
  }

  private static void paths(ServerLevel level, ServerPlayer player) {
    compareWear(level, player, PATH, Blocks.GRASS_BLOCK, Blocks.DIRT_PATH, Blocks.DIRT);
    compareWear(level, player, PATH.east(), Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.DIRT);
    compareWear(
        level, player, PATH.east(2), Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COBBLESTONE);
    compareWear(level, player, PATH.east(3), Blocks.OAK_PLANKS, Blocks.OAK_PLANKS, Blocks.DIRT);
  }

  private static void compareWear(
      ServerLevel level,
      ServerPlayer player,
      BlockPos path,
      Block start,
      Block expected,
      Block base) {
    level.setBlockAndUpdate(path.below(), base.defaultBlockState());
    level.setBlockAndUpdate(path, start.defaultBlockState());
    level.removeBlock(path.above(), false);
    for (int step = 0; step < 6_144; step++) {
      double offset = (step % 2 == 0) ? -0.24 : 0.24;
      double surface = start == Blocks.DIRT_PATH ? 0.9375 : 1;
      player.setPos(path.getX() + 0.5 + offset, path.getY() + surface, path.getZ() + 0.5);
      player.move(MoverType.SELF, new Vec3(-offset, -0.08, 0));
      if (start != expected && level.getBlockState(path).is(expected)) break;
    }
    require(
        level.getBlockState(path).is(expected),
        "Native footsteps leave " + expected + " above " + base);
  }

  private static void rightClick(ServerPlayer player, BlockPos position) {
    NeoForge.EVENT_BUS.post(
        new PlayerInteractEvent.RightClickBlock(player, HAND, position, top(position)));
  }

  private static BlockHitResult top(BlockPos position) {
    return new BlockHitResult(
        Vec3.atCenterOf(position).add(0, 0.5, 0), Direction.UP, position, false);
  }

  private static List<ItemStack> spawnedAt(ServerLevel level, BlockPos position, Runnable action) {
    var area = new AABB(position).inflate(0.5);
    List<ItemEntity> entities = new ArrayList<>();
    // A block chunk loaded during server startup can accept items before its entity section is
    // visible.
    Consumer<EntityJoinLevelEvent> collect =
        event -> {
          if (event.getLevel() == level
              && event.getEntity() instanceof ItemEntity item
              && area.contains(item.position())) {
            entities.add(item);
          }
        };
    NeoForge.EVENT_BUS.addListener(collect);
    try {
      action.run();
      return entities.stream()
          .filter(ItemEntity::isAddedToLevel)
          .map(item -> item.getItem().copy())
          .toList();
    } finally {
      NeoForge.EVENT_BUS.unregister(collect);
      for (var item : entities) if (item.isAddedToLevel()) item.discard();
    }
  }

  private static Item item(String id) {
    var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    require(item != Items.AIR, "Installed item " + id);
    return item;
  }

  private static Block block(String id) {
    var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    require(block != Blocks.AIR, "Installed block " + id);
    return block;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
