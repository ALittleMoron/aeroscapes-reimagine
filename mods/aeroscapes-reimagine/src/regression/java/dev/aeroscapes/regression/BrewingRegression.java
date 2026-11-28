package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.fluids.potion.PotionMixingRecipes;
import dev.aeroscapes.brewing.BrewingRecipes;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import harmonised.pmmo.api.APIUtils;
import harmonised.pmmo.storage.Experience.XpLevel;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.puffish.skillsmod.SkillsMod;

final class BrewingRegression {
  private static final ResourceLocation CREDIT =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "brewing_regression");

  private BrewingRegression() {}

  static void verify(ServerLevel level) {
    BlockPos pos = level.getSharedSpawnPos().above(32);
    var location = Vec3.atBottomCenterOf(pos.east());
    try (var a = TestShipPlayerSession.create(level, UUID.randomUUID(), "Brewer", location, null);
        var b =
            TestShipPlayerSession.create(level, UUID.randomUUID(), "BottleTaker", location, null)) {
      var brewer = a.player;
      var extractor = b.player;
      ProgressionRegression.listPlayer(level, brewer, true);
      ProgressionRegression.listPlayer(level, extractor, true);
      try {
        require(
            RaceIdentity.choose(
                brewer,
                Race.HUMAN,
                0,
                CharacterClass.WARRIOR,
                CharacterClass.WARRIOR.starters().getFirst(),
                Profession.BREWER,
                "brewing_manual_practice"),
            "Start as a Brewer with the manual practice talent");
        level.setBlockAndUpdate(pos, Blocks.BREWING_STAND.defaultBlockState());
        var stand = (BrewingStandBlockEntity) level.getBlockEntity(pos);
        require(stand != null, "Placed the native brewing stand");
        exercise(level, stand, brewer, extractor);
      } finally {
        level.removeBlock(pos, false);
        ProgressionRegression.listPlayer(level, extractor, false);
        ProgressionRegression.listPlayer(level, brewer, false);
      }
    }
    verifyCreate(level);
    LogUtils.getLogger().info("Brewing regression passed");
  }

  private static void exercise(
      ServerLevel level,
      BrewingStandBlockEntity stand,
      ServerPlayer brewer,
      ServerPlayer extractor) {
    stand.setItem(0, potion(Potions.AWKWARD));
    stand.setItem(1, potion(Potions.AWKWARD));
    stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
    long before = totalBrewingXp(brewer);
    placeIngredient(brewer, stand, Items.MAGMA_CREAM);
    cycle(level, stand);
    require(
        hasPotion(stand.getItem(0), Potions.FIRE_RESISTANCE)
            && hasPotion(stand.getItem(1), Potions.FIRE_RESISTANCE)
            && stand.getItem(3).isEmpty()
            && stand.getItem(4).isEmpty(),
        "Ordinary manual brewing consumed one Magma Cream and used Blaze Powder fuel");
    long ordinaryAward = totalBrewingXp(brewer) - before;
    require(
        ordinaryAward == 168,
        "One 120-XP batch plus two additive 20% bonuses, awarded " + ordinaryAward);
    long extractorBefore = totalBrewingXp(extractor);
    var extractorMenu = open(extractor, stand);
    extractorMenu.clicked(0, 0, ClickType.PICKUP, extractor);
    require(
        hasPotion(extractorMenu.getCarried(), Potions.FIRE_RESISTANCE)
            && stand.getItem(0).isEmpty()
            && totalBrewingXp(extractor) == extractorBefore
            && totalBrewingXp(brewer) - before == 168,
        "Another player can take a finished potion without receiving or duplicating credit");
    extractor.doCloseContainer();

    placeIngredient(brewer, stand, Items.REDSTONE);
    cycle(level, stand);
    require(
        hasPotion(stand.getItem(1), Potions.FIRE_RESISTANCE)
            && stand.getItem(3).is(Items.REDSTONE)
            && totalBrewingXp(brewer) - before == 168,
        "A brewer without mastery keeps their input and gains no credit for a denied result");
    var tree = ProfessionDiscipline.BREWING.category();
    SkillsMod.getInstance().setPoints(brewer, tree, CREDIT, 1, true);
    SkillsMod.getInstance().tryUnlockSkill(brewer, tree, "brewing_mastery_1", false);
    cycle(level, stand);
    require(
        hasPotion(stand.getItem(1), Potions.LONG_FIRE_RESISTANCE) && stand.getItem(3).isEmpty(),
        "Recipe Mastery I unlocks the normal long Fire Resistance recipe");

    long brewed = totalBrewingXp(brewer);
    require(brewed - before == 336, "Mastery batch also awards once, total " + (brewed - before));
    stand.setItem(0, potion(Potions.AWKWARD));
    stand.setItem(1, ItemStack.EMPTY);
    stand.setItem(3, new ItemStack(Items.MAGMA_CREAM));
    cycle(level, stand);
    require(
        hasPotion(stand.getItem(0), Potions.FIRE_RESISTANCE) && totalBrewingXp(brewer) == brewed,
        "Actorless basic brewing still works without personal practice");
    stand.setItem(3, new ItemStack(Items.REDSTONE));
    cycle(level, stand);
    require(
        hasPotion(stand.getItem(0), Potions.FIRE_RESISTANCE)
            && stand.getItem(3).is(Items.REDSTONE)
            && totalBrewingXp(brewer) == brewed,
        "Actorless extended brewing cannot inherit an earlier player's talent claim");
  }

  private static BrewingStandMenu open(ServerPlayer actor, BrewingStandBlockEntity stand) {
    actor.openMenu(stand);
    require(actor.containerMenu instanceof BrewingStandMenu, "Opened the native stand menu");
    return (BrewingStandMenu) actor.containerMenu;
  }

  private static void placeIngredient(
      ServerPlayer actor, BrewingStandBlockEntity stand, Item item) {
    var menu = open(actor, stand);
    menu.setCarried(new ItemStack(item));
    menu.clicked(3, 0, ClickType.PICKUP, actor);
    require(
        stand.getItem(3).is(item) && menu.getCarried().isEmpty(), "Inserted a manual ingredient");
    actor.doCloseContainer();
  }

  private static void cycle(ServerLevel level, BrewingStandBlockEntity stand) {
    var pos = stand.getBlockPos();
    for (int tick = 0; tick < 401; tick++)
      BrewingStandBlockEntity.serverTick(level, pos, level.getBlockState(pos), stand);
  }

  private static void verifyCreate(ServerLevel level) {
    var outputs =
        PotionMixingRecipes.createRecipes(level).stream()
            .flatMap(holder -> holder.value().getFluidResults().stream())
            .map(fluid -> fluid.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY))
            .toList();
    require(
        outputs.stream().anyMatch(contents -> contents.is(Potions.FIRE_RESISTANCE))
            && outputs.stream().noneMatch(contents -> BrewingRecipes.mastery(contents) > 0),
        "Create imports ordinary potion routes without importing advanced results");
  }

  private static ItemStack potion(Holder<Potion> potion) {
    return PotionContents.createItemStack(Items.POTION, potion);
  }

  private static boolean hasPotion(ItemStack item, Holder<Potion> potion) {
    return item.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(potion);
  }

  static long totalBrewingXp(ServerPlayer player) {
    long total = APIUtils.getXp("brewing", player);
    for (long level = APIUtils.getLevel("brewing", player); level > 0; level--)
      total += XpLevel.getXpForNextLevel(level - 1);
    return total;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
