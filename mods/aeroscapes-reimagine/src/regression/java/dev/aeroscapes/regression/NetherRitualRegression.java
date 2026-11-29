package dev.aeroscapes.regression;

import com.herobrot.tieredneo.api.ModifierUtils;
import com.herobrot.tieredneo.api.TieredNeoAPI;
import com.mojang.logging.LogUtils;
import com.teamtea.eclipticseasons.api.constant.solar.SolarTerm;
import com.teamtea.eclipticseasons.common.core.SolarHolders;
import com.teamtea.eclipticseasons.common.core.solar.SolarAngelHelper;
import dev.aeroscapes.progression.ProfessionDiscipline;
import harmonised.pmmo.api.APIUtils;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

final class NetherRitualRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final long DAY_TICKS = 24_000;
  private static final long DAY_START = 90 * DAY_TICKS;
  private static final int BEFORE_NIGHT = 13_400;

  private NetherRitualRegression() {}

  static void verify(ServerLevel level) {
    try {
      castNight(level, false);
      LOGGER.info("Nether Night ritual regression passed");
      nativeDeck(level);
      castEffects(level);
      castSanctuary(level);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Could not use the native Luminous ritual button", failure);
    }
    LOGGER.info("All ten Nether ritual regression paths passed");
  }

  static void verifyNightStorage(ServerLevel level, String mode) {
    var server = level.getServer();
    var checkpoint = server.getWorldPath(LevelResource.ROOT).resolve("nether-night-fixture.dat");
    var calendar = SolarHolders.getSaveData(level);
    require(calendar != null, "Ecliptic Seasons supplies the saved calendar");
    try {
      switch (mode) {
        case "prepare" -> {
          require(!Files.exists(checkpoint), "Use a fresh disposable world for Night storage");
          castNight(level, true);
          // Keep the real Night phase stable across the shutdown and startup ticks.
          level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
          var expected = new CompoundTag();
          expected.putLong("DayTime", level.getDayTime());
          expected.putInt("SolarTermsDay", calendar.getSolarTermsDay());
          expected.putInt("SolarTermsTicks", calendar.getSolarTermsTicks());
          server.saveEverything(false, true, true);
          NbtIo.writeCompressed(expected, checkpoint);
          LOGGER.info("Nether Night storage prepare passed: {}", expected);
        }
        case "reload" -> {
          var expected = NbtIo.readCompressed(checkpoint, NbtAccounter.create(4096));
          require(
              !level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT),
              "The disposable world reloaded with its clock paused");
          require(
              level.getDayTime() == expected.getLong("DayTime")
                  && level.getDayTime() / DAY_TICKS == 90,
              "World storage preserves the exact late day and time after Night");
          require(
              calendar.getSolarTermsDay() == expected.getInt("SolarTermsDay")
                  && calendar.getSolarTermsTicks() == expected.getInt("SolarTermsTicks")
                  && calendar.getSolarTermsTicks() == level.getDayTime() % DAY_TICKS,
              "Ecliptic Seasons storage preserves the same solar day and phase");
          require(
              SolarAngelHelper.getSolarAngelTime(level, level.getDayTime()) == 13_000,
              "The reloaded world resumes the ritual's season-relative darkness");
          LOGGER.info("Nether Night storage reload passed: {}", expected);
        }
        default -> throw new IllegalArgumentException("Unknown Nether Night storage mode: " + mode);
      }
    } catch (IOException | ReflectiveOperationException failure) {
      throw new IllegalStateException("Could not check Nether Night storage: " + mode, failure);
    }
  }

  private static void nativeDeck(ServerLevel level) throws ReflectiveOperationException {
    var rituals = new Rituals(level);
    var deck = rituals.active.getDeclaringClass().getField("RitualDeck");
    var shuffled = rituals.active.getDeclaringClass().getField("ShuffledToday");
    var draw = procedure("RitualDeckProcedure").getMethod("execute", LevelAccessor.class);
    Object oldActive = rituals.active.get(rituals.map);
    Object oldDeck = deck.get(rituals.map);
    boolean oldShuffled = shuffled.getBoolean(rituals.map);
    long oldTime = level.getDayTime();
    try {
      deck.set(rituals.map, "");
      shuffled.setBoolean(rituals.map, false);
      var seen = new HashSet<String>();
      for (int day = 0; day < 10; day++) {
        level.setDayTime(DAY_START + day * DAY_TICKS + 1);
        draw.invoke(null, level);
        String active = (String) rituals.active.get(rituals.map);
        require(
            active.matches("[0-9]") && seen.add(active), "Each native day draws a fresh ritual");
        draw.invoke(null, level);
        require(
            active.equals(rituals.active.get(rituals.map)),
            "A second call at the same dawn cannot draw twice");
        level.setDayTime(DAY_START + day * DAY_TICKS + 20);
        draw.invoke(null, level);
      }
      require(
          seen.size() == 10 && "".equals(deck.get(rituals.map)),
          "Every ritual is unlocked in the native deck");
    } finally {
      rituals.active.set(rituals.map, oldActive);
      deck.set(rituals.map, oldDeck);
      shuffled.setBoolean(rituals.map, oldShuffled);
      level.setDayTime(oldTime);
    }
  }

  private static void castEffects(ServerLevel level) throws ReflectiveOperationException {
    var position = level.getSharedSpawnPos().above(25);
    try (var table = new RitualTable(level, position);
        var caster = table.player("RitualCaster");
        var observer = table.player("RitualObserver")) {
      var player = caster.player;
      player.setHealth(8);
      table.castWithCooldown(player, 0, "Health", 3);
      require(player.getHealth() == 17, "Health heals three quarters of the missing health");

      player.addEffect(new MobEffectInstance(MobEffects.POISON, 240));
      player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 240));
      table.castWithCooldown(player, 2, "Cleansing", 3);
      require(
          !player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.REGENERATION),
          "Cleansing removes poison and retains beneficial effects");

      verifyExperience(table, player, observer.player);
      verifyChance(table, player);

      var zombie = EntityType.ZOMBIE.create(level);
      require(zombie != null, "A hostile mob can be created for Perception");
      zombie.setPos(player.getX() + 2, player.getY(), player.getZ());
      zombie.setNoAi(true);
      require(level.addFreshEntity(zombie), "The Perception target joined the world");
      try {
        zombie.setTarget(player);
        table.castWithCooldown(player, 5, "Perception", 10);
        var perception = requireEffect(player, effect("perception"), 12_000);
        perception.getEffect().value().applyEffectTick(player, 0);
        require(
            zombie.hasEffect(MobEffects.GLOWING),
            "Perception highlights an attacker targeting the caster");
      } finally {
        zombie.discard();
      }

      player.getFoodData().setFoodLevel(8);
      player.getFoodData().setSaturation(0);
      table.castWithCooldown(player, 6, "Saturation", 8);
      require(
          player.getFoodData().getFoodLevel() == 14
              && player.getFoodData().getSaturationLevel() == 15,
          "Saturation restores six food points and fifteen saturation");

      verifyMending(table, player);
      table.castWithCooldown(player, 8, "Luck", 10);
      requireEffect(player, MobEffects.LUCK, 12_000);
    }
  }

  private static void verifyExperience(
      RitualTable table, ServerPlayer player, ServerPlayer observer)
      throws ReflectiveOperationException {
    var practice = skillPractice(player);
    var observerPractice = skillPractice(observer);
    table.prepare(3, 16);
    openTable(table.level, table.pos, player);
    openTable(table.level, table.pos, observer);
    table.rituals.press(table.pos, player);
    table.rituals.press(table.pos, observer);
    require(
        player.experienceLevel == 3 && observer.experienceLevel == 0 && table.remaining() == 0,
        "Two players with one shared payment receive exactly one grant of three levels");
    require(
        practice.equals(skillPractice(player)) && observerPractice.equals(skillPractice(observer)),
        "Ordinary Experience advances neither player's profession practice");
    table.rituals.requireCooldown(player, "Experience", 10);
    table.prepare(3, 16);
    table.press(player);
    require(
        player.experienceLevel == 3 && table.remaining() == 16,
        "Experience cooldown prevents another paid cast");
    table.press(observer);
    require(
        observer.experienceLevel == 3 && table.remaining() == 0,
        "The cooldown belongs to the caster");
    require(
        observerPractice.equals(skillPractice(observer)),
        "The second paid grant also leaves practice intact");
  }

  private static List<Long> skillPractice(ServerPlayer player) {
    return Arrays.stream(ProfessionDiscipline.values())
        .map(profession -> APIUtils.getXp(profession.skill(), player))
        .toList();
  }

  private static void verifyChance(RitualTable table, ServerPlayer player)
      throws ReflectiveOperationException {
    var queue =
        Class.forName("net.mcreator.luminousnether.LuminousNetherMod")
            .getDeclaredField("workQueue");
    queue.setAccessible(true);
    var pending = (Collection<?>) queue.get(null);
    var before = List.copyOf(pending);
    var area = new AABB(table.pos).inflate(12);
    var nearby = table.level.getEntities(player, area, entity -> true);
    float health = player.getHealth();
    try {
      table.castWithCooldown(player, 4, "Chance", 2);
      var spawned = table.level.getEntities(player, area, entity -> !nearby.contains(entity));
      require(
          !spawned.isEmpty()
              || pending.size() > before.size()
              || player.getHealth() != health
              || player.hasEffect(MobEffects.POISON),
          "Chance applies one native outcome or schedules a native encounter");
      spawned.forEach(Entity::discard);
    } finally {
      pending.removeIf(job -> !before.contains(job));
      player.removeEffect(MobEffects.POISON);
      player.setHealth(health);
    }
  }

  private static void verifyMending(RitualTable table, ServerPlayer player)
      throws ReflectiveOperationException {
    var tool = new ItemStack(Items.DIAMOND_PICKAXE);
    var quality = ResourceLocation.parse("aeroscapes_reimagine:pick_legendary_collector");
    var tier = TieredNeoAPI.getTierAttribute(quality);
    require(tier != null && tier.isValid(tool.getItem()), "The pickaxe supports a real reforge");
    ModifierUtils.applyTierToStack(tool, quality, tier);
    tool.set(DataComponents.CUSTOM_NAME, Component.literal("Expedition pickaxe"));
    tool.enchant(
        player
            .registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(Enchantments.EFFICIENCY),
        2);
    tool.setDamageValue(150);
    player.getInventory().setItem(11, tool);
    table.castWithCooldown(player, 7, "Mending", 30);
    var mending = requireEffect(player, effect("automending"), 18_000);
    var expected = tool.copy();
    expected.setDamageValue(50);
    player.getPersistentData().putDouble("MendingDur", 3_597);
    mending.getEffect().value().applyEffectTick(player, 0);
    var repaired = player.getInventory().getItem(11);
    require(
        ItemStack.isSameItemSameComponents(expected, repaired) && repaired.getCount() == 1,
        "Auto Mending repairs 100 durability while retaining the reforge, enchantment and name");
  }

  private static Holder<MobEffect> effect(String name) {
    return BuiltInRegistries.MOB_EFFECT.getHolder(id(name)).orElseThrow();
  }

  private static MobEffectInstance requireEffect(
      ServerPlayer player, Holder<MobEffect> effect, int duration) {
    var applied = player.getEffect(effect);
    require(
        applied != null && applied.getDuration() == duration,
        "Native effect applies for " + duration + " ticks: " + effect);
    return applied;
  }

  private static void castSanctuary(ServerLevel overworld) throws ReflectiveOperationException {
    var nether = overworld.getServer().getLevel(Level.NETHER);
    require(nether != null, "Sanctuary needs the normal Nether");
    var timer =
        procedure("SanctuaryTpProcedureProcedure")
            .getMethod("execute", LevelAccessor.class, Entity.class);
    var tablePos = new BlockPos(0, 104, 0);
    var bedPos = overworld.getSharedSpawnPos().above(30);
    var anchorPos = tablePos.south(4);
    try (var overworldBlocks = new FixtureBlocks(overworld);
        var netherBlocks = new FixtureBlocks(nether);
        var table = new RitualTable(nether, tablePos)) {
      overworldBlocks.platform(bedPos);
      netherBlocks.platform(tablePos.east(3));
      netherBlocks.platform(anchorPos);
      var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
      overworldBlocks.place(bedPos.south(), bed.setValue(BedBlock.PART, BedPart.FOOT));
      overworldBlocks.place(bedPos, bed.setValue(BedBlock.PART, BedPart.HEAD));
      netherBlocks.place(
          anchorPos,
          Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 2));

      try (var caster = table.player("SanctuaryBed")) {
        var player = caster.player;
        table.prepare(9, 32);
        table.press(player);
        requireNoSanctuary(player, table, "A missing saved spawn refuses before payment");
        player.setRespawnPosition(Level.OVERWORLD, bedPos.west(2), 0, false, false);
        table.press(player);
        requireNoSanctuary(player, table, "A broken bed refuses before payment");
        player.setRespawnPosition(Level.OVERWORLD, bedPos, 0, false, false);
        var bedExit =
            player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
        require(!bedExit.missingRespawnBlock(), "The bed fixture has a valid vanilla exit");
        var cargo = new ChestBoat(nether, player.getX(), player.getY(), player.getZ());
        cargo.setItem(0, new ItemStack(Items.DIAMOND, 2));
        require(
            nether.addFreshEntity(cargo) && player.startRiding(cargo, true),
            "Caster rides the loaded boat");
        try {
          table.press(player);
          require(
              table.remaining() == 16 && player.getPersistentData().getDouble("TpTimer") == 100,
              "Sanctuary spends 16 Essence to start its native five-second countdown");
          table.rituals.requireCooldown(player, "Sanctuary", 10);
          table.press(player);
          require(table.remaining() == 16, "Sanctuary cooldown prevents a second payment");
          for (int tick = 0; tick < 99; tick++) timer.invoke(null, nether, player);
          require(
              player.level() == nether && player.getVehicle() == cargo,
              "Sanctuary waits for its full countdown");
          timer.invoke(null, nether, player);
          require(
              player.level() == overworld && player.position().distanceToSqr(bedExit.pos()) < 0.001,
              "Sanctuary transfers directly to the safe bed exit");
          require(
              !player.isPassenger()
                  && cargo.level() == nether
                  && nether.getEntity(cargo.getId()) == cargo
                  && cargo.getItem(0).is(Items.DIAMOND)
                  && cargo.getItem(0).getCount() == 2,
              "The rideable vessel and cargo remain in the Nether");
        } finally {
          cargo.discard();
        }
      }

      try (var caster = table.player("SanctuaryAnchor")) {
        var player = caster.player;
        player.setRespawnPosition(Level.NETHER, anchorPos, 0, false, false);
        table.prepare(9, 32);
        table.press(player);
        require(table.remaining() == 16, "A valid Nether anchor can start Sanctuary");
        for (int tick = 0; tick < 100; tick++) timer.invoke(null, nether, player);
        require(
            player.level() == overworld
                && player
                        .position()
                        .distanceToSqr(Vec3.atBottomCenterOf(overworld.getSharedSpawnPos()))
                    < 64 * 64,
            "A Nether anchor sends Sanctuary to the Overworld spawn area");
        require(
            nether.getBlockState(anchorPos).getValue(RespawnAnchorBlock.CHARGE) == 2,
            "Sanctuary uses no respawn anchor charge");
      }

      try (var caster = table.player("SanctuaryBlocked")) {
        var player = caster.player;
        player.setRespawnPosition(Level.OVERWORLD, bedPos, 0, false, false);
        table.prepare(9, 32);
        table.press(player);
        require(table.remaining() == 16, "The valid bed permits a paid countdown");
        overworldBlocks.place(bedPos, Blocks.AIR.defaultBlockState());
        for (int tick = 0; tick < 100; tick++) timer.invoke(null, nether, player);
        require(
            player.level() == nether && player.getPersistentData().getDouble("TpTimer") == 0,
            "A destination lost during the wait cannot cause a second attempt or an unsafe"
                + " transfer");
      }
    }
  }

  private static void requireNoSanctuary(ServerPlayer player, RitualTable table, String message) {
    require(
        table.remaining() == 32 && player.getPersistentData().getDouble("TpTimer") == 0, message);
  }

  private static Class<?> procedure(String name) throws ClassNotFoundException {
    return Class.forName("net.mcreator.luminousnether.procedures." + name);
  }

  private static final class Rituals {
    private final Object map;
    private final Field active;
    private final Method button;

    Rituals(ServerLevel level) throws ReflectiveOperationException {
      var mapType =
          Class.forName(
              "net.mcreator.luminousnether.network.LuminousNetherModVariables$MapVariables");
      map = mapType.getMethod("get", LevelAccessor.class).invoke(null, level);
      active = mapType.getField("ActiveRitual");
      button =
          Class.forName("net.mcreator.luminousnether.network.RitualGUIButtonMessage")
              .getMethod(
                  "handleButtonAction", Player.class, int.class, int.class, int.class, int.class);
    }

    void press(BlockPos position, Player player) throws ReflectiveOperationException {
      button.invoke(null, player, 0, position.getX(), position.getY(), position.getZ());
    }

    void select(int ritual) throws ReflectiveOperationException {
      active.set(map, Integer.toString(ritual));
    }

    void requireCooldown(ServerPlayer player, String ritual, int minutes)
        throws ReflectiveOperationException {
      var type = Class.forName("net.mcreator.luminousnether.network.LuminousNetherModVariables");
      var attachment = type.getField("PLAYER_VARIABLES").get(null);
      var variables = Entity.class.getMethod("getData", Supplier.class).invoke(player, attachment);
      var key = "RitualOf" + ritual + "Cooldown";
      double ticks = variables.getClass().getField(key).getDouble(variables);
      require(ticks == minutes * 1_200, ritual + " starts its native cooldown");
      var saved =
          (CompoundTag)
              variables
                  .getClass()
                  .getMethod("serializeNBT", net.minecraft.core.HolderLookup.Provider.class)
                  .invoke(variables, player.registryAccess());
      require(saved.getDouble(key) == ticks, ritual + " cooldown survives native serialization");
    }
  }

  private static final class RitualTable implements AutoCloseable {
    private final ServerLevel level;
    private final BlockPos pos;
    private final Rituals rituals;
    private final Object originalActive;
    private final FixtureBlocks blocks;
    private final Container inventory;

    RitualTable(ServerLevel level, BlockPos pos) throws ReflectiveOperationException {
      this.level = level;
      this.pos = pos;
      rituals = new Rituals(level);
      originalActive = rituals.active.get(rituals.map);
      blocks = new FixtureBlocks(level);
      var pedestal = BuiltInRegistries.BLOCK.getOptional(id("pedestal")).orElseThrow();
      var table = BuiltInRegistries.BLOCK.getOptional(id("ritual_table")).orElseThrow();
      blocks.place(pos.below(), pedestal.defaultBlockState());
      require(
          table.defaultBlockState().canSurvive(level, pos),
          "The native ritual table accepts its pedestal");
      blocks.place(pos, table.defaultBlockState());
      require(
          level.getBlockEntity(pos) instanceof Container,
          "The native ritual table has a shared inventory");
      inventory = (Container) level.getBlockEntity(pos);
    }

    TestShipPlayerSession player(String name) {
      return TestShipPlayerSession.create(
          level, UUID.randomUUID(), name, Vec3.atBottomCenterOf(pos.east()), null);
    }

    void prepare(int ritual, int count) throws ReflectiveOperationException {
      rituals.select(ritual);
      var essence = BuiltInRegistries.ITEM.getOptional(id("ghostly_essence")).orElseThrow();
      inventory.setItem(0, new ItemStack(essence, count));
    }

    void press(Player player) throws ReflectiveOperationException {
      openTable(level, pos, player);
      rituals.press(pos, player);
    }

    int remaining() {
      return inventory.getItem(0).getCount();
    }

    void castWithCooldown(ServerPlayer player, int ritual, String name, int cooldown)
        throws ReflectiveOperationException {
      prepare(ritual, 32);
      press(player);
      require(remaining() == 16, name + " charges 16 Ghostly Essence");
      rituals.requireCooldown(player, name, cooldown);
      press(player);
      require(remaining() == 16, name + " cannot be paid for again during cooldown");
    }

    @Override
    public void close() throws IllegalAccessException {
      rituals.active.set(rituals.map, originalActive);
      inventory.setItem(0, ItemStack.EMPTY);
      blocks.close();
    }
  }

  private static final class FixtureBlocks implements AutoCloseable {
    private final ServerLevel level;
    private final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();

    FixtureBlocks(ServerLevel level) {
      this.level = level;
    }

    void place(BlockPos pos, BlockState state) {
      saved.putIfAbsent(pos, level.getBlockState(pos));
      level.setBlock(pos, state, 2);
    }

    void platform(BlockPos center) {
      for (BlockPos pos :
          BlockPos.betweenClosed(center.offset(-2, -1, -2), center.offset(2, 2, 2))) {
        place(
            pos.immutable(),
            pos.getY() < center.getY()
                ? Blocks.STONE.defaultBlockState()
                : Blocks.AIR.defaultBlockState());
      }
    }

    @Override
    public void close() {
      saved.forEach((pos, state) -> level.setBlock(pos, state, 2));
    }
  }

  private static void castNight(ServerLevel level, boolean preserveClock)
      throws ReflectiveOperationException {
    var variablesType =
        Class.forName(
            "net.mcreator.luminousnether.network.LuminousNetherModVariables$MapVariables");
    var variables = variablesType.getMethod("get", LevelAccessor.class).invoke(null, level);
    var activeRitual = variablesType.getField("ActiveRitual");
    var button =
        Class.forName("net.mcreator.luminousnether.network.RitualGUIButtonMessage")
            .getMethod(
                "handleButtonAction", Player.class, int.class, int.class, int.class, int.class);
    var calendar = SolarHolders.getSaveData(level);
    require(calendar != null, "Ecliptic Seasons supplies the saved calendar");
    int lastSolsticeDay =
        (SolarTerm.SUMMER_SOLSTICE.ordinal() + 1) * calendar.getSolarTermLastingDays() - 1;
    int originalSolarDay = calendar.getSolarTermsDay();
    int originalSolarPhase = calendar.getSolarTermsTicks();
    long originalDayTime = level.getDayTime();
    var originalRitual = activeRitual.get(variables);
    float originalRain = level.getRainLevel(1);
    float originalThunder = originalRain == 0 ? 0 : level.getThunderLevel(1) / originalRain;

    BlockPos position = level.getSharedSpawnPos().above(16);
    var originalSupport = level.getBlockState(position.below());
    var originalTable = level.getBlockState(position);
    try {
      var pedestal = BuiltInRegistries.BLOCK.getOptional(id("pedestal")).orElseThrow();
      var table = BuiltInRegistries.BLOCK.getOptional(id("ritual_table")).orElseThrow();
      var essence = BuiltInRegistries.ITEM.getOptional(id("ghostly_essence")).orElseThrow();
      level.setBlockAndUpdate(position.below(), pedestal.defaultBlockState());
      level.setBlockAndUpdate(position, table.defaultBlockState());
      require(level.getBlockEntity(position) instanceof Container, "Native table has an inventory");
      var inventory = (Container) level.getBlockEntity(position);
      inventory.setItem(0, new ItemStack(essence, 32));
      activeRitual.set(variables, "1");

      var nearby = Vec3.atBottomCenterOf(position.east());
      try (var caster =
              TestShipPlayerSession.create(level, UUID.randomUUID(), "NightCaster", nearby, null);
          var observer =
              TestShipPlayerSession.create(
                  level, UUID.randomUUID(), "NightObserver", nearby, null)) {
        openTable(level, position, caster.player);
        openTable(level, position, observer.player);

        calendar.setSolarTermsDay(lastSolsticeDay);
        calendar.setSolarTermsTicks(BEFORE_NIGHT);
        level.setDayTime(DAY_START + BEFORE_NIGHT);
        level.setRainLevel(0);
        level.setThunderLevel(0);
        level.updateSkyBrightness();
        require(caster.player.level().isDay(), "Late summer begins with a valid daylight cast");
        long elapsedTime = level.getGameTime();
        button.invoke(null, caster.player, 0, position.getX(), position.getY(), position.getZ());

        long castTime = level.getDayTime();
        int visiblePhase = SolarAngelHelper.getSolarAngelTime(level, castTime);
        require(castTime / DAY_TICKS == 90, "Night preserves the developed world's day number");
        require(visiblePhase == 13_000, "Night matches the native night phase on the seasonal sky");
        require(observer.player.level().isNight(), "The other player shares the new night");
        require(level.getGameTime() == elapsedTime, "The ritual preserves elapsed game time");
        require(inventory.getItem(0).getCount() == 16, "The native ritual charges 16 Essence");
        new Rituals(level).requireCooldown(caster.player, "Night", 6);
        button.invoke(null, observer.player, 0, position.getX(), position.getY(), position.getZ());
        require(inventory.getItem(0).getCount() == 16, "A second cast at night spends no Essence");

        calendar.updateTicks(level);
        var saved = calendar.save(new CompoundTag(), level.registryAccess());
        require(
            saved.getInt("SolarTermsDay") == lastSolsticeDay,
            "The save keeps the solar day through the ritual");
        require(
            saved.getInt("SolarTermsTicks") == castTime % DAY_TICKS,
            "The saved clock follows the new phase");

        if (!preserveClock) {
          level.setDayTime(DAY_START + DAY_TICKS - 1);
          calendar.updateTicks(level);
          level.setDayTime(DAY_START + DAY_TICKS);
          calendar.updateTicks(level);
          level.setDayTime(DAY_START + DAY_TICKS + 1);
          calendar.updateTicks(level);
          require(
              calendar.getSolarTermsDay() == lastSolsticeDay + 1,
              "The next dawn advances the calendar exactly once");
        }
        inventory.setItem(0, ItemStack.EMPTY);
      }
    } finally {
      activeRitual.set(variables, originalRitual);
      if (!preserveClock) {
        calendar.setSolarTermsDay(originalSolarDay);
        calendar.setSolarTermsTicks(originalSolarPhase);
        level.setDayTime(originalDayTime);
      }
      level.setRainLevel(originalRain);
      level.setThunderLevel(originalThunder);
      level.updateSkyBrightness();
      level.setBlockAndUpdate(position, originalTable);
      level.setBlockAndUpdate(position.below(), originalSupport);
    }
  }

  private static void openTable(ServerLevel level, BlockPos table, Player player) {
    level
        .getBlockState(table)
        .useWithoutItem(
            level, player, new BlockHitResult(Vec3.atCenterOf(table), Direction.UP, table, false));
    require(player.containerMenu != player.inventoryMenu, "The native table menu opened");
  }

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath("luminous_nether", path);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
