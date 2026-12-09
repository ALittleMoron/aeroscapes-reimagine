package dev.aeroscapes.regression;

import com.cyberday1.neoorigins.event.PlayerLifecycleEvents;
import com.herobrot.tieredneo.api.ModifierUtils;
import com.herobrot.tieredneo.api.TieredNeoAPI;
import com.mojang.authlib.GameProfile;
import dev.aeroscapes.equipment.ReforgeProfiles;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.progression.SurvivalProgression;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import harmonised.pmmo.api.APIUtils;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.api.Skill;
import xaero.lib.common.player.ServerPlayerData;

/** Runs the same fixture jar against the published old pack and the replacement. */
final class ParagliderMigrationRegression {
  private static final UUID PLAYER = UUID.fromString("8be2c317-7b7f-4a54-a5f1-2850c41eb709");
  private static final String PLAYER_NAME = "GliderMigration";
  private static final UUID TALENT_PLAYER = UUID.fromString("ac914e38-0d73-4dbe-a401-2098ee132d27");
  private static final String TALENT_PLAYER_NAME = "MigratingTalents";
  private static final String ATTACHMENTS = "neoforge:attachments";
  private static final String LEGACY_RESERVE = "paraglider:botw_stamina";
  private static final String OWNED_RESERVE = "endurance:stamina_reserve";
  private static final String LEGACY_VESSELS = "paraglider:vessel_container";
  private static final String OWNED_GLIDER = "endurance:woven_glider";
  private static final String PROFILE = "glider_fine_with_steady_turn";
  private static final int DYE = 0x398ECB;
  private static final int CREDIT = 7;
  private static final BlockPos CHEST = new BlockPos(6145, 195, 6145);
  private static final BlockPos STATUE = CHEST.east();
  private static final BlockPos MASONRY = CHEST.east(2);

  private ParagliderMigrationRegression() {}

  static void verify(ServerLevel level, String phase) {
    require(level.getServer().isDedicatedServer(), "Use the dedicated migration fixture");
    switch (phase) {
      case "capture" -> capture(level);
      case "upgrade" -> verifyUpgraded(level, true);
      case "reload" -> verifyUpgraded(level, false);
      case "rollback" -> verifyRollback(level);
      default -> throw new IllegalArgumentException("Unknown glider migration phase: " + phase);
    }
  }

  private static void capture(ServerLevel level) {
    require(ModList.get().isLoaded("paraglider"), "The capture uses the published predecessor");
    require(level.isInWorldBounds(CHEST), "Fixture chest is outside its saved world");
    level.getChunkAt(CHEST);
    level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
    level.setBlockAndUpdate(MASONRY, Blocks.STONE_BRICKS.defaultBlockState());
    var statue = BuiltInRegistries.BLOCK.get(id("paraglider:goron_goddess_statue"));
    require(statue != Blocks.AIR, "Published glowing goddess statue is required");
    level.setBlockAndUpdate(STATUE, statue.defaultBlockState());
    require(level.getBlockState(STATUE).is(statue), "Capture needs a placed legacy statue");
    require(
        !level.getBlockState(STATUE).hasBlockEntity() && level.getBlockEntity(STATUE) == null,
        "The legacy statue itself has no block entity to convert");
    var chest = chest(level);
    var shulker = new ItemStack(Items.BLUE_SHULKER_BOX);
    shulker.set(
        DataComponents.CONTAINER,
        ItemContainerContents.fromItems(
            List.of(
                fixtureGlider("paraglider:deku_leaf"),
                stack("paraglider:spirit_orb", 4),
                new ItemStack(Items.DIAMOND, 3))));
    chest.setItem(0, shulker);
    chest.setItem(1, stack("paraglider:energizing_elixir_2", 1));
    chest.setItem(2, stack("paraglider:enduring_elixir_3", 1));
    var bundle = new ItemStack(Items.BUNDLE);
    bundle.set(
        DataComponents.BUNDLE_CONTENTS,
        new BundleContents(
            List.of(
                new ItemStack(Items.EMERALD, 3),
                stack("paraglider:spirit_orb", 4),
                new ItemStack(Items.DIAMOND, 2))));
    chest.setItem(3, bundle);
    chest.setChanged();

    var player = newPlayer(level);
    player.getInventory().setItem(0, fixtureGlider("paraglider:paraglider"));
    player.getInventory().setItem(1, stack("paraglider:spirit_orb", 4));
    player.getEnderChestInventory().setItem(0, stack("paraglider:enduring_elixir_1", 1));
    SurvivalProgression.setLegacyCredit(player, CREDIT);
    var health = player.getAttribute(Attributes.MAX_HEALTH);
    require(health != null, "Old max health attribute is required");
    health.addPermanentModifier(
        modifier("paraglider:heart_container", 6, AttributeModifier.Operation.ADD_VALUE));
    var stamina =
        player.getAttribute(
            BuiltInRegistries.ATTRIBUTE.getHolderOrThrow(
                net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.ATTRIBUTE,
                    id("paraglider:max_stamina"))));
    require(stamina != null, "Old max stamina attribute is required");
    stamina.addPermanentModifier(
        modifier("paraglider:stamina_vessel", 1400, AttributeModifier.Operation.ADD_VALUE));
    stamina.addPermanentModifier(
        modifier(
            "aeroscapes_reimagine:fixture_stamina", 20, AttributeModifier.Operation.ADD_VALUE));
    player.setHealth(25);
    var legacyEfficiency =
        BuiltInRegistries.MOB_EFFECT.getHolder(id("paraglider:stamina_efficiency")).orElseThrow();
    var activeElixir = new MobEffectInstance(legacyEfficiency, 2, 1);
    legacyEfficiency
        .value()
        .addAttributeModifiers(player.getAttributes(), activeElixir.getAmplifier());
    var saved = savePlayer(player);
    var effects = new ListTag();
    effects.add(activeElixir.save());
    saved.put("active_effects", effects);
    var inventory = saved.getList("Inventory", Tag.TAG_COMPOUND);
    var glider = inventory.getCompound(0).getCompound("components");
    glider.put("paraglider:paragliding", new CompoundTag());
    var oldReserve = new CompoundTag();
    oldReserve.putDouble("stamina", 321.5);
    oldReserve.putDouble("extraStamina", 77.25);
    oldReserve.putBoolean("depleted", false);
    var oldVessels = new CompoundTag();
    oldVessels.putInt("heartContainers", 3);
    oldVessels.putInt("staminaVessels", 2);
    oldVessels.putInt("essences", 5);
    var attachments = saved.getCompound(ATTACHMENTS);
    attachments.put(LEGACY_RESERVE, oldReserve);
    attachments.put(LEGACY_VESSELS, oldVessels);
    saved.put(ATTACHMENTS, attachments);
    writePlayer(level, PLAYER, saved);
    captureTalents(level);
    saveWorld(level);
  }

  private static void captureTalents(ServerLevel level) {
    try (var session =
        TestShipPlayerSession.create(
            level,
            TALENT_PLAYER,
            TALENT_PLAYER_NAME,
            Vec3.atCenterOf(level.getSharedSpawnPos()),
            null)) {
      var player = session.player;
      ProgressionRegression.listPlayer(level, player, true);
      try {
        APIUtils.setLevel(SurvivalProgression.SKILL, player, 12);
        APIUtils.addXp(SurvivalProgression.SKILL, player, 21);
        ProgressionBridge.refresh(player);
        SkillsMod.getInstance()
            .tryUnlockSkill(player, SurvivalProgression.CATEGORY, "trailwise", false);
        requireTalents(player);
        writePlayer(level, TALENT_PLAYER, savePlayer(player));
      } finally {
        ProgressionRegression.listPlayer(level, player, false);
      }
    }
  }

  private static void verifyTalents(ServerLevel level) {
    try (var session =
        TestShipPlayerSession.create(
            level,
            TALENT_PLAYER,
            TALENT_PLAYER_NAME,
            Vec3.atCenterOf(level.getSharedSpawnPos()),
            readPlayer(level, TALENT_PLAYER))) {
      requireTalents(session.player);
    }
  }

  private static void requireTalents(ServerPlayer player) {
    require(
        APIUtils.getLevel(SurvivalProgression.SKILL, player) == 12
            && APIUtils.getXp(SurvivalProgression.SKILL, player) == 21,
        "The practiced PMMO Survival level and XP persisted");
    var skills = SkillsMod.getInstance();
    require(
        skills.getSkillState(player, SurvivalProgression.CATEGORY, "trailwise").orElseThrow()
            == Skill.State.UNLOCKED,
        "The purchased Trailwise rank persisted");
    require(
        skills.getPointsLeft(player, SurvivalProgression.CATEGORY).orElseThrow()
            == SurvivalProgression.pointsAtLevel(12, 0) - 1,
        "Unused Survival points persisted");
  }

  private static void verifyUpgraded(ServerLevel level, boolean firstLoad) {
    require(
        !ModList.get().isLoaded("paraglider"), "Remove the predecessor provider before upgrading");
    verifyLegacyAttributes();
    var fixtureChunk = new ChunkPos(CHEST);
    require(
        level.getChunkSource().getChunkNow(fixtureChunk.x, fixtureChunk.z) == null,
        "Fixture storage must start unloaded");
    var saved = readPlayer(level, PLAYER);
    if (firstLoad) verifyAlreadyCredited(level, saved.copy());
    var player = newPlayer(level);
    player.load(saved);
    verifyGlider(player.getInventory().getItem(0), OWNED_GLIDER);
    require(player.getInventory().getItem(1).isEmpty(), "Carried Spirit Orbs retired");
    verifyStack(player.getEnderChestInventory().getItem(0), "endurance:enduring_elixir_1", 1);
    require(player.getMaxHealth() == 26 && player.getHealth() == 25, "Permanent health survived");
    require(SurvivalProgression.legacyCredit(player) == CREDIT, "Existing credit changed");
    var persisted = savePlayer(player);
    var attachments = persisted.getCompound(ATTACHMENTS);
    var reserve = attachments.getCompound(OWNED_RESERVE);
    require(
        reserve.getDouble("stamina") == 321.5 && reserve.getDouble("extraStamina") == 77.25,
        "Regular and extra stored reserves survived");
    require(
        !attachments.contains(LEGACY_RESERVE) && !attachments.contains(LEGACY_VESSELS),
        "Retired native attachments must not be rewritten");
    var capacity = BuiltInRegistries.ATTRIBUTE.getHolder(id("endurance:max_stamina")).orElseThrow();
    require(
        player.getAttributeBaseValue(capacity) == 1400
            && player.getAttributeValue(capacity) == 1420,
        "Native capacity migrated once and unrelated stamina modifier survived");
    try (var session =
        TestShipPlayerSession.create(
            level, PLAYER, PLAYER_NAME, Vec3.atCenterOf(level.getSharedSpawnPos()), null)) {
      var respawn = session.player;
      ServerPlayerData.get(player);
      respawn.restoreFrom(player, false);
      require(
          respawn.getAttributeBaseValue(capacity) == 1400
              && respawn.getMaxHealth() == 26
              && SurvivalProgression.legacyCredit(respawn) == CREDIT,
          "Respawn retained migrated base health, capacity and legacy credit");
    }

    var chest = chest(level);
    var shulker = chest.getItem(0).get(DataComponents.CONTAINER);
    require(shulker != null, "Nested shulker inventory survived as a component");
    List<ItemStack> contents = shulker.stream().toList();
    require(
        contents.size() == 3 && contents.get(1).isEmpty(),
        "Retired nested orbs cleared their slot");
    verifyGlider(contents.getFirst(), OWNED_GLIDER);
    verifyStack(contents.get(2), "minecraft:diamond", 3);
    verifyStack(chest.getItem(1), "endurance:energizing_elixir_2", 1);
    verifyStack(chest.getItem(2), "endurance:enduring_elixir_3", 1);
    verifyBundleRoundTrip(level, chest.getItem(3));
    require(
        level.getBlockState(STATUE).isAir() && level.getBlockEntity(STATUE) == null,
        "The saved statue was removed completely");
    require(level.getBlockState(MASONRY).is(Blocks.STONE_BRICKS), "Adjacent masonry survived");
    verifyEfficiency(level, persisted, firstLoad);
    verifyTalents(level);
    StatueGenerationRegression.run(level.getServer());
    if (firstLoad) {
      level.getChunkAt(CHEST).setUnsaved(true);
      writePlayer(level, PLAYER, persisted);
      saveWorld(level);
    }
  }

  private static void verifyBundleRoundTrip(ServerLevel level, ItemStack stack) {
    var packet =
        new RegistryFriendlyByteBuf(
            Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
    try {
      ItemStack.STREAM_CODEC.encode(packet, stack);
      var received = ItemStack.STREAM_CODEC.decode(packet);
      var contents = received.get(DataComponents.BUNDLE_CONTENTS);
      require(
          contents != null && contents.size() == 2, "The bundle kept a dense list after migration");
      verifyStack(contents.getItemUnsafe(0), "minecraft:emerald", 3);
      verifyStack(contents.getItemUnsafe(1), "minecraft:diamond", 2);
    } finally {
      packet.release();
    }
  }

  private static void verifyEfficiency(
      ServerLevel level, CompoundTag persisted, boolean checkExpiry) {
    var effect =
        BuiltInRegistries.MOB_EFFECT.getHolder(id("endurance:stamina_efficiency")).orElseThrow();
    var efficiency =
        BuiltInRegistries.ATTRIBUTE.getHolder(id("endurance:stamina_efficiency")).orElseThrow();
    Vec3 position = Vec3.atCenterOf(level.getSharedSpawnPos());
    try (var session =
        TestShipPlayerSession.create(level, PLAYER, PLAYER_NAME, position, persisted)) {
      var player = session.player;
      var active = player.getEffect(effect);
      var attribute = player.getAttribute(efficiency);
      var migratedModifier = id("endurance:stamina_efficiency");
      require(
          active != null && active.getDuration() == 2 && active.getAmplifier() == 1,
          "The active legacy elixir retained its remaining time and potency");
      require(
          attribute != null
              && attribute.getModifier(migratedModifier) != null
              && attribute.getModifier(id("paraglider:stamina_efficiency")) == null
              && attribute.getValue() == 2,
          "The active legacy elixir retained its one efficiency modifier");
      if (!checkExpiry) return;
      PlayerLifecycleEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
      if (RaceIdentity.awaitingChoice(player)) {
        require(
            RaceIdentity.choose(
                player,
                Race.HUMAN,
                0,
                CharacterClass.WARRIOR,
                "quick_block",
                Profession.BLACKSMITH,
                "material_repair"),
            "The test player can complete creation so effects age normally");
      }
      player.tickCount++;
      player.doTick();
      require(player.hasEffect(effect), "A legacy elixir remains active until its original expiry");
      player.tickCount++;
      player.doTick();
      require(
          !player.hasEffect(effect) && attribute.getModifier(migratedModifier) == null,
          "Natural expiry did not remove the migrated elixir and modifier: effect="
              + player.getEffect(effect)
              + ", modifier="
              + attribute.getModifier(migratedModifier)
              + ", efficiency="
              + attribute.getValue());
    }
  }

  private static void verifyLegacyAttributes() {
    for (String path :
        List.of(
            "max_stamina",
            "stamina_efficiency",
            "stamina_recovery",
            "paragliding_stamina_efficiency",
            "running_stamina_efficiency",
            "swimming_stamina_efficiency")) {
      var registry = BuiltInRegistries.ATTRIBUTE;
      var owned = registry.getHolder(id("endurance:" + path));
      require(
          owned.isPresent()
              && registry.getHolder(id("paraglider:" + path)).equals(owned)
              && registry.getHolder(id("aeroscapes_reimagine:" + path)).equals(owned),
          "Legacy modifiers must resolve to the registered replacement attribute: " + path);
    }
  }

  private static void verifyAlreadyCredited(ServerLevel level, CompoundTag saved) {
    var persistent = saved.getCompound("NeoForgeData");
    persistent.putBoolean("aeroscapes_reimagine_converted_vessels", true);
    saved.put("NeoForgeData", persistent);
    saved.getCompound(ATTACHMENTS).put(LEGACY_VESSELS, new CompoundTag());

    var player = newPlayer(level);
    player.load(saved);
    var capacity = BuiltInRegistries.ATTRIBUTE.getHolder(id("endurance:max_stamina")).orElseThrow();
    require(player.getMaxHealth() == 20, "Already credited health was counted twice");
    require(
        player.getAttributeBaseValue(capacity) == 1000
            && player.getAttributeValue(capacity) == 1020,
        "Already credited stamina was counted twice or the unrelated modifier was removed");
    require(
        SurvivalProgression.legacyCredit(player) == CREDIT, "Previously granted credit changed");
  }

  private static void verifyRollback(ServerLevel level) {
    require(
        ModList.get().isLoaded("paraglider"),
        "Restore untouched copy with the published predecessor");
    var player = newPlayer(level);
    player.load(readPlayer(level, PLAYER));
    verifyGlider(player.getInventory().getItem(0), "paraglider:paraglider");
    verifyStack(player.getInventory().getItem(1), "paraglider:spirit_orb", 4);
    var chest = chest(level);
    verifyStack(chest.getItem(1), "paraglider:energizing_elixir_2", 1);
    var bundle = chest.getItem(3).get(DataComponents.BUNDLE_CONTENTS);
    require(bundle != null && bundle.size() == 3, "Rollback restored the original packed bundle");
    verifyStack(bundle.getItemUnsafe(1), "paraglider:spirit_orb", 4);
    verifyTalents(level);
    require(
        level
            .getBlockState(STATUE)
            .is(BuiltInRegistries.BLOCK.get(id("paraglider:goron_goddess_statue"))),
        "Original saved statue survived in the rollback copy");
  }

  private static ServerPlayer newPlayer(ServerLevel level) {
    var player =
        new ServerPlayer(
            level.getServer(),
            level,
            new GameProfile(PLAYER, PLAYER_NAME),
            ClientInformation.createDefault());
    var position = Vec3.atCenterOf(level.getSharedSpawnPos());
    player.setPos(position.x, position.y, position.z);
    return player;
  }

  private static ItemStack fixtureGlider(String itemId) {
    var stack = stack(itemId, 1);
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("Storm wing"));
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(DYE, true));
    var profile = id("aeroscapes_reimagine:" + PROFILE);
    ModifierUtils.applyTierToStack(stack, profile, TieredNeoAPI.getTierAttribute(profile));
    return stack;
  }

  private static AttributeModifier modifier(
      String name, double amount, AttributeModifier.Operation op) {
    return new AttributeModifier(id(name), amount, op);
  }

  private static ItemStack stack(String name, int count) {
    var item = BuiltInRegistries.ITEM.get(id(name));
    require(item != Items.AIR, "Fixture item is missing: " + name);
    return new ItemStack(item, count);
  }

  private static void verifyGlider(ItemStack stack, String name) {
    verifyStack(stack, name, 1);
    require(stack.getHoverName().getString().equals("Storm wing"), "Glider name survived");
    require(
        stack.getOrDefault(DataComponents.DYED_COLOR, new DyedItemColor(0, false)).rgb() == DYE,
        "Glider dye survived");
    require(ReforgeProfiles.path(stack).equals(PROFILE), "Glider reforge survived");
  }

  private static void verifyStack(ItemStack stack, String name, int count) {
    require(
        BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id(name))
            && stack.getCount() == count,
        "Expected " + count + " of " + name + ", got " + stack);
  }

  private static ChestBlockEntity chest(ServerLevel level) {
    level.getChunkAt(CHEST);
    var blockEntity = level.getBlockEntity(CHEST);
    if (blockEntity instanceof ChestBlockEntity chest) return chest;
    throw new IllegalStateException("Unloaded fixture chest could not be loaded: " + CHEST);
  }

  private static CompoundTag savePlayer(ServerPlayer player) {
    return net.minecraft.nbt.NbtUtils.addCurrentDataVersion(
        player.saveWithoutId(new CompoundTag()));
  }

  private static void saveWorld(ServerLevel level) {
    level.getServer().saveAllChunks(true, true, true);
  }

  private static Path playerPath(ServerLevel level, UUID player) {
    return level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player + ".dat");
  }

  private static void writePlayer(ServerLevel level, UUID player, CompoundTag saved) {
    Path path = playerPath(level, player);
    try {
      Files.createDirectories(path.getParent());
      NbtIo.writeCompressed(saved, path);
    } catch (IOException failure) {
      throw new IllegalStateException("Could not write disposable fixture " + path, failure);
    }
  }

  private static CompoundTag readPlayer(ServerLevel level, UUID player) {
    Path path = playerPath(level, player);
    try {
      return NbtIo.readCompressed(path, NbtAccounter.create(1024 * 1024));
    } catch (IOException failure) {
      throw new IllegalStateException("Could not read disposable fixture " + path, failure);
    }
  }

  private static ResourceLocation id(String name) {
    return ResourceLocation.parse(name);
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
