package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import de.maxhenkel.corpse.entities.CorpseEntity;
import de.maxhenkel.corpse.gui.Guis;
import de.maxhenkel.corpse.gui.ITransferrable;
import dev.aeroscapes.equipment.combat.MartialTechnique;
import dev.aeroscapes.equipment.combat.MartialTechniques;
import dev.aeroscapes.equipment.expedition.ExceptionalAccessory;
import dev.aeroscapes.magic.PreparedAbilities;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import harmonised.pmmo.api.APIUtils;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.api.Skill;
import top.theillusivec4.curios.api.CuriosApi;
import xaero.lib.common.player.ServerPlayerData;

final class PlayerRecoveryRegression {
  private static final ResourceLocation COMBAT =
      ResourceLocation.parse(ProgressionBridge.COMBAT_CATEGORY);
  private static final MartialTechnique ABILITY = MartialTechnique.SHIELD_SHOVE;
  private static final int PRACTICE_LEVEL = 8;
  private final ServerLevel level;
  private final boolean baseline;
  private final ServerSubLevel ship;
  private final Vec3 localDeck;
  private final Vec3 launchPosition;
  private int ticks;
  private PendingRecovery shipRecovery;

  private record PendingRecovery(
      UUID owner, String name, CompoundTag playerData, CorpseEntity body) {}

  private PlayerRecoveryRegression(ServerLevel level, boolean baseline) {
    this.level = level;
    this.baseline = baseline;
    var block = new BlockPos(32, 275, 32);
    level.setBlockAndUpdate(block, Blocks.OAK_PLANKS.defaultBlockState());
    ship =
        SubLevelAssemblyHelper.assembleBlocks(
            level, block, List.of(block), new BoundingBox3i(32, 275, 32, 33, 276, 33));
    SubLevelContainer.getContainer(level)
        .addForceLoadTicket(ship, SubLevelLoadingTicketType.COMMAND_FORCED, Unit.INSTANCE);
    var bounds = ship.getPlot().getBoundingBox();
    localDeck = new Vec3(bounds.minX() + .5, bounds.minY() + 1.01, bounds.minZ() + .5);
    launchPosition = ship.logicalPose().transformPosition(localDeck);
  }

  static void start(ServerLevel level, boolean baseline) {
    NeoForge.EVENT_BUS.addListener(new PlayerRecoveryRegression(level, baseline)::tick);
  }

  private void tick(ServerTickEvent.Post event) {
    if (event.getServer() != level.getServer()) return;
    ++ticks;
    if (ticks == 20) {
      var spawn = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
      recover(checkDeath("RecoveryVoid", spawn, null), null, false);
      recover(checkDeath("RecoveryOccupied", spawn, null), null, true);
      recoverWithFullInventory(checkDeath("RecoveryOverflow", spawn, null));
      require(
          ship.logicalPose().transformPosition(localDeck).distanceToSqr(launchPosition) > .25,
          "Ship must be moving before the shipboard death");
      shipRecovery =
          checkDeath("RecoveryShip", ship.logicalPose().transformPosition(localDeck), ship);
    } else if (ticks == 40) {
      try {
        recover(shipRecovery, ship, false);
        LogUtils.getLogger()
            .info("Player recovery {} completed", baseline ? "baseline" : "regression");
      } finally {
        SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
      }
    }
  }

  private PendingRecovery checkDeath(String name, Vec3 start, ServerSubLevel boarded) {
    require(!level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY), "Death drops enabled");
    var uuid = UUID.randomUUID();
    Item curio = ExceptionalAccessory.FROSTWAVE.item();
    Item cosmetic = ExceptionalAccessory.INVISIBILITY.item();
    require(curio != Items.AIR && cosmetic != Items.AIR, "Missing fixture curios");
    CompoundTag respawned;
    CorpseEntity corpse;
    try (var session = TestShipPlayerSession.create(level, uuid, name, start, null)) {
      var player = session.player;
      ProgressionRegression.listPlayer(level, player, true);
      try {
        player.setGameMode(GameType.SURVIVAL);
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
            "Character creation completes before taking damage");
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(Items.STICK, 17));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH, 5));
        var handler = CuriosApi.getCuriosInventory(player).orElseThrow();
        handler.setEquippedCurio("ring", 0, new ItemStack(curio));
        handler
            .getStacksHandler("ring")
            .orElseThrow()
            .getCosmeticStacks()
            .setStackInSlot(0, new ItemStack(cosmetic));
        require(handler.findFirstCurio(curio).isPresent(), "The extra-slot item is equipped");
        APIUtils.setLevel("combat", player, PRACTICE_LEVEL);
        ProgressionBridge.sync(player);
        var skills = SkillsMod.getInstance();
        skills.tryUnlockSkill(player, COMBAT, "shield_handling", false);
        skills.tryUnlockSkill(player, COMBAT, "shield_shove", false);
        PreparedAbilities.edit(player, 0, ABILITY.id());
        checkProgression(player);
        if (boarded == null) {
          player.setPos(start.x + 12, level.getMinBuildHeight() - 80, start.z);
        } else {
          ((EntityMovementExtension) player).sable$setTrackingSubLevel(boarded);
          require(
              Sable.HELPER.getTrackingOrVehicleSubLevel(player) == boarded, "Boarded moving ship");
        }
        var source =
            boarded == null
                ? player.damageSources().fellOutOfWorld()
                : player.damageSources().genericKill();
        player.setHealth(1);
        if (!player.hurt(source, 4) || !player.isDeadOrDying()) {
          LogUtils.getLogger()
              .info(
                  "Fixture damage left {} HP with invulnerable={}; invoking native die with {}",
                  player.getHealth(),
                  player.isInvulnerableTo(source),
                  source.typeHolder().unwrapKey());
          player.setHealth(0);
          player.die(source);
        }
        require(player.getInventory().isEmpty(), "Vanilla inventory left the dead player");
        corpse = findCorpse(uuid);
        require(corpse != null, "Corpse did not create a recovery entity");
        require(
            corpse.getDeath().getMainInventory().stream()
                .anyMatch(stack -> stack.is(Items.STICK) && stack.getCount() == 17),
            "Corpse stores the original inventory");
        require(
            corpse.getDeath().getAdditionalItems().stream()
                    .filter(stack -> stack.is(curio))
                    .mapToInt(ItemStack::getCount)
                    .sum()
                == 1,
            "Corpse stores the Curio once");
        require(
            corpse.getDeath().getAdditionalItems().stream()
                    .filter(stack -> stack.is(cosmetic))
                    .mapToInt(ItemStack::getCount)
                    .sum()
                == 1,
            "Corpse stores the cosmetic Curio once");
        LogUtils.getLogger()
            .info(
                "Corpse fixture {} captured at {} with curio and main inventory",
                name,
                corpse.position());
        // The embedded session skips the normal login that initializes Xaero's clone data.
        ServerPlayerData.get(player);
        var connection = player.connection;
        connection.handleClientCommand(
            new ServerboundClientCommandPacket(
                ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        var respawn = connection.player;
        require(respawn != player && respawn.isAlive(), "Native respawn replaced the dead player");
        try {
          checkProgression(respawn);
          assertEmptyCurio(respawn, curio);
          respawned = respawn.saveWithoutId(new CompoundTag());
        } finally {
          ProgressionRegression.listPlayer(level, respawn, false);
          respawn.serverLevel().removePlayerImmediately(respawn, Entity.RemovalReason.DISCARDED);
        }
      } finally {
        ProgressionRegression.listPlayer(level, player, false);
      }
    }
    return new PendingRecovery(uuid, name, respawned, corpse);
  }

  private void recover(PendingRecovery pending, ServerSubLevel boarded, boolean occupied) {
    var corpse = pending.body();
    require(corpse.isAlive(), "Body remains in the world until recovery");
    Item curio = ExceptionalAccessory.FROSTWAVE.item();
    var shipAtCorpse = Sable.HELPER.getContaining(level, corpse.position());
    LogUtils.getLogger()
        .info(
            "Corpse fixture {} body={} ship={} inventory={} additional={}",
            pending.name(),
            corpse.position(),
            shipAtCorpse == boarded && boarded != null,
            corpse.getDeath().getMainInventory().stream()
                .filter(stack -> !stack.isEmpty())
                .toList(),
            corpse.getDeath().getAdditionalItems());
    if (!baseline) {
      if (boarded == null) {
        require(
            corpse.getY() > level.getMinBuildHeight(), "Void recovery must clear the world floor");
      } else {
        require(shipAtCorpse == boarded, "Body follows the ship in plot coordinates");
        require(
            corpse.position().distanceToSqr(localDeck) < 1,
            "Body stayed on the deck while the ship moved");
      }
    }
    var recoverySpot =
        boarded != null && shipAtCorpse == boarded
            ? boarded.logicalPose().transformPosition(corpse.position())
            : corpse.position();
    try (var returning =
        TestShipPlayerSession.create(
            level, pending.owner(), pending.name(), recoverySpot, pending.playerData())) {
      var player = returning.player;
      checkProgression(player);
      assertEmptyCurio(player, curio);
      require(
          countItems(player, curio).equals(List.of(0, 0, 0, 0)),
          "Respawn and reconnect do not duplicate corpse inventory");
      var handler = CuriosApi.getCuriosInventory(player).orElseThrow();
      var ring = handler.getStacksHandler("ring").orElseThrow();
      Item cosmetic = ExceptionalAccessory.INVISIBILITY.item();
      require(
          ring.getCosmeticStacks().getStackInSlot(0).isEmpty(),
          "Cosmetic slot is empty after respawn");
      if (occupied) handler.setEquippedCurio("ring", 0, new ItemStack(cosmetic));
      transfer(corpse, player);
      var expected = List.of(17, 1, 5, occupied ? 1 : 0);
      require(
          ring.getStacks().getStackInSlot(0).is(occupied ? cosmetic : curio)
              && ring.getCosmeticStacks().getStackInSlot(0).is(cosmetic)
              && countItems(player, curio).equals(expected)
              && player.getInventory().countItem(cosmetic) == 0,
          "Transfer restores ordinary and cosmetic slots with inventory fallback for an occupied"
              + " slot");
      transfer(corpse, player);
      require(
          corpse.isEmpty() && countItems(player, curio).equals(expected),
          "Reopening an emptied body cannot duplicate items");
      corpse.discard();
    }
  }

  private static void assertEmptyCurio(ServerPlayer player, Item curio) {
    require(
        CuriosApi.getCuriosInventory(player).orElseThrow().findFirstCurio(curio).isEmpty(),
        "The recoverable ring is not also equipped after returning");
  }

  private void recoverWithFullInventory(PendingRecovery pending) {
    var saved = pending.body().saveWithoutId(new CompoundTag());
    pending.body().discard();
    var corpse = new CorpseEntity(level);
    corpse.load(saved);
    require(level.addFreshEntity(corpse), "The saved recovery body can be loaded");
    try (var returning =
        TestShipPlayerSession.create(
            level, pending.owner(), pending.name(), corpse.position(), pending.playerData())) {
      var player = returning.player;
      player.setGameMode(GameType.SURVIVAL);
      var inventory = player.getInventory();
      Item recovered = ExceptionalAccessory.FROSTWAVE.item();
      Item occupant = ExceptionalAccessory.INVISIBILITY.item();
      var curios = CuriosApi.getCuriosInventory(player).orElseThrow();
      curios.setEquippedCurio("ring", 0, new ItemStack(occupant));
      for (int slot = 0; slot < inventory.items.size(); slot++)
        inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
      require(inventory.getFreeSlot() < 0, "Recovery fixture main inventory is full");
      var nearby = player.getBoundingBox().inflate(8);
      int dropsBefore =
          level
              .getEntitiesOfClass(ItemEntity.class, nearby, item -> item.getItem().is(recovered))
              .size();
      transfer(corpse, player);
      var onBody = corpse.getDeath().getAdditionalItems();
      var ring = curios.getStacksHandler("ring").orElseThrow().getStacks().getStackInSlot(0);
      int dropsAfter =
          level
              .getEntitiesOfClass(ItemEntity.class, nearby, item -> item.getItem().is(recovered))
              .size();
      int inInventory = inventory.countItem(recovered);
      LogUtils.getLogger()
          .info(
              "Full recovery inventory: body={}, occupant={}, carried={}, new drops={}, free={}",
              onBody,
              ring,
              inInventory,
              dropsAfter - dropsBefore,
              inventory.getFreeSlot());
      require(
          onBody.stream().filter(stack -> stack.is(recovered)).mapToInt(ItemStack::getCount).sum()
                  == 1
              && ring.is(occupant)
              && inInventory == 0
              && dropsAfter == dropsBefore,
          "An occupied Curio from a saved body remains on the body while inventory is full");
      inventory.setItem(0, ItemStack.EMPTY);
      transfer(corpse, player);
      require(
          inventory.countItem(recovered) == 1
              && curios.findFirstCurio(occupant).isPresent()
              && onBody.stream().noneMatch(stack -> stack.is(recovered)),
          "The occupied Curio is recovered exactly once when inventory has room");
    } finally {
      corpse.discard();
    }
  }

  private static List<Integer> countItems(ServerPlayer player, Item curio) {
    var inventory = player.getInventory();
    return List.of(
        inventory.countItem(Items.STICK),
        inventory.countItem(Items.IRON_CHESTPLATE),
        inventory.countItem(Items.TORCH),
        inventory.countItem(curio));
  }

  private CorpseEntity findCorpse(UUID uuid) {
    for (Entity entity : level.getAllEntities()) {
      if (entity instanceof CorpseEntity corpse
          && corpse.getCorpseUUID().filter(uuid::equals).isPresent()) return corpse;
    }
    return null;
  }

  private static void transfer(CorpseEntity corpse, ServerPlayer player) {
    player.connection.handleInteract(
        ServerboundInteractPacket.createInteractionPacket(
            corpse, false, InteractionHand.MAIN_HAND));
    require(
        player.containerMenu instanceof ITransferrable && player.containerMenu.stillValid(player),
        "Corpse opens its ordinary menu within reach");
    ((ITransferrable) player.containerMenu).transferItems();
    Guis.openAdditionalItems(player, corpse, true, false);
    require(player.containerMenu instanceof ITransferrable, "Corpse opens its additional items");
    ((ITransferrable) player.containerMenu).transferItems();
    player.doCloseContainer();
  }

  private static void checkProgression(ServerPlayer player) {
    require(APIUtils.getLevel("combat", player) == PRACTICE_LEVEL, "Combat skill level persists");
    require(
        SkillsMod.getInstance().getSkillState(player, COMBAT, "shield_shove").orElseThrow()
            == Skill.State.UNLOCKED,
        "Learned talent persists");
    require(
        MartialTechniques.learned(player, ABILITY)
            && PreparedAbilities.preparation(player).slots().getFirst().equals(ABILITY.id()),
        "Learned and prepared ability persists");
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
