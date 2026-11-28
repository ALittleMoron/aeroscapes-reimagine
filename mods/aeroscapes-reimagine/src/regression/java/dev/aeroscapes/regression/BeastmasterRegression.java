package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import dev.aeroscapes.equipment.combat.BeastmasterCompanions;
import dev.aeroscapes.equipment.combat.BeastmasterNetwork;
import dev.aeroscapes.magic.AbilityNetwork;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import dev.aeroscapes.travel.TravelIntegration;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import harmonised.pmmo.api.APIUtils;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneStyles;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.core.PlayerWaystoneManager;
import net.blay09.mods.waystones.core.WaystoneTeleportManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.api.Skill;
import org.athisworkshop.animalhusbandry.registry.ModAttachments;
import org.slf4j.Logger;

final class BeastmasterRegression {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final ResourceLocation RANGER =
      ResourceLocation.parse(ProgressionBridge.RANGER_CATEGORY);
  private static final String FOX = "beastmaster_fox";
  private static final String WOLF = "beastmaster_wolf";
  private static final String BEAR = "beastmaster_bear";
  private static final String RECALL = "beastmaster_recall";
  private static final String FOCUS = "beastmaster_focus_attack";

  private BeastmasterRegression() {}

  static void verify(ServerLevel level) {
    String reload = System.getProperty("aeroscapes.regression.beastmasterReload");
    if (reload != null) {
      verifyReload(level, reload);
      return;
    }
    var spawn = level.getSharedSpawnPos();
    int y = Math.min(spawn.getY() + 60, level.getMaxBuildHeight() - 12);
    var origin = new BlockPos(spawn.getX() + 96, y, spawn.getZ() + 96);
    var destination = origin.offset(48, 0, 0);
    platform(level, origin, 6, Blocks.GRASS_BLOCK);
    platform(level, destination, 6, Blocks.STONE);
    var clock = (ServerLevelData) level.getLevelData();
    long start = clock.getGameTime();
    try (var session =
        TestShipPlayerSession.create(
            level, UUID.randomUUID(), "BeastmasterFixture", at(origin), null)) {
      ServerPlayer player = session.player;
      ProgressionRegression.listPlayer(level, player, true);
      try {
        var magic = MagicData.getPlayerMagicData(player);
        magic.setServerPlayer(player);
        magic.getSyncedData();
        player.setGameMode(GameType.SURVIVAL);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        require(
            RaceIdentity.choose(
                player,
                Race.GOBLIN,
                0,
                CharacterClass.RANGER,
                "bow_stride",
                Profession.FARMER,
                "extra_harvest"),
            "Prepared summoning uses a survival character past the creation screen");
        verifyPurchase(session);
        verifyRoster(level, session);
        verifyCommands(level, session);
        verifyShipFollow(level, player, origin);
        verifyReplacement(session, clock, origin);
        verifyTravel(level, session, origin, destination, clock);
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
        require(BeastmasterCompanions.groupCount(player) == 0, "Death clears the saved group");
        // The Waystone lands the player north of the monument, where aiming south hits it.
        player.setPos(at(origin));
        verifyTamedWolfOrders(level, player, null);
      } finally {
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, player.damageSources().generic()));
        require(BeastmasterCompanions.groupCount(player) == 0, "Death clears the saved group");
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(player));
        ProgressionRegression.listPlayer(level, player, false);
      }
    } finally {
      clock.setGameTime(start);
    }
  }

  private static void verifyReload(ServerLevel level, String phase) {
    var file =
        level.getServer().getWorldPath(LevelResource.ROOT).resolve("beastmaster-regression.nbt");
    var manager = entityManager(level);
    try {
      if (phase.equals("save")) {
        var spawn = level.getSharedSpawnPos();
        int y = Math.min(spawn.getY() + 60, level.getMaxBuildHeight() - 12);
        var origin = new BlockPos((spawn.getX() & ~15) + 104, y, (spawn.getZ() & ~15) + 104);
        var data = new CompoundTag();
        data.put("temporary", saveCompanion(level, manager, origin, false));
        data.put("persistent", saveCompanion(level, manager, origin.east(96), true));
        NbtIo.writeCompressed(data, file);
      } else {
        require(phase.equals("load"), "Expected Beastmaster restart phase save or load");
        var data = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        waitForCompanionChunks(level, manager, data);
      }
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private static CompoundTag saveCompanion(
      ServerLevel level,
      PersistentEntitySectionManager<Entity> manager,
      BlockPos origin,
      boolean persistent) {
    platform(level, origin, 6, Blocks.GRASS_BLOCK);
    var chunk = new ChunkPos(origin);
    manager.updateChunkStatus(chunk, Visibility.TRACKED);
    var id = UUID.randomUUID();
    var name = persistent ? "PersistentKeeper" : "TemporaryKeeper";
    var data = new CompoundTag();
    ServerPlayer owner;
    Mob fox;
    try (var session = TestShipPlayerSession.create(level, id, name, at(origin), null)) {
      owner = session.player;
      var magic = MagicData.getPlayerMagicData(owner);
      magic.setServerPlayer(owner);
      magic.getSyncedData();
      owner.setGameMode(GameType.SURVIVAL);
      NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(owner));
      require(
          RaceIdentity.choose(
              owner,
              Race.GOBLIN,
              0,
              CharacterClass.RANGER,
              "bow_stride",
              Profession.FARMER,
              "extra_harvest"),
          "Restart fixture is past character creation");
      learn(owner, FOX);
      if (persistent) learn(owner, "beastmaster_persistence");
      summon(session, FOX, 1);
      fox = onlyCompanion(owner);
      var member = roster(session).members().getFirst();
      require((member.remainingTicks() == -1) == persistent, "Fixture duration is correct");
      require(
          rename(session, member.identity(), name).members().getFirst().name().equals(name),
          "Save a name against the roster identity");
      fox.setHealth(6);
      data.putUUID("owner", id);
      data.putUUID("entity", fox.getUUID());
      data.putUUID("member", member.identity());
      data.putLong("origin", origin.asLong());
      data.putLong("summoned_at", level.getGameTime());
      data.put("player", owner.saveWithoutId(new CompoundTag()));
      NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));
    }

    // A chunk stops tracking entities before giving them an unload removal reason.
    require(fox.getRemovalReason() == null, "The fox is still alive after logout");
    require(fox.chunkPosition().equals(chunk), "Unload the chunk actually containing the fox");
    manager.updateChunkStatus(chunk, Visibility.HIDDEN);
    require(fox.getRemovalReason() == null, "Tracking ended before native entity removal");
    require(
        BeastmasterCompanions.groupCount(owner) == 1,
        "Ending chunk tracking must retain the saved fox");
    return data;
  }

  private static void waitForCompanionChunks(
      ServerLevel level, PersistentEntitySectionManager<Entity> manager, CompoundTag data) {
    var temporary = data.getCompound("temporary");
    var persistent = data.getCompound("persistent");
    var chunks =
        List.of(
            new ChunkPos(BlockPos.of(temporary.getLong("origin"))),
            new ChunkPos(BlockPos.of(persistent.getLong("origin"))));
    for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, true);

    NeoForge.EVENT_BUS.addListener(
        ServerTickEvent.Post.class,
        new Consumer<ServerTickEvent.Post>() {
          private int waited;

          @Override
          public void accept(ServerTickEvent.Post event) {
            if (event.getServer() != level.getServer()) return;
            boolean loaded =
                chunks.stream().allMatch(chunk -> manager.areEntitiesLoaded(chunk.toLong()));
            if (!loaded && ++waited < 1_000) return;
            NeoForge.EVENT_BUS.unregister(this);
            try {
              require(loaded, "Native entity chunks did not load after restart");
              loadCompanion(level, temporary, false);
              loadCompanion(level, persistent, true);
              LOGGER.info("Beastmaster persistent and temporary companions restored after restart");
            } finally {
              for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false);
            }
          }
        });
  }

  private static void loadCompanion(ServerLevel level, CompoundTag data, boolean persistent) {
    var origin = BlockPos.of(data.getLong("origin"));
    var name = persistent ? "PersistentKeeper" : "TemporaryKeeper";
    try (var session =
        TestShipPlayerSession.create(
            level, data.getUUID("owner"), name, at(origin), data.getCompound("player"))) {
      var owner = session.player;
      NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(owner));
      require(BeastmasterCompanions.learned(owner, FOX), "The fox talent survived reconnect");
      require(BeastmasterCompanions.groupCount(owner) == 1, "The roster survived restart");
      BeastmasterCompanions.reconcile(owner);
      var fox = onlyCompanion(owner);
      var member = roster(session).members().getFirst();
      long elapsed = level.getGameTime() - data.getLong("summoned_at");
      require(
          fox.getUUID().equals(data.getUUID("entity"))
              && member.identity().equals(data.getUUID("member"))
              && fox.getName().getString().equals(name)
              && member.name().equals(name)
              && fox.getHealth() == 6
              && member.health() == 6,
          "Reopening the same world restores the same fox, name and health");
      require(elapsed >= 0 && elapsed < 1_200, "Restart fixture arrives before expiration");
      require(
          member.remainingTicks() == (persistent ? -1 : 1_200 - elapsed)
              && BeastmasterCompanions.cooldownTicks(owner, FOX) == 3_000 - elapsed,
          "Reopening retains the original lifetime and shared cooldown");
      NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(owner));
    }
  }

  @SuppressWarnings("unchecked")
  private static PersistentEntitySectionManager<Entity> entityManager(ServerLevel level) {
    try {
      var field = ServerLevel.class.getDeclaredField("entityManager");
      field.setAccessible(true);
      return (PersistentEntitySectionManager<Entity>) field.get(level);
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Access the native entity manager in the fixture", failure);
    }
  }

  private static void verifyPurchase(TestShipPlayerSession session) {
    var player = session.player;
    var provider = SkillsMod.getInstance();
    require(!BeastmasterCompanions.learned(player, FOX), "The first fox requires its talent");
    APIUtils.setLevel("ranger", player, 3);
    ProgressionBridge.sync(player);
    int spent = provider.getSpentPoints(player, RANGER).orElseThrow();
    provider.tryUnlockSkill(player, RANGER, FOX, false);
    require(
        provider.getSkillState(player, RANGER, FOX).orElseThrow() == Skill.State.UNLOCKED
            && provider.getSpentPoints(player, RANGER).orElseThrow() == spent + 1,
        "One ordinary Ranger point buys the first fox");
    learn(player, WOLF, BEAR);
    verifyModeFeedback(session);
    summon(session, FOX, 1);
    require(
        BeastmasterCompanions.cooldownTicks(player, WOLF) == 3_000,
        "A successful call starts the same 150-second timer for every species");
  }

  private static void verifyRoster(ServerLevel level, TestShipPlayerSession session) {
    var owner = session.player;
    var fox = onlyCompanion(owner);
    var status = roster(session).members().getFirst();
    require(
        status.identity().equals(BeastmasterCompanions.companionIdentity(fox))
            && status.species().equals("minecraft:fox")
            && status.health() == fox.getHealth()
            && status.maxHealth() == fox.getMaxHealth()
            && status.attackDamage() == 2
            && status.remainingTicks() == 1_200
            && status.food().stream().anyMatch(stack -> stack.is(Items.SWEET_BERRIES)),
        "The roster reports the live fox, its duration and its native food");

    var named = rename(session, status.identity(), "  Рыжик  ").members().getFirst();
    require(
        named.name().equals("Рыжик") && fox.getName().getString().equals("Рыжик"),
        "Naming a roster member updates that individual in the world");

    fox.setHealth(3);
    ProgressionRegression.listPlayer(level, owner, false);
    try (var other =
        TestShipPlayerSession.create(
            level, UUID.randomUUID(), "OtherKeeper", owner.position(), null)) {
      other.player.setGameMode(GameType.SURVIVAL);
      require(
          rename(other, status.identity(), "Other").members().isEmpty()
              && fox.getName().getString().equals("Рыжик"),
          "Another player cannot see or rename this fox");
      var foreignFood = new ItemStack(Items.SWEET_BERRIES, 2);
      feed(other.player, fox, foreignFood);
      require(foreignFood.getCount() == 2 && fox.getHealth() == 3, "Only the owner can feed");
    } finally {
      ProgressionRegression.listPlayer(level, owner, true);
    }
    var wrongFood = new ItemStack(Items.CARROT, 2);
    feed(owner, fox, wrongFood);
    require(wrongFood.getCount() == 2 && fox.getHealth() == 3, "Unsuitable food is preserved");
    var food = new ItemStack(Items.SWEET_BERRIES, 3);
    feed(owner, fox, food);
    require(
        food.getCount() == 2 && roster(session).members().getFirst().health() == 7,
        "A portion heals two hearts and the roster reports the new health");
    feed(owner, fox, food);
    feed(owner, fox, food);
    require(food.getCount() == 1 && fox.getHealth() == 10, "Healing stops at maximum health");
    require(
        rename(session, status.identity(), "").members().getFirst().name().isEmpty()
            && fox.getCustomName() == null,
        "Saving an empty name restores the species name");
  }

  private static BeastmasterNetwork.Snapshot roster(TestShipPlayerSession session) {
    session.receivePlayPayload(new BeastmasterNetwork.Request(), "1");
    return session.takePayload(BeastmasterNetwork.Snapshot.class);
  }

  private static BeastmasterNetwork.Snapshot rename(
      TestShipPlayerSession session, UUID identity, String name) {
    session.receivePlayPayload(new BeastmasterNetwork.Rename(identity, name), "1");
    return session.takePayload(BeastmasterNetwork.Snapshot.class);
  }

  private static void feed(ServerPlayer owner, Mob companion, ItemStack food) {
    var previous = owner.getMainHandItem();
    owner.setItemInHand(InteractionHand.MAIN_HAND, food);
    try {
      var event =
          new PlayerInteractEvent.EntityInteract(owner, InteractionHand.MAIN_HAND, companion);
      NeoForge.EVENT_BUS.post(event);
      require(event.isCanceled(), "Feeding never triggers the wild animal's usual interaction");
    } finally {
      owner.setItemInHand(InteractionHand.MAIN_HAND, previous);
    }
  }

  private static void verifyModeFeedback(TestShipPlayerSession session) {
    var player = session.player;
    player.setGameMode(GameType.CREATIVE);
    for (String species : List.of(FOX, WOLF, BEAR)) {
      cast(session, species);
      var entry =
          session.abilities().entries().stream()
              .filter(ability -> ability.id().equals("aeroscapes_reimagine:" + species))
              .findFirst()
              .orElseThrow();
      require(
          entry.level() == 1
              && !entry.usable()
              && entry.reason().equals("beastmaster_mode")
              && "beastmaster_mode".equals(session.takeAbilityReason())
              && BeastmasterCompanions.groupCount(player) == 0
              && BeastmasterCompanions.cooldownTicks(player, species) == 0,
          "The wheel and action bar explain the mode restriction for " + species);
    }
    player.setGameMode(GameType.ADVENTURE);
    require(BeastmasterCompanions.reason(player, FOX).isEmpty(), "Adventure retains companion use");
    player.setGameMode(GameType.SURVIVAL);
  }

  private static void verifyCommands(ServerLevel level, TestShipPlayerSession session) {
    var player = session.player;
    var fox = onlyCompanion(player);
    require(fox.getType() == EntityType.FOX, "The first call uses a native fox");
    var target = EntityType.ZOMBIE.create(level);
    require(target != null, "Hostile command target exists");
    target.setNoAi(true);
    target.setPos(player.position().add(0, 0, 4));
    require(level.addFreshEntity(target), "Add the hostile command target");
    try {
      long ranger = APIUtils.getXp("ranger", player);
      long combat = APIUtils.getXp("combat", player);
      require(fox.doHurtTarget(target), "Independent companion delivers a native melee hit");
      require(
          APIUtils.getXp("ranger", player) > ranger && APIUtils.getXp("combat", player) == combat,
          "An independent companion hit funds Ranger only");
      learn(player, RECALL, FOCUS);
      player.setXRot(0);
      player.setYRot(0);
    } finally {
      target.discard();
    }
    verifyWildFocus(level, session, fox);
    verifyTamedWolfOrders(level, player, fox);
  }

  private static void verifyWildFocus(
      ServerLevel level, TestShipPlayerSession session, Mob summon) {
    var player = session.player;
    var id = ResourceLocation.parse("hybrid_aquatic:coconut_crab");
    var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElseThrow();
    var crab = (Mob) type.create(level);
    var wolf = testWolf(level, player.getUUID(), player.position().add(2, 0, 0));
    var water = BlockPos.containing(player.getEyePosition()).south(3);
    var previous = level.getBlockState(water);
    try {
      placeFocusTarget(level, player, crab, 4);
      level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
      summon.tickCount = 10;
      NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(summon));
      require(
          summon.getTarget() == null && wolf.isOrderedToSit(),
          "A wild coconut crab does not trigger an autonomous attack");
      cast(session, FOCUS);
      require(
          session.takeAbilityReason() == null
              && summon.getTarget() == crab
              && wolf.getTarget() == crab
              && !wolf.isOrderedToSit(),
          "A deliberate focus orders both companions onto a wild coconut crab through water");
      summon.setTarget(null);
      wolf.setTarget(null);
      NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(summon));
      require(
          summon.getTarget() == crab && wolf.getTarget() == crab,
          "The deliberate wild-target order survives ordinary AI updates");

      var horse = EntityType.HORSE.create(level);
      require(horse != null, "Native horse exists");
      horse.setTamed(true);
      horse.setOwnerUUID(UUID.randomUUID());
      verifyProtectedFocus(level, player, summon, crab, horse);

      var mount = EntityType.PIG.create(level);
      require(mount != null, "Native saddleable pig exists");
      mount.equipSaddle(new ItemStack(Items.SADDLE), null);
      verifyProtectedFocus(level, player, summon, crab, mount);

      var livestock = EntityType.COW.create(level);
      require(livestock != null, "Native livestock exists");
      var care = ModAttachments.getCareData(livestock);
      care.isDomesticated = true;
      ModAttachments.setCareData(livestock, care);
      verifyProtectedFocus(level, player, summon, crab, livestock);
      verifyProtectedFocus(level, player, summon, crab, EntityType.VILLAGER.create(level));
      require(
          BeastmasterCompanions.activate(player, RECALL), "Recall breaks off a wild-target order");
    } finally {
      level.setBlockAndUpdate(water, previous);
      if (crab != null) crab.discard();
      wolf.discard();
    }
  }

  private static void verifyProtectedFocus(
      ServerLevel level, ServerPlayer player, Mob summon, Mob previous, Mob protectedTarget) {
    placeFocusTarget(level, player, protectedTarget, 2);
    try {
      require(
          "beastmaster_protected_target".equals(BeastmasterCompanions.reason(player, FOCUS))
              && !BeastmasterCompanions.activate(player, FOCUS)
              && summon.getTarget() == previous,
          "The order reports a protected target without changing the active order: "
              + protectedTarget.getType());
    } finally {
      protectedTarget.discard();
    }
  }

  private static void placeFocusTarget(
      ServerLevel level, ServerPlayer player, Mob target, double distance) {
    require(target != null, "The focus target exists");
    target.setNoAi(true);
    target.setPos(player.getEyePosition().add(0, -target.getBbHeight() * 0.5, distance));
    require(level.addFreshEntity(target), "Add the focus target: " + target.getType());
  }

  private static void verifyShipFollow(ServerLevel level, ServerPlayer player, BlockPos origin) {
    var fox = onlyCompanion(player);
    var shore = at(origin);
    var deck = shore.add(8, 44, 0);
    var pose = new Pose3d();
    pose.position().set(deck.x, deck.y, deck.z);
    var container = SubLevelContainer.getContainer(level);
    var ship = container.allocateNewSubLevel(pose);
    var standing = testWolf(level, player.getUUID(), deck.add(1, 0, 0));
    standing.setOrderedToSit(false);
    standing.setInSittingPose(false);
    var seated = testWolf(level, player.getUUID(), deck.add(2, 0, 0));
    var foreign = testWolf(level, UUID.randomUUID(), deck.add(3, 0, 0));
    foreign.setOrderedToSit(false);
    foreign.setInSittingPose(false);
    var animals = List.of(fox, standing, seated, foreign);
    var rider = (EntityMovementExtension) player;
    var wolfHealth = standing.getHealth();
    var foxHealth = fox.getHealth();
    var foxName = fox.getCustomName();
    var foxIdentity = BeastmasterCompanions.companionIdentity(fox);
    var occluded = new HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
    try {
      player.setPos(deck);
      rider.sable$setTrackingSubLevel(ship);
      fox.setPos(deck.add(-1, 0, 0));
      for (Mob mob : animals) {
        ((EntityMovementExtension) mob).sable$setTrackingSubLevel(ship);
        mob.tickCount = 10;
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(mob));
      }
      wanderToShore(player, shore.add(3, 20, 0), false, animals);
      require(
          fox.distanceToSqr(deck) < 4,
          "A player still in the air does not pull companions off deck");
      var center = BlockPos.containing(shore);
      for (var block : BlockPos.betweenClosed(center.offset(-3, 0, -3), center.offset(3, 0, 3))) {
        if (block.equals(center)) continue;
        occluded.put(block.immutable(), level.getBlockState(block));
        level.setBlockAndUpdate(block, Blocks.WATER.defaultBlockState());
      }
      wanderToShore(player, shore, true, animals);
      require(fox.distanceToSqr(deck) < 4, "A waterlogged shore cannot accept a land companion");
      occluded
          .keySet()
          .forEach(block -> level.setBlockAndUpdate(block, Blocks.FIRE.defaultBlockState()));
      wanderToShore(player, shore, true, animals);
      require(fox.distanceToSqr(deck) < 4, "A hazardous shore cannot accept a land companion");
      occluded.forEach(
          (block, original) ->
              level.setBlockAndUpdate(
                  block,
                  block.getX() == center.getX() ? original : Blocks.WATER.defaultBlockState()));
      var fireEdge =
          occluded.keySet().stream().filter(block -> block.getX() == center.getX() + 1).toList();
      fireEdge.forEach(block -> level.setBlockAndUpdate(block, Blocks.FIRE.defaultBlockState()));
      wanderToShore(player, shore, true, animals);
      require(
          fox.distanceToSqr(deck) < 4, "Water beside a pier cannot mask fire on the other side");
      fireEdge.forEach(block -> level.setBlockAndUpdate(block, Blocks.WATER.defaultBlockState()));
      wanderToShore(player, shore, true, animals);
      require(
          fox.distanceToSqr(shore) <= 25 && standing.distanceToSqr(shore) <= 25,
          "Observed deck companions reach a dry water-bordered pier after retry");
      require(
          ((EntityMovementExtension) fox).sable$getTrackingSubLevel() == null
              && ((EntityMovementExtension) standing).sable$getTrackingSubLevel() == null,
          "Shore companions are detached from the ship frame");
      require(
          fox.getHealth() == foxHealth
              && standing.getHealth() == wolfHealth
              && java.util.Objects.equals(foxName, fox.getCustomName())
              && java.util.Objects.equals(
                  foxIdentity, BeastmasterCompanions.companionIdentity(fox)),
          "The same living named injured companions are relocated without replacement");
      require(
          seated.isOrderedToSit()
              && seated.distanceToSqr(deck) < 8
              && foreign.distanceToSqr(deck) < 12,
          "A seated owned wolf and an unrelated standing wolf remain aboard");
      player.setPos(deck);
      rider.sable$setTrackingSubLevel(ship);
      standing.setPos(deck.add(1, 0, 0));
      ((EntityMovementExtension) standing).sable$setTrackingSubLevel(ship);
      NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(standing));
      NeoForge.EVENT_BUS.post(
          new EntityTeleportEvent.TeleportCommand(player, shore.x, shore.y, shore.z));
      wanderToShore(player, shore, true, List.of(standing));
      require(
          standing.distanceToSqr(deck) < 4, "Teleporting off a deck does not recruit a follower");
    } finally {
      occluded.forEach(level::setBlockAndUpdate);
      rider.sable$setTrackingSubLevel(null);
      rider.sable$setLastTrackingSubLevelID(null);
      for (Mob mob : animals) {
        var movement = (EntityMovementExtension) mob;
        movement.sable$setTrackingSubLevel(null);
        movement.sable$setLastTrackingSubLevelID(null);
      }
      standing.discard();
      seated.discard();
      foreign.discard();
      container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
      player.setPos(shore);
    }
  }

  private static void wanderToShore(
      ServerPlayer player, Vec3 position, boolean grounded, List<Mob> animals) {
    ((EntityMovementExtension) player).sable$setTrackingSubLevel(null);
    player.setPos(position);
    player.setOnGround(grounded);
    for (Mob mob : animals) NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(mob));
  }

  private static void verifyTamedWolfOrders(ServerLevel level, ServerPlayer player, Mob summon) {
    player.setXRot(0);
    player.setYRot(0);
    player.yRotO = 180;
    var origin = player.position();
    var eye = player.getEyePosition();
    var beyondTarget = eye.add(0, 0, 5);
    var nearby = testWolf(level, player.getUUID(), eye.add(0, -0.4, 2));
    var distant = testWolf(level, player.getUUID(), origin.add(34, 0, 0));
    var foreign = testWolf(level, UUID.randomUUID(), origin.add(2, 0, 0));
    var target = EntityType.ZOMBIE.create(level);
    require(target != null, "Hostile command target exists");
    target.setNoAi(true);
    target.setPos(origin.add(0, 0, 4));
    require(level.addFreshEntity(target), "Add the hostile command target");
    var wall = BlockPos.containing(eye).south(3);
    var oldWall = level.getBlockState(wall);
    try {
      require(
          level
                      .clip(
                          new ClipContext(
                              eye,
                              beyondTarget,
                              ClipContext.Block.COLLIDER,
                              ClipContext.Fluid.NONE,
                              player))
                      .getType()
                  == HitResult.Type.MISS
              && nearby.getBoundingBox().clip(eye, beyondTarget).isPresent()
              && target.getBoundingBox().clip(eye, beyondTarget).isPresent(),
          "The focus lane is clear through the owned wolf and the hostile target");
      level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
      require(
          !BeastmasterCompanions.activate(player, FOCUS) && nearby.isOrderedToSit(),
          "A solid obstruction refuses the attack and leaves the nearby wolf sitting");
      level.setBlockAndUpdate(wall, oldWall);
      require(
          BeastmasterCompanions.activate(player, FOCUS),
          "Focus uses the current aim even with an owned wolf directly in front");
      require(
          nearby.getTarget() == target && !nearby.isOrderedToSit() && !nearby.isInSittingPose(),
          "Focus puts a nearby tamed wolf on its feet and assigns the hostile target");
      if (summon != null) require(summon.getTarget() == target, "Focus orders the living summon");
      require(
          distant.isOrderedToSit() && foreign.isOrderedToSit(),
          "Distance and ownership protect wolves from the attack order");
      require(BeastmasterCompanions.activate(player, RECALL), "Recall works while aiming at a foe");
      require(
          nearby.getTarget() == null && !nearby.isOrderedToSit() && !nearby.isInSittingPose(),
          "Recall ends pursuit and keeps the commanded wolf standing");
      if (summon != null) require(summon.getTarget() == null, "Recall disengages the summon");
      require(
          distant.isOrderedToSit() && foreign.isOrderedToSit(),
          "Distance and ownership protect wolves from the recall order");
    } finally {
      level.setBlockAndUpdate(wall, oldWall);
      target.discard();
      nearby.discard();
      distant.discard();
      foreign.discard();
    }
  }

  private static Wolf testWolf(ServerLevel level, UUID owner, Vec3 position) {
    var wolf = EntityType.WOLF.create(level);
    require(wolf != null, "Native tameable wolf exists");
    level.getChunkAt(BlockPos.containing(position));
    wolf.setPos(position);
    wolf.setOwnerUUID(owner);
    wolf.setTame(true, false);
    wolf.setOrderedToSit(true);
    wolf.setInSittingPose(true);
    require(level.addFreshEntity(wolf), "Add the sitting wolf");
    return wolf;
  }

  private static void verifyReplacement(
      TestShipPlayerSession session, ServerLevelData clock, BlockPos origin) {
    var player = session.player;
    var original = onlyCompanion(player);
    learn(player, WOLF, BEAR, "beastmaster_persistence", "beastmaster_fox_count");
    clock.setGameTime(clock.getGameTime() + 3_001);
    summon(session, FOX, 3);
    require(original.isRemoved(), "A successful repeat removes the old group");
    List<Mob> foxes = companions(player);
    require(foxes.size() == 3, "Only the trained fox group is present");
    var middle = roster(session).members().get(1).identity();
    var renamed = rename(session, middle, "Scout").members();
    require(
        renamed.get(1).name().equals("Scout")
            && renamed.getFirst().name().isEmpty()
            && renamed.getLast().name().isEmpty(),
        "Naming one group member leaves the others unchanged");

    clock.setGameTime(clock.getGameTime() + 3_001);
    player.setPos(at(origin).add(16, 9, 0));
    cast(session, WOLF);
    require(
        "beastmaster_no_space".equals(session.takeAbilityReason()),
        "The server reports nearby terrain cannot fit the group");
    require(
        BeastmasterCompanions.groupCount(player) == 3
            && foxes.stream().noneMatch(Mob::isRemoved)
            && BeastmasterCompanions.cooldownTicks(player, FOX) == 0,
        "A failed call preserves the old animals and spends no cooldown");
    player.setPos(at(origin));
    verifySpawnRefusal(session, foxes);
    summon(session, WOLF, 1);
    require(
        foxes.stream().allMatch(Mob::isRemoved)
            && onlyCompanion(player).getType() == EntityType.WOLF,
        "The first wolf replaces every fox and starts at one");

    learn(player, "beastmaster_wolf_count", "beastmaster_cooldown");
    clock.setGameTime(clock.getGameTime() + 1_000);
    session.receivePlayPayload(new AbilityNetwork.Edit(1, 1, "aeroscapes_reimagine:" + WOLF), "6");
    session.receivePlayPayload(new AbilityNetwork.Select(1, 1, 2), "6");
    var moved = ability(session, WOLF);
    require(
        moved.cooldownTicks() == 2_000 && moved.cooldownDurationTicks() == 3_000,
        "Moving to another wheel retains the running cooldown and its original total");
    clock.setGameTime(clock.getGameTime() + 2_001);
    summon(session, WOLF, 2);
    var trained = ability(session, WOLF);
    require(
        trained.cooldownTicks() == 2_400 && trained.cooldownDurationTicks() == 2_400,
        "A new trained cast uses the shared 120-second cooldown");
    clock.setGameTime(clock.getGameTime() + 2_401);
    summon(session, BEAR, 1);
    require(
        BuiltInRegistries.ENTITY_TYPE
            .getKey(onlyCompanion(player).getType())
            .equals(ResourceLocation.parse("naturalist:bear")),
        "The strongest group includes exactly one native brown bear");
  }

  private static void verifySpawnRefusal(TestShipPlayerSession session, List<Mob> foxes) {
    var player = session.player;
    Consumer<EntityJoinLevelEvent> rejectWolf =
        event -> {
          if (event.getLevel() == player.level() && event.getEntity().getType() == EntityType.WOLF)
            event.setCanceled(true);
        };
    NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, rejectWolf);
    try {
      cast(session, WOLF);
      require(
          "beastmaster_spawn_refused".equals(session.takeAbilityReason())
              && BeastmasterCompanions.groupCount(player) == 3
              && foxes.stream().noneMatch(Mob::isRemoved)
              && BeastmasterCompanions.cooldownTicks(player, WOLF) == 0,
          "The world refusal has its own feedback and keeps the existing group and timer");
    } finally {
      NeoForge.EVENT_BUS.unregister(rejectWolf);
    }
  }

  private static void verifyTravel(
      ServerLevel level,
      TestShipPlayerSession session,
      BlockPos origin,
      BlockPos destination,
      ServerLevelData clock) {
    ServerPlayer player = session.player;
    var source = WaystonesAPI.placeWaystone(level, origin, WaystoneStyles.DEFAULT).orElseThrow();
    var target = WaystonesAPI.placeWaystone(level, destination, WaystoneStyles.MOSSY).orElseThrow();
    player.getInventory().add(new ItemStack(TravelIntegration.WAYSTONE_SIGIL.get(), 2));
    player.setPos(at(destination));
    PlayerWaystoneManager.activateWaystone(player, target);
    player.setPos(at(origin));
    PlayerWaystoneManager.activateWaystone(player, source);

    var bear = onlyCompanion(player);
    var identity = BeastmasterCompanions.companionIdentity(bear);
    require(identity != null, "The live bear has a stable companion identity");
    var bearStatus = rename(session, identity, "Bruno").members().getFirst();
    require(
        bearStatus.remainingTicks() < 0
            && bearStatus.food().stream().anyMatch(stack -> stack.is(Items.HONEYCOMB)),
        "The permanent bear shows its own food and no expiry");
    bear.setHealth(bear.getMaxHealth() / 2);
    float health = bear.getHealth();
    int cooldown = BeastmasterCompanions.cooldownTicks(player, BEAR);
    long beforePayment = TravelIntegration.experiencePoints(player);
    require(!travel(player, source, target), "Travel without payment is rejected");
    require(
        onlyCompanion(player) == bear
            && TravelIntegration.experiencePoints(player) == beforePayment,
        "A failed trip preserves the existing companion and experience");

    player.giveExperiencePoints(120);
    require(travel(player, source, target), "Physical paid travel succeeds");
    session.acknowledgeTeleport();
    require(TravelIntegration.experiencePoints(player) == beforePayment, "Travel charges 120 XP");
    var arrived = onlyCompanion(player);
    require(
        identity.equals(BeastmasterCompanions.companionIdentity(arrived))
            && arrived.distanceTo(player) <= 6
            && arrived.getHealth() == health
            && arrived.getName().getString().equals("Bruno")
            && BeastmasterCompanions.cooldownTicks(player, BEAR) == cooldown,
        "Paid travel preserves the living companion, its health and the running clock");

    narrowLanding(level, origin);
    player.setPos(at(destination));
    player.giveExperiencePoints(120);
    require(travel(player, target, source), "Player can return when the bear cannot land");
    session.acknowledgeTeleport();
    require(
        BeastmasterCompanions.pending(player)
            && BeastmasterCompanions.groupCount(player) == 1
            && companions(player).isEmpty(),
        "Blocked arrival leaves the existing bear pending without a second live copy");
    platform(level, origin, 6, Blocks.STONE);
    clock.setGameTime(clock.getGameTime() + 10);
    player.tickCount += 10 - player.tickCount % 10;
    NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    var returned = onlyCompanion(player);
    require(
        identity.equals(BeastmasterCompanions.companionIdentity(returned))
            && returned.getHealth() == health
            && !BeastmasterCompanions.pending(player),
        "The same wounded bear arrives once the destination is safe");
    require(
        BeastmasterCompanions.cooldownTicks(player, BEAR) == cooldown - 10,
        "The pending trip leaves the shared cooldown running");
  }

  private static boolean travel(ServerPlayer player, Waystone source, Waystone target) {
    return WaystoneTeleportManager.tryTeleport(WaystonesRegression.context(player, source, target))
        .isSuccessful();
  }

  private static AbilityNetwork.Entry ability(TestShipPlayerSession session, String node) {
    return session.abilities().entries().stream()
        .filter(entry -> entry.id().equals("aeroscapes_reimagine:" + node))
        .findFirst()
        .orElseThrow();
  }

  private static void cast(TestShipPlayerSession session, String species) {
    String id = "aeroscapes_reimagine:" + species;
    session.receivePlayPayload(new AbilityNetwork.Edit(0, 0, id), "6");
    session.receivePlayPayload(new AbilityNetwork.Select(0, 0, 1), "6");
    session.takeAbilityReason();
    session.receivePlayPayload(new AbilityNetwork.Cast(), "6");
  }

  private static void summon(TestShipPlayerSession session, String species, int count) {
    cast(session, species);
    String refusal = session.takeAbilityReason();
    require(
        refusal == null && BeastmasterCompanions.groupCount(session.player) == count,
        "Expected " + count + " " + species + " after a prepared cast. Refusal " + refusal);
  }

  private static void learn(ServerPlayer player, String... nodes) {
    for (String node : nodes) SkillsMod.getInstance().tryUnlockSkill(player, RANGER, node, true);
  }

  private static List<Mob> companions(ServerPlayer player) {
    return player
        .serverLevel()
        .getEntitiesOfClass(
            Mob.class,
            player.getBoundingBox().inflate(24),
            mob -> BeastmasterCompanions.isCompanionOf(mob, player));
  }

  private static Mob onlyCompanion(ServerPlayer player) {
    var group = companions(player);
    require(group.size() == 1, "Exactly one living companion is near the player: " + group.size());
    return group.getFirst();
  }

  private static Vec3 at(BlockPos stone) {
    return Vec3.atBottomCenterOf(stone.south());
  }

  private static void platform(ServerLevel level, BlockPos stone, int radius, Block ground) {
    for (BlockPos pos :
        BlockPos.betweenClosed(
            stone.offset(-radius, -1, -radius), stone.offset(radius, 3, radius))) {
      if (pos.equals(stone) || pos.equals(stone.above())) continue;
      level.setBlockAndUpdate(
          pos, (pos.getY() < stone.getY() ? ground : Blocks.AIR).defaultBlockState());
    }
  }

  private static void narrowLanding(ServerLevel level, BlockPos stone) {
    for (BlockPos pos : BlockPos.betweenClosed(stone.offset(-6, -3, -6), stone.offset(6, -1, 6))) {
      if (pos.equals(stone.below()) || pos.equals(stone.south().below())) continue;
      level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
