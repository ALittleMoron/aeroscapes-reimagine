package dev.aeroscapes.regression;

import cc.cassian.cauldrons.blocks.entity.CauldronBlockEntity;
import cc.cassian.cauldrons.core.CauldronContents;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.puffish.skillsmod.SkillsMod;
import nezerx.aspectalchemy.block.AspectCauldronBlock;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;

final class BrewingProviderRegression {
  private static final ResourceLocation GRANT =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "brewing_provider_regression");

  private BrewingProviderRegression() {}

  static void verify(ServerLevel level) {
    boolean toil = ModList.get().isLoaded("toil_and_trouble");
    boolean aspects = ModList.get().isLoaded("aspectalchemy");
    require(toil || aspects, "Install at least one optional Brewing provider");
    BlockPos position = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 6);
    var foot = Vec3.atBottomCenterOf(position.east());
    try (var a =
            TestShipPlayerSession.create(level, UUID.randomUUID(), "CauldronBrewer", foot, null);
        var b =
            TestShipPlayerSession.create(level, UUID.randomUUID(), "CauldronGuest", foot, null)) {
      var brewer = a.player;
      var guest = b.player;
      ProgressionRegression.listPlayer(level, brewer, true);
      ProgressionRegression.listPlayer(level, guest, true);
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
            "Chose the manual Brewing starter");
        if (toil) Toil.verify(level, position, brewer, guest);
        if (aspects) Aspect.verify(level, position.north(2), brewer, guest);
        verifyIronCauldron(level, position.south(2), guest);
      } finally {
        ProgressionRegression.listPlayer(level, guest, false);
        ProgressionRegression.listPlayer(level, brewer, false);
      }
    }
    LogUtils.getLogger().info("Brewing provider regression passed");
  }

  private static void verifyIronCauldron(ServerLevel level, BlockPos pos, ServerPlayer actor) {
    var ironCauldron =
        BuiltInRegistries.BLOCK.get(ResourceLocation.parse("irons_spellbooks:alchemist_cauldron"));
    require(ironCauldron != Blocks.AIR, "Iron's specialty cauldron is registered");
    long before = xp(actor);
    try {
      level.setBlockAndUpdate(pos, ironCauldron.defaultBlockState());
      use(level, pos, actor, Items.WATER_BUCKET);
      require(
          level.getBlockState(pos).is(ironCauldron) && xp(actor) == before,
          "The ordinary water interaction retains Iron's native block and has no Brewing award");
    } finally {
      level.removeBlock(pos, false);
    }
  }

  private static void unlock(ServerPlayer actor, String node) {
    var skills = SkillsMod.getInstance();
    var category = ProfessionDiscipline.BREWING.category();
    skills.setPoints(actor, category, GRANT, 3, true);
    skills.tryUnlockSkill(actor, category, node, false);
    require(
        skills.getSkillState(actor, category, node).orElseThrow()
            == net.puffish.skillsmod.api.Skill.State.UNLOCKED,
        "Learned " + node + " through the provider tree");
  }

  private static ItemStack use(ServerLevel level, BlockPos pos, ServerPlayer actor, Item item) {
    actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    level
        .getBlockState(pos)
        .useItemOn(actor.getMainHandItem(), level, actor, InteractionHand.MAIN_HAND, hit);
    return actor.getMainHandItem();
  }

  private static long xp(ServerPlayer actor) {
    return BrewingRegression.totalBrewingXp(actor);
  }

  private static void require(boolean condition, String reason) {
    if (!condition) throw new IllegalStateException(reason);
  }

  private static final class Toil {
    static void verify(ServerLevel level, BlockPos pos, ServerPlayer brewer, ServerPlayer guest) {
      try {
        level.setBlockAndUpdate(
            pos, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        long before = xp(brewer);
        require(use(level, pos, brewer, Items.NETHER_WART).isEmpty(), "Used one Nether Wart");
        var cauldron = (CauldronBlockEntity) level.getBlockEntity(pos);
        require(cauldron != null, "Vanilla cauldron became a native potion cauldron");
        cycle(level, cauldron);
        require(
            cauldron.getContents().is(Potions.AWKWARD) && xp(brewer) == before,
            "Base solution uses its native recipe without granting effect practice");
        require(use(level, pos, brewer, Items.MAGMA_CREAM).isEmpty(), "Used one Magma Cream");
        cycle(level, cauldron);
        require(
            cauldron.getContents().is(Potions.FIRE_RESISTANCE) && xp(brewer) - before == 168,
            "Native ordinary brew applied Fire Resistance and credited the batch once");
        long guestBefore = xp(guest);
        var bottled = use(level, pos, guest, Items.GLASS_BOTTLE);
        require(
            bottled
                    .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                    .is(Potions.FIRE_RESISTANCE)
                && xp(guest) == guestBefore
                && xp(brewer) - before == 168,
            "A different player bottles the finished brew without a second award");

        require(use(level, pos, brewer, Items.REDSTONE).isEmpty(), "Inserted one Redstone Dust");
        cycle(level, cauldron);
        require(
            cauldron.getContents().is(Potions.FIRE_RESISTANCE)
                && cauldron.getItems().stream().anyMatch(item -> item.is(Items.REDSTONE))
                && xp(brewer) - before == 168,
            "Denied advanced cauldron brewing preserves inputs and gives no practice");
        unlock(brewer, "brewing_mastery_1");
        cycle(level, cauldron);
        require(
            cauldron.getContents().is(Potions.LONG_FIRE_RESISTANCE) && xp(brewer) - before == 336,
            "Mastery releases the manually prepared native long recipe");

        cauldron.clearContent();
        cauldron.setContentsAndUpdate(3, new CauldronContents(Potions.FIRE_RESISTANCE));
        var drop =
            new ItemEntity(
                level,
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                new ItemStack(Items.REDSTONE));
        drop.tickCount = 11;
        level.getBlockState(pos).entityInside(level, pos, drop);
        cycle(level, cauldron);
        require(
            cauldron.getContents().is(Potions.FIRE_RESISTANCE) && xp(brewer) - before == 336,
            "A dropped advanced reagent cannot inherit a prior paid actor");
      } finally {
        level.removeBlock(pos, false);
      }
    }

    private static void cycle(ServerLevel level, CauldronBlockEntity cauldron) {
      var pos = cauldron.getBlockPos();
      for (int tick = 0; tick < 124; tick++)
        CauldronBlockEntity.tick(level, pos, level.getBlockState(pos), cauldron);
    }
  }

  private static final class Aspect {
    static void verify(ServerLevel level, BlockPos pos, ServerPlayer brewer, ServerPlayer guest) {
      var clock = (ServerLevelData) level.getLevelData();
      long previousTime = level.getGameTime();
      clock.setGameTime((previousTime / 20 + 1) * 20);
      try {
        var cauldron = setup(level, pos);
        require(
            use(level, pos, brewer, Items.FEATHER).is(Items.FEATHER)
                && cauldron.getIngredientCount() == 0,
            "An unlearned player keeps the attempted aspect ingredient");
        var drop =
            new ItemEntity(
                level,
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                new ItemStack(Items.FEATHER));
        require(level.addFreshEntity(drop), "Registered an actual dropped ingredient");
        try {
          tick(level, cauldron);
          require(
              drop.isAlive()
                  && drop.getItem().getCount() == 1
                  && cauldron.getIngredientCount() == 0,
              "An actorless ingredient remains in the world");
        } finally {
          drop.discard();
        }

        unlock(brewer, "brewing_mastery_1");
        unlock(brewer, "brewing_experiments");
        mix(level, pos, brewer);
        var data = cauldron.saveWithFullMetadata(level.registryAccess());
        var restored =
            BlockEntity.loadStatic(pos, level.getBlockState(pos), data, level.registryAccess());
        require(restored instanceof AspectCauldronBlockEntity, "Reloaded real aspect block entity");
        level.setBlockEntity(restored);

        long before = xp(brewer);
        long guestBefore = xp(guest);
        ItemStack bottled = use(level, pos, guest, Items.GLASS_BOTTLE);
        require(
            hasSpeed(bottled) && xp(brewer) - before == 168 && xp(guest) == guestBefore,
            "Another player bottles Speed after claim reload and credits only the preparer");
        require(
            hasSpeed(use(level, pos, guest, Items.ARROW)) && xp(brewer) - before == 168,
            "Manual tipped arrows from the same experimental batch give no duplicate award");

        setup(level, pos);
        mix(level, pos, brewer);
        guest.setPos(pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5);
        level.getBlockState(pos).entityInside(level, pos, guest);
        require(
            guest.hasEffect(MobEffects.MOVEMENT_SPEED) && xp(brewer) - before == 336,
            "Direct vapors actually apply an effect and credit the new batch");
        clock.setGameTime(level.getGameTime() + 20);
        level.getBlockState(pos).entityInside(level, pos, guest);
        require(xp(brewer) - before == 336, "Repeated exposure gives no duplicate award");
      } finally {
        level.removeBlock(pos, false);
        level.removeBlock(pos.below(), false);
        clock.setGameTime(previousTime);
      }
    }

    private static AspectCauldronBlockEntity setup(ServerLevel level, BlockPos pos) {
      level.removeBlock(pos, false);
      var block =
          BuiltInRegistries.BLOCK.get(ResourceLocation.parse("aspectalchemy:aspect_cauldron"));
      require(block instanceof AspectCauldronBlock, "Exact aspect cauldron is registered");
      level.setBlockAndUpdate(pos.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
      level.setBlockAndUpdate(
          pos, block.defaultBlockState().setValue(AspectCauldronBlock.LEVEL, 3));
      var cauldron = (AspectCauldronBlockEntity) level.getBlockEntity(pos);
      require(cauldron != null, "Installed native block entity");
      for (int count = 0; count < 201; count++) tick(level, cauldron);
      require(cauldron.isBoiling(), "Native ticker boiled the liquid");
      return cauldron;
    }

    private static void tick(ServerLevel level, AspectCauldronBlockEntity cauldron) {
      var pos = cauldron.getBlockPos();
      AspectCauldronBlockEntity.tick(level, pos, level.getBlockState(pos), cauldron);
    }

    private static void mix(ServerLevel level, BlockPos pos, ServerPlayer brewer) {
      require(
          use(level, pos, brewer, Items.FEATHER).isEmpty()
              && use(level, pos, brewer, Items.SUGAR).isEmpty(),
          "Exact provider consumed the authorized manual recipe ingredients");
    }

    private static boolean hasSpeed(ItemStack output) {
      var contents = output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
      for (var effect : contents.getAllEffects())
        if (effect.is(MobEffects.MOVEMENT_SPEED)) return true;
      return false;
    }
  }
}
