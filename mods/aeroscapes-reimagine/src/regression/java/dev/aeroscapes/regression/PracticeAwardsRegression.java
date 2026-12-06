package dev.aeroscapes.regression;

import com.cyberday1.neoorigins.event.PlayerLifecycleEvents;
import com.li64.tide.data.fishing.mediums.FishingMedium;
import com.li64.tide.registries.TideEntityTypes;
import com.li64.tide.registries.entities.misc.fishing.TideFishingHook;
import dev.aeroscapes.magic.MagicPractice;
import dev.aeroscapes.mixin.aquatic.TideHookAccess;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.races.AnimalLure;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import harmonised.pmmo.api.APIUtils;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.puffish.skillsmod.SkillsMod;

final class PracticeAwardsRegression {
  private PracticeAwardsRegression() {}

  static void verify(ServerLevel level) {
    var position = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 16);
    var area = new AABB(position).inflate(10);
    var existing =
        level.getEntitiesOfClass(Entity.class, area).stream()
            .map(Entity::getUUID)
            .collect(Collectors.toSet());
    try (var session =
        TestShipPlayerSession.create(
            level, UUID.randomUUID(), "PracticeAwards", Vec3.atBottomCenterOf(position), null)) {
      var player = session.player;
      ProgressionRegression.listPlayer(level, player, true);
      try {
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setNoGravity(true);
        PlayerLifecycleEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        require(
            RaceIdentity.choose(
                    player,
                    Race.HUMAN,
                    0,
                    CharacterClass.RANGER,
                    "bow_stride",
                    Profession.BUILDER,
                    "long_reach")
                && !RaceIdentity.awaitingChoice(player),
            "Finish character creation so item-use ticks run");
        potions(level, player);
        crafting(level, player, position);
        smelting(level, player, position);
        placement(level, player, position);
        harvesting(level, player, position);
        oliveHarvest(level, player, position);
        herding(level, player, position);
        fishing(level, player, position);
        damage(level, player);
      } finally {
        ProgressionRegression.listPlayer(level, player, false);
        level.getEntitiesOfClass(Entity.class, area).stream()
            .filter(entity -> entity != player && !existing.contains(entity.getUUID()))
            .forEach(Entity::discard);
      }
    }
  }

  private static void potions(ServerLevel level, ServerPlayer player) {
    long magic = MagicPractice.credit(player);
    long nativeMagic = APIUtils.getXp("magic", player);
    var stand = new SimpleContainer(5);
    var menu = new BrewingStandMenu(1, player.getInventory(), stand, new SimpleContainerData(2));
    for (Item bottle : List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION)) {
      for (var potion :
          List.of(
              Potions.SWIFTNESS,
              Potions.LONG_SWIFTNESS,
              Potions.STRONG_SWIFTNESS,
              Potions.LONG_NIGHT_VISION)) {
        var stack = PotionContents.createItemStack(bottle, potion);
        String description = stack.getDescriptionId();
        stand.setItem(0, stack.copy());
        require(take(menu.getSlot(0), player, 1).is(bottle), "Brewing result can be taken");
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        require(
            player
                .gameMode
                .useItem(player, level, stack, InteractionHand.MAIN_HAND)
                .consumesAction(),
            "Ordinary potion use succeeds for " + description);
        if (bottle == Items.POTION) {
          require(player.isUsingItem(), "Drinkable potion starts use");
          int useTicks = player.getUseItemRemainingTicks();
          for (int tick = 0; tick < useTicks && player.isUsingItem(); tick++) player.doTick();
          require(player.getMainHandItem().is(Items.GLASS_BOTTLE), "Potion finishes drinking");
        } else {
          require(player.getMainHandItem().isEmpty(), "Throwable potion leaves the hand");
        }
        require(
            APIUtils.getXp("magic", player) == nativeMagic && MagicPractice.credit(player) == magic,
            "Potion brewing, drinking and throwing award no magic practice: " + description);
      }
    }
  }

  private static void crafting(ServerLevel level, ServerPlayer player, BlockPos position) {
    long crafting = APIUtils.getXp("crafting", player);
    long cooking = APIUtils.getXp("cooking", player);
    var menu =
        new CraftingMenu(2, player.getInventory(), ContainerLevelAccess.create(level, position));
    menu.getSlot(1).set(new ItemStack(Items.OAK_LOG, 2));
    require(take(menu.getSlot(0), player, 4).is(Items.OAK_PLANKS), "Craft four planks");
    require(
        menu.getSlot(1).getItem().getCount() == 1
            && APIUtils.getXp("crafting", player) == crafting + 1,
        "One occupied plank ingredient slot yields one XP regardless of stack and output size");
    menu.clearCraftingContent();

    menu.getSlot(1).set(new ItemStack(Items.BOWL));
    menu.getSlot(2).set(new ItemStack(Items.RED_MUSHROOM));
    menu.getSlot(4).set(new ItemStack(Items.BROWN_MUSHROOM));
    require(take(menu.getSlot(0), player, 1).is(Items.MUSHROOM_STEW), "Craft a three-slot meal");
    require(
        APIUtils.getXp("cooking", player) == cooking + 3
            && APIUtils.getXp("crafting", player) == crafting + 1,
        "Food uses occupied ingredient slots and awards cooking");

    for (var pair :
        List.of(
            List.of(Items.IRON_INGOT, Items.IRON_BLOCK),
            List.of(Items.RAW_IRON, Items.RAW_IRON_BLOCK),
            List.of(Items.BONE_MEAL, Items.BONE_BLOCK))) {
      var material = pair.getFirst();
      var block = pair.getLast();
      for (int slot = 1; slot <= 9; slot++) menu.getSlot(slot).set(new ItemStack(material));
      require(take(menu.getSlot(0), player, 1).is(block), "Compress nine " + material);
      menu.getSlot(1).set(new ItemStack(block));
      require(take(menu.getSlot(0), player, 9).is(material), "Unpack " + block);
    }
    require(
        APIUtils.getXp("crafting", player) == crafting + 1
            && APIUtils.getXp("cooking", player) == cooking + 3,
        "The reversible metal-storage cycle awards no XP");
  }

  private static void smelting(ServerLevel level, ServerPlayer player, BlockPos position) {
    long smithing = APIUtils.getXp("smithing", player);
    long cooking = APIUtils.getXp("cooking", player);
    var old = level.getBlockState(position);
    try {
      level.setBlockAndUpdate(position, Blocks.FURNACE.defaultBlockState());
      require(
          level.getBlockEntity(position) instanceof net.minecraft.world.Container,
          "Native furnace inventory exists");
      var furnace = (net.minecraft.world.Container) level.getBlockEntity(position);
      var output = new FurnaceResultSlot(player, furnace, 2, 0, 0);
      output.set(new ItemStack(Items.IRON_INGOT, 5));
      require(take(output, player, 2).getCount() == 2, "Take two of five smelted ingots");
      require(
          output.getItem().getCount() == 3 && APIUtils.getXp("smithing", player) == smithing + 4,
          "Partial output take trains only the two items removed");
      require(take(output, player, 3).getCount() == 3, "Take remaining ingots");
      require(APIUtils.getXp("smithing", player) == smithing + 10, "Full take trains smithing");
      output.set(new ItemStack(Items.COOKED_BEEF, 2));
      require(take(output, player, 2).is(Items.COOKED_BEEF), "Take cooked food");
      require(
          APIUtils.getXp("cooking", player) == cooking + 4
              && APIUtils.getXp("smithing", player) == smithing + 10,
          "A furnace food result trains only cooking");
    } finally {
      level.setBlockAndUpdate(position, old);
    }
  }

  private static void placement(ServerLevel level, ServerPlayer player, BlockPos position) {
    var placed = position.west(2);
    var support = placed.below();
    var oldPlaced = level.getBlockState(placed);
    var oldSupport = level.getBlockState(support);
    long building = APIUtils.getXp("building", player);
    long mining = APIUtils.getXp("mining", player);
    try {
      level.setBlockAndUpdate(support, Blocks.STONE.defaultBlockState());
      level.setBlockAndUpdate(placed, Blocks.AIR.defaultBlockState());
      var stack = new ItemStack(Items.COBBLESTONE);
      player.setItemInHand(InteractionHand.MAIN_HAND, stack);
      var hit = new BlockHitResult(Vec3.atBottomCenterOf(placed), Direction.UP, support, false);
      require(
          player
                  .gameMode
                  .useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit)
                  .consumesAction()
              && level.getBlockState(placed).is(Blocks.COBBLESTONE)
              && APIUtils.getXp("building", player) == building + 1,
          "Personal placement completes and trains Building");
      player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
      require(player.gameMode.destroyBlock(placed), "Player can remove the placed block");
      require(APIUtils.getXp("mining", player) == mining, "Placed blocks cannot train Gathering");
    } finally {
      level.setBlockAndUpdate(placed, oldPlaced);
      level.setBlockAndUpdate(support, oldSupport);
    }
  }

  private static void harvesting(ServerLevel level, ServerPlayer player, BlockPos position) {
    var crop = position.east(2);
    var below = crop.below();
    var oldCrop = level.getBlockState(crop);
    var oldSoil = level.getBlockState(below);
    long farming = APIUtils.getXp("farming", player);
    try {
      level.setBlockAndUpdate(below, Blocks.FARMLAND.defaultBlockState());
      level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState());
      require(player.gameMode.destroyBlock(crop), "Player can remove immature wheat");
      require(APIUtils.getXp("farming", player) == farming, "Immature wheat awards no XP");
      level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
      require(player.gameMode.destroyBlock(crop), "Player can harvest ripe wheat");
      require(
          APIUtils.getXp("farming", player) == farming + 3, "Only mature harvest trains farming");
    } finally {
      level.setBlockAndUpdate(crop, oldCrop);
      level.setBlockAndUpdate(below, oldSoil);
    }
  }

  private static void oliveHarvest(ServerLevel level, ServerPlayer player, BlockPos position) {
    var branchPos = position.north(2);
    var prior = level.getBlockState(branchPos);
    var branch = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("natures_spirit:olive_branch"));
    var olive = BuiltInRegistries.ITEM.get(ResourceLocation.parse("natures_spirit:olives"));
    var fruitArea = new AABB(branchPos).inflate(1);
    var hit = new BlockHitResult(Vec3.atCenterOf(branchPos), Direction.UP, branchPos, false);
    long farming = APIUtils.getXp("farming", player);
    try {
      player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      for (int age = 0; age <= 3; age++) {
        var unpicked = branch.defaultBlockState().setValue(BlockStateProperties.AGE_3, age);
        level.setBlockAndUpdate(branchPos, unpicked);
        var result =
            player.gameMode.useItemOn(
                player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        require(result.consumesAction() == (age >= 2), "Only fruit-bearing branches can be picked");
        if (age >= 2) {
          farming += 3;
          require(
              level.getBlockState(branchPos).is(branch)
                  && level.getBlockState(branchPos).getValue(BlockStateProperties.AGE_3) == 0
                  && level.getEntitiesOfClass(ItemEntity.class, fruitArea).stream()
                      .anyMatch(item -> item.getItem().is(olive)),
              "Successful olive picking produces olives and keeps the reset branch");
          player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        }
        require(
            APIUtils.getXp("farming", player) == farming,
            "A fruit-bearing olive harvest trains Farming once, including age " + age);
      }
      player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
      require(player.gameMode.destroyBlock(branchPos), "Shears can collect the branch itself");
      require(
          APIUtils.getXp("farming", player) == farming, "Removing the branch is not picking fruit");
    } finally {
      level.setBlockAndUpdate(branchPos, prior);
    }
  }

  private static void herding(ServerLevel level, ServerPlayer player, BlockPos position) {
    var track = position.offset(20, 0, 28);
    var blocks = new LinkedHashMap<BlockPos, BlockState>();
    var clock = (ServerLevelData) level.getLevelData();
    long initialTime = clock.getGameTime();
    for (var cursor : BlockPos.betweenClosed(track.offset(-7, -1, -5), track.offset(42, 2, 5))) {
      var pos = cursor.immutable();
      blocks.put(pos, level.getBlockState(pos));
      level.setBlockAndUpdate(
          pos, (pos.getY() < track.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState());
    }
    var start = Vec3.atBottomCenterOf(track);
    var morelCow =
        BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("fungidelight:morel_cow"));
    try {
      herdingPass(
          level,
          player,
          clock,
          start,
          Items.WHEAT,
          true,
          List.of(EntityType.COW, EntityType.SHEEP, morelCow));
      herdingPass(level, player, clock, start, Items.CARROT, false, List.of(EntityType.PIG));
      herdingPass(
          level, player, clock, start, Items.WHEAT_SEEDS, false, List.of(EntityType.CHICKEN));
      herdingPass(level, player, clock, start, Items.WHEAT, false, List.of(EntityType.GOAT));
      blockedHerd(level, player, clock, start);
      magicalHerd(level, player, clock, start);
    } finally {
      clock.setGameTime(initialTime);
      blocks.forEach(level::setBlockAndUpdate);
      player.setPos(Vec3.atBottomCenterOf(position));
      player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }
  }

  private static void herdingPass(
      ServerLevel level,
      ServerPlayer player,
      ServerLevelData clock,
      Vec3 start,
      Item food,
      boolean offHand,
      List<? extends EntityType<?>> types) {
    var animals = new ArrayList<Animal>();
    try {
      player.setPos(start);
      player.setItemInHand(
          InteractionHand.MAIN_HAND, offHand ? ItemStack.EMPTY : new ItemStack(food));
      player.setItemInHand(
          InteractionHand.OFF_HAND, offHand ? new ItemStack(food) : ItemStack.EMPTY);
      for (int index = 0; index < types.size(); index++) {
        var animal = types.get(index).create(level);
        if (!(animal instanceof Animal follower))
          throw new AssertionError("Missing livestock fixture: " + types.get(index));
        follower.setPos(start.add(-4, 0, index * 2 - types.size() + 1));
        follower.setOnGround(true);
        require(
            level.addFreshEntity(follower), "Register native herding fixture " + types.get(index));
        animals.add(follower);
      }
      long farming = APIUtils.getXp("farming", player);
      for (int tick = 0; tick < 30; tick++) herdingTick(level, clock, animals);
      require(
          APIUtils.getXp("farming", player) == farming, "Standing with food gives no herding XP");
      for (int tick = 1; tick <= 250; tick++) {
        player.setPos(start.add(0.15 * tick, 0, 0));
        herdingTick(level, clock, animals);
      }
      for (var animal : animals)
        require(
            animal.getX() > start.x + 20, "Fixture follows its native food: " + animal.getType());
      long earned = APIUtils.getXp("farming", player) - farming;
      require(
          earned >= 1 && earned <= 3,
          "One Farming award stream follows real travel for the group " + types + ": " + earned);
    } finally {
      animals.forEach(Entity::discard);
    }
  }

  private static void blockedHerd(
      ServerLevel level, ServerPlayer player, ServerLevelData clock, Vec3 start) {
    var fenceOrigin = BlockPos.containing(start).west(3);
    var blocks = new LinkedHashMap<BlockPos, BlockState>();
    for (var cursor :
        BlockPos.betweenClosed(fenceOrigin.offset(-2, 0, -1), fenceOrigin.offset(2, 1, 1))) {
      if (cursor.getZ() == fenceOrigin.getZ() && Math.abs(cursor.getX() - fenceOrigin.getX()) < 2)
        continue;
      var pos = cursor.immutable();
      blocks.put(pos, level.getBlockState(pos));
      level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
    }
    var cow = java.util.Objects.requireNonNull(EntityType.COW.create(level));
    try {
      cow.setPos(Vec3.atBottomCenterOf(fenceOrigin));
      cow.setOnGround(true);
      require(level.addFreshEntity(cow), "Register blocked cow fixture");
      player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT));
      long farming = APIUtils.getXp("farming", player);
      for (int tick = 0; tick < 220; tick++) {
        player.setPos(start.add(4 + Math.sin(tick / 11.0) * 2, 0, 0));
        herdingTick(level, clock, List.of(cow));
      }
      require(
          APIUtils.getXp("farming", player) == farming,
          "Walking with food past a blocked animal gives no herding XP");
    } finally {
      cow.discard();
      blocks.forEach(level::setBlockAndUpdate);
    }
  }

  private static void magicalHerd(
      ServerLevel level, ServerPlayer player, ServerLevelData clock, Vec3 start) {
    var cow = java.util.Objects.requireNonNull(EntityType.COW.create(level));
    boolean active = false;
    try {
      cow.setPos(start.add(-4, 0, 0));
      cow.setOnGround(true);
      require(level.addFreshEntity(cow), "Register the magic-lure cow");
      player.setPos(start);
      player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
      APIUtils.setLevel("farming", player, 20);
      ProgressionBridge.sync(player);
      SkillsMod.getInstance()
          .tryUnlockSkill(player, ProfessionDiscipline.FARMING.category(), "animal_lure", false);
      active = AnimalLure.activate(player);
      require(active, "The separate magical lure is ready");
      long farming = APIUtils.getXp("farming", player);
      for (int tick = 0; tick < 40 && cow.getX() < start.x - 3; tick++) {
        herdingTick(level, clock, List.of(cow));
      }
      require(
          cow.getX() >= start.x - 3
              && cow.goalSelector.getAvailableGoals().stream()
                  .anyMatch(
                      goal ->
                          goal.isRunning()
                              && goal.getGoal() instanceof TemptGoal
                              && goal.getGoal().getClass() != TemptGoal.class),
          "The cow starts following the magical lure at rest");
      double initialCowX = cow.getX();
      for (int tick = 0; tick < 400 && cow.getX() - initialCowX < 20; tick++) {
        if (player.getX() - cow.getX() < 6) {
          player.setPos(player.position().add(0.1, 0, 0));
        }
        herdingTick(level, clock, List.of(cow));
      }
      require(
          cow.getX() - initialCowX >= 20 && AnimalLure.FOLLOWING.equals(AnimalLure.reason(player)),
          "The magical lure led the cow along the track. Cow advance="
              + (cow.getX() - initialCowX)
              + ", separation="
              + cow.distanceTo(player)
              + ", lure="
              + AnimalLure.reason(player));
      require(
          APIUtils.getXp("farming", player) == farming, "Magical lure gives no manual herding XP");
    } finally {
      if (active) AnimalLure.activate(player);
      cow.discard();
    }
  }

  private static void herdingTick(ServerLevel level, ServerLevelData clock, List<Animal> animals) {
    clock.setGameTime(clock.getGameTime() + 1);
    for (var animal : animals) level.tickNonPassenger(animal);
    NeoForge.EVENT_BUS.post(new LevelTickEvent.Post(() -> true, level));
  }

  private static void fishing(ServerLevel level, ServerPlayer player, BlockPos position) {
    long farming = APIUtils.getXp("farming", player);
    var rod = new ItemStack(Items.FISHING_ROD);
    player.setItemInHand(InteractionHand.MAIN_HAND, rod);
    var empty = new TideFishingHook(TideEntityTypes.FISHING_BOBBER, player, level, 0, 0, 1, rod);
    try {
      require(empty.retrieve(rod, level, player) == 0, "Empty cast winds in without a catch");
      require(APIUtils.getXp("farming", player) == farming, "An empty cast awards no XP");
    } finally {
      empty.discard();
    }
    var hook = new TideFishingHook(TideEntityTypes.FISHING_BOBBER, player, level, 0, 0, 1, rod);
    try {
      hook.setPos(Vec3.atCenterOf(position.south(2)));
      var access = (TideHookAccess) hook;
      access.aeroscapes$catchType(TideFishingHook.CatchType.FISH);
      access.aeroscapes$hookedItems(List.of(new ItemStack(Items.COD)));
      access.aeroscapes$medium(FishingMedium.WATER);
      access.aeroscapes$nibble(20);
      require(hook.retrieve(rod, level, player) == 1, "Native Tide retrieval completes a catch");
      require(
          !level
                  .getEntitiesOfClass(
                      ItemEntity.class,
                      new AABB(position).inflate(5),
                      item -> item.getItem().is(Items.COD))
                  .isEmpty()
              && APIUtils.getXp("farming", player) == farming + 6,
          "The landed catch trains farming once");
    } finally {
      hook.discard();
    }
  }

  private static void damage(ServerLevel level, ServerPlayer player) {
    long combat = APIUtils.getXp("combat", player);
    long archery = APIUtils.getXp("archery", player);
    long cappedRangerAward = 12 * 90 / 100;
    var meleeTarget = EntityType.RAVAGER.create(level);
    var magicTarget = EntityType.RAVAGER.create(level);
    require(meleeTarget != null && magicTarget != null, "Damage targets exist");
    require(
        meleeTarget.hurt(level.damageSources().playerAttack(player), 40)
            && meleeTarget.getHealth() <= meleeTarget.getMaxHealth() - 12,
        "Physical hit delivers at least twelve damage");
    require(
        APIUtils.getXp("combat", player) == combat + cappedRangerAward,
        "Melee practice is capped at twelve before applying the Ranger combat penalty");
    var spell =
        new DamageSource(level.registryAccess().holderOrThrow(ISSDamageTypes.FIRE_MAGIC), player);
    require(magicTarget.hurt(spell, 20), "Player-attributed spell hits its target");
    require(
        APIUtils.getXp("combat", player) == combat + cappedRangerAward
            && APIUtils.getXp("archery", player) == archery,
        "Magic damage awards neither physical practice");
  }

  private static ItemStack take(Slot slot, ServerPlayer player, int count) {
    var result = slot.remove(count);
    require(!result.isEmpty(), "Native result slot has an output");
    slot.onTake(player, result);
    return result;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
