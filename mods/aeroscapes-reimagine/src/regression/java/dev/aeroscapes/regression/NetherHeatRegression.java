package dev.aeroscapes.regression;

import com.cyberday1.neoorigins.attachment.OriginAttachments;
import com.cyberday1.neoorigins.event.PlayerLifecycleEvents;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;
import sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil;
import sfiomn.legendarysurvivaloverhaul.common.blockentities.AbstractThermalBlockEntity;
import sfiomn.legendarysurvivaloverhaul.registry.AttributeRegistry;
import sfiomn.legendarysurvivaloverhaul.registry.MobEffectRegistry;
import sfiomn.legendarysurvivaloverhaul.util.AttachmentUtil;

final class NetherHeatRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final String LSO = "legendarysurvivaloverhaul:";
  private static final int SHORT_VISIT = 2 * 60 * 20;
  private static final int EXTENDED_VISIT = 6 * 60 * 20;
  private static final float EPSILON = 0.01f;

  private record Exposure(float target, float body, float waterReserve, int heatStrokeAt) {}

  private NetherHeatRegression() {}

  static void verify(ServerLevel nether) {
    var home = nether.getServer().overworld();
    var water = purifyWater(home);
    var juice = makeJuice(nether, water);
    var outpost = new BlockPos(8, 70, 8);
    prepareOutpost(nether, outpost);
    try (var scout =
            TestShipPlayerSession.create(
                nether, UUID.randomUUID(), "NetherScout", Vec3.atBottomCenterOf(outpost), null);
        var partner =
            TestShipPlayerSession.create(
                nether,
                UUID.randomUUID(),
                "CampPartner",
                Vec3.atBottomCenterOf(outpost.south()),
                null);
        var homeControl =
            TestShipPlayerSession.create(
                home,
                UUID.randomUUID(),
                "HomeControl",
                Vec3.atBottomCenterOf(home.getSharedSpawnPos()),
                null)) {
      var player = scout.player;
      equipIron(player);
      var rest = exposure(player, false, false);
      var sprint = exposure(player, true, false);
      var combat = exposure(player, false, true);
      require(sprint.target() > rest.target(), "Sprinting raises thermal load away from lava");
      require(
          combat.waterReserve() < rest.waterReserve(),
          "Fighting consumes extra water away from lava");
      require(
          sprint.waterReserve() < rest.waterReserve(),
          "Running consumes extra water away from lava");

      var lava = outpost.north(2);
      nether.setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
      var hotRest = exposure(player, false, false);
      var hotSprint = exposure(player, true, false);
      var hotCombat = exposure(player, false, true);
      require(hotRest.target() > rest.target(), "Nearby lava warms a resting player");
      require(hotSprint.target() >= hotRest.target(), "Running near lava does not cool the player");
      require(hotCombat.target() > combat.target(), "Nearby lava warms a fighting player");
      require(
          hotCombat.waterReserve() < hotRest.waterReserve(),
          "Fighting consumes extra water near lava");
      require(
          hotSprint.heatStrokeAt() != 0, "A long unprotected stay near lava causes heat stroke");

      nether.setBlockAndUpdate(lava, Blocks.AIR.defaultBlockState());
      reset(player);
      applyTicks(player, SHORT_VISIT);
      require(
          !player.hasEffect(MobEffectRegistry.HEAT_STROKE),
          "Water and ordinary gear permit brief scouting away from lava");
      int beforeWater = AttachmentUtil.getThirstAttachment(player).getHydrationLevel();
      AttachmentUtil.getThirstAttachment(player).setHydrationLevel(Math.min(beforeWater, 13));
      drink(player, water.copy());
      require(
          AttachmentUtil.getThirstAttachment(player).getHydrationLevel()
              > Math.min(beforeWater, 13),
          "Carried purified water restores hydration");
      var retreat = homeControl.player;
      reset(retreat);
      AttachmentUtil.getTempAttachment(retreat)
          .setTemperatureLevel(AttachmentUtil.getTempAttachment(player).getTemperatureLevel());
      applyTicks(retreat, SHORT_VISIT);
      require(
          AttachmentUtil.getTempAttachment(retreat).getTemperatureLevel()
              < AttachmentUtil.getTempAttachment(player).getTemperatureLevel(),
          "At the Overworld approach the player recovers from the Nether load");

      nether.setBlockAndUpdate(lava, Blocks.LAVA.defaultBlockState());
      verifyMobile(player, juice);
      nether.setBlockAndUpdate(lava, Blocks.AIR.defaultBlockState());
      verifyCamp(player, partner.player, outpost.east(2));
      verifyFire(player);
      LOGGER.info(
          "Nether heat exposures at {}: rest={}, sprint={}, combat={}, lava rest={}, lava sprint={}, lava combat={}",
          nether.getBiome(outpost).unwrapKey().orElseThrow().location(),
          rest,
          sprint,
          combat,
          hotRest,
          hotSprint,
          hotCombat);
    }
    LOGGER.info("Nether heat regression passed");
  }

  private static void prepareOutpost(ServerLevel level, BlockPos origin) {
    for (var cell : BlockPos.betweenClosed(origin.offset(-6, -2, -6), origin.offset(6, 3, 6))) {
      boolean boundary =
          Math.abs(cell.getX() - origin.getX()) == 6 || Math.abs(cell.getZ() - origin.getZ()) == 6;
      var block =
          boundary || cell.getY() < origin.getY() || cell.getY() == origin.getY() + 3
              ? Blocks.NETHERRACK
              : Blocks.AIR;
      level.setBlockAndUpdate(cell, block.defaultBlockState());
    }
    for (var side : List.of(origin.north(3), origin.north(2).west(), origin.north(2).east())) {
      level.setBlockAndUpdate(side, Blocks.NETHERRACK.defaultBlockState());
    }
  }

  private static ItemStack purifyWater(ServerLevel level) {
    var input = new SingleRecipeInput(PotionContents.createItemStack(Items.POTION, Potions.WATER));
    var recipe =
        level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level).orElseThrow();
    var result = recipe.value().assemble(input, level.registryAccess());
    require(
        result.is(item(LSO + "purified_water_bottle")),
        "Smelting a water bottle yields purified water");
    return result;
  }

  private static ItemStack makeJuice(ServerLevel level, ItemStack water) {
    var melon = item("luminous_nether:pale_melon_slice");
    var input =
        CraftingInput.of(
            2, 2, List.of(water, new ItemStack(melon), new ItemStack(melon), new ItemStack(melon)));
    var recipe =
        level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
    require(
        recipe.id().equals(ResourceLocation.parse("aeroscapes_reimagine:nether/pale_melon_juice")),
        "The pale melon and water match the pack recipe without a collision");
    var result = recipe.value().assemble(input, level.registryAccess());
    require(
        result.is(item(LSO + "melon_juice")) && result.getCount() == 1,
        "One local cooling drink is crafted");
    require(
        recipe.value().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
        "The bottle becomes the drink container");
    return result;
  }

  private static Exposure exposure(ServerPlayer player, boolean sprint, boolean fight) {
    reset(player);
    player.setSprinting(sprint);
    var temp = AttachmentUtil.getTempAttachment(player);
    var thirst = AttachmentUtil.getThirstAttachment(player);
    var target = EntityType.HUSK.create(player.serverLevel());
    require(target != null, "Combat target exists");
    target.setPos(player.getX() + 2, player.getY(), player.getZ());
    target.setInvulnerable(true);
    int stroke = 0;
    var origin = player.position();
    float checkpointReserve = 0;
    for (int tick = 1; tick <= EXTENDED_VISIT; tick++) {
      if (sprint && tick % 10 == 0) {
        var run = origin.add(tick % 20 == 0 ? 1.25 : -1.25, 0, 0);
        player.setPos(run.x, run.y, run.z);
      }
      if (fight && tick % 20 == 0) player.attack(target);
      step(player);
      if (stroke == 0 && player.hasEffect(MobEffectRegistry.HEAT_STROKE)) stroke = tick;
      if (tick == SHORT_VISIT)
        checkpointReserve =
            thirst.getHydrationLevel()
                + thirst.getSaturationLevel()
                - thirst.getThirstExhaustion() / 4;
    }
    player.setPos(origin.x, origin.y, origin.z);
    target.discard();
    var outcome =
        new Exposure(
            temp.getTargetTemperatureLevel(),
            temp.getTemperatureLevel(),
            checkpointReserve,
            stroke);
    LOGGER.info("Nether heat measured with sprint={}, fight={}: {}", sprint, fight, outcome);
    return outcome;
  }

  private static void verifyMobile(ServerPlayer player, ItemStack juice) {
    reset(player);
    var plain = TemperatureUtil.getPlayerTargetTemperature(player);
    equip(player, EquipmentSlot.HEAD, LSO + "desert_helmet");
    equip(player, EquipmentSlot.CHEST, LSO + "desert_chestplate");
    equip(player, EquipmentSlot.LEGS, LSO + "desert_leggings");
    equip(player, EquipmentSlot.FEET, LSO + "desert_boots");
    updateEquipment(player);
    var protectedTarget = TemperatureUtil.getPlayerTargetTemperature(player);
    LOGGER.info(
        "Nether desert kit: plain={}, geared={}, heatResistance={}, helmet={}",
        plain,
        protectedTarget,
        player.getAttributeValue(AttributeRegistry.HEAT_RESISTANCE),
        player.getItemBySlot(EquipmentSlot.HEAD));
    require(protectedTarget < plain - EPSILON, "Desert armor reduces heat exposure");
    var thirst = AttachmentUtil.getThirstAttachment(player);
    thirst.setHydrationLevel(10);
    drink(player, juice);
    var drinkingTarget = TemperatureUtil.getPlayerTargetTemperature(player);
    require(thirst.getHydrationLevel() == 17, "Local juice restores seven hydration");
    require(
        drinkingTarget < protectedTarget - EPSILON,
        "Local juice temporarily cools a protected player");
    LOGGER.info(
        "Nether mobile preparation: ordinary={}, desert={}, with drink={}",
        plain,
        protectedTarget,
        drinkingTarget);
  }

  private static void verifyCamp(ServerPlayer first, ServerPlayer second, BlockPos camp) {
    var level = first.serverLevel();
    var cooler =
        BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(LSO + "cooler")).orElseThrow();
    level.setBlockAndUpdate(camp, cooler.defaultBlockState());
    require(
        level.getBlockEntity(camp) instanceof AbstractThermalBlockEntity,
        "The grounded Ice Box has fuel storage");
    var box = (AbstractThermalBlockEntity) level.getBlockEntity(camp);
    equipIron(first);
    reset(first);
    reset(second);
    float idleFirst = TemperatureUtil.getPlayerTargetTemperature(first);
    float idleSecond = TemperatureUtil.getPlayerTargetTemperature(second);
    var fuel = new ItemStack(Items.PACKED_ICE);
    int duration = box.getFuelDuration(fuel);
    require(
        duration > SHORT_VISIT / 2 && box.canPlaceItem(0, fuel),
        "Imported packed ice fits the cooler fuel slot");
    box.setItem(0, fuel);
    for (int tick = 0; tick < 24; tick++) tickBox(level, camp, box);
    require(
        !box.isLit() && box.getItem(0).getCount() == 1,
        "An unpowered Ice Box leaves its fuel untouched");
    level.setBlockAndUpdate(camp.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
    require(box.isPowered(), "The installed Ice Box receives a redstone signal");
    for (int tick = 0; tick < 24; tick++) tickBox(level, camp, box);
    require(
        box.isLit() && box.getItem(0).isEmpty(), "The Ice Box consumed its ice and began cooling");
    float cooledFirst = TemperatureUtil.getPlayerTargetTemperature(first);
    float cooledSecond = TemperatureUtil.getPlayerTargetTemperature(second);
    require(
        cooledFirst < idleFirst && cooledSecond < idleSecond,
        "One grounded box cools both players");
    var firstTemp = AttachmentUtil.getTempAttachment(first);
    var secondTemp = AttachmentUtil.getTempAttachment(second);
    float warmFirst = idleFirst - 1;
    float warmSecond = idleSecond - 1;
    firstTemp.setTemperatureLevel(warmFirst);
    secondTemp.setTemperatureLevel(warmSecond);
    for (int index = 0; index < duration / 2; index++) {
      tickBox(level, camp, box);
      step(first);
      step(second);
    }
    require(
        box.isLit()
            && firstTemp.getTemperatureLevel() < warmFirst
            && secondTemp.getTemperatureLevel() < warmSecond,
        "Stocked camp lets both visitors recover");
    for (int index = duration / 2; index < duration + duration / 10; index++)
      tickBox(level, camp, box);
    require(!box.isLit(), "The camp ran out of fuel");
    require(
        Math.abs(TemperatureUtil.getPlayerTargetTemperature(first) - idleFirst) < EPSILON
            && Math.abs(TemperatureUtil.getPlayerTargetTemperature(second) - idleSecond) < EPSILON,
        "Both players lose camp cooling when fuel runs out");
    box.setItem(0, new ItemStack(Items.PACKED_ICE));
    for (int tick = 0; tick < 24; tick++) tickBox(level, camp, box);
    require(box.isLit(), "Supplying a second unit of ice restarts cooling");
    LOGGER.info(
        "Nether camp: idles {}, {}; cooled targets {}, {}; fuel ticks {}",
        idleFirst,
        idleSecond,
        cooledFirst,
        cooledSecond,
        duration);
  }

  private static void tickBox(
      ServerLevel level, BlockPos position, AbstractThermalBlockEntity box) {
    AbstractThermalBlockEntity.serverTick(level, position, level.getBlockState(position), box);
  }

  private static void verifyFire(ServerPlayer player) {
    PlayerLifecycleEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
    require(
        player.getData(OriginAttachments.originData()).isHadAllOrigins(),
        "Native origin login has completed for the synthetic scout");
    require(
        RaceIdentity.choose(
                player,
                Race.HUMAN,
                0,
                CharacterClass.WARRIOR,
                "quick_block",
                Profession.BLACKSMITH,
                "material_repair")
            && !RaceIdentity.awaitingChoice(player),
        "The scout completed character creation before attempting real damage");
    for (int tick = 0; tick < 65; tick++) {
      player.tick();
      player.doTick();
    }
    var source = player.damageSources().lava();
    player.removeEffect(MobEffects.FIRE_RESISTANCE);
    player.invulnerableTime = 0;
    float before = player.getHealth() + player.getAbsorptionAmount();
    boolean hit = player.hurt(source, 4);
    float afterLava = player.getHealth() + player.getAbsorptionAmount();
    require(
        hit && afterLava < before, "Temperature preparation does not prevent direct lava damage");
    player.invulnerableTime = 0;
    player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
    require(
        !player.hurt(source, 4) && player.getHealth() + player.getAbsorptionAmount() == afterLava,
        "Vanilla fire resistance prevents direct lava damage");
    LOGGER.info(
        "Nether lava damaged the equipped scout by {} and the fire-resistant control by 0",
        before - afterLava);
  }

  private static void equipIron(ServerPlayer player) {
    player.setItemSlot(EquipmentSlot.HEAD, Items.IRON_HELMET.getDefaultInstance());
    player.setItemSlot(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE.getDefaultInstance());
    player.setItemSlot(EquipmentSlot.LEGS, Items.IRON_LEGGINGS.getDefaultInstance());
    player.setItemSlot(EquipmentSlot.FEET, Items.IRON_BOOTS.getDefaultInstance());
    updateEquipment(player);
  }

  private static void updateEquipment(ServerPlayer player) {
    try {
      var method = LivingEntity.class.getDeclaredMethod("detectEquipmentUpdates");
      method.setAccessible(true);
      method.invoke(player);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Could not drive native equipment detection", failure);
    }
  }

  private static void equip(ServerPlayer player, EquipmentSlot slot, String id) {
    player.setItemSlot(slot, item(id).getDefaultInstance());
  }

  private static void reset(ServerPlayer player) {
    player.removeEffect(MobEffectRegistry.HEAT_STROKE);
    player.setHealth(player.getMaxHealth());
    player.setSprinting(false);
    AttachmentUtil.getTempAttachment(player).init();
    AttachmentUtil.getThirstAttachment(player).init();
  }

  private static void applyTicks(ServerPlayer player, int ticks) {
    for (int index = 0; index < ticks; index++) step(player);
  }

  private static void step(ServerPlayer player) {
    var level = player.serverLevel();
    AttachmentUtil.getTempAttachment(player).tickUpdate(player, level, false);
    AttachmentUtil.getThirstAttachment(player).tickUpdate(player, level, false);
  }

  private static void drink(ServerPlayer player, ItemStack stack) {
    var itemUsed = stack.copy();
    var remainder = stack.finishUsingItem(player.serverLevel(), player);
    NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(player, itemUsed, 0, remainder));
    require(remainder.is(Items.GLASS_BOTTLE), "Finishing the drink returns an empty bottle");
  }

  private static Item item(String id) {
    return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
