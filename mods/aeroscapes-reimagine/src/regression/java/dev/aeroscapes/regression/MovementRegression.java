package dev.aeroscapes.regression;

import com.herobrot.tieredneo.api.ModifierUtils;
import com.herobrot.tieredneo.api.TieredNeoAPI;
import com.simibubi.create.content.kinetics.chainConveyor.ServerChainConveyorHandler;
import com.yori3o.yo_hooks.common.entity.HookEntity;
import com.yori3o.yo_hooks.common.util.interfaces.PlayerWithHookData;
import dev.aeroscapes.movement.SharedStamina;
import dev.aeroscapes.movement.StaminaShipTravel;
import dev.aeroscapes.progression.SurvivalProgression;
import dev.simulated_team.simulated.content.blocks.handle.HandleBlockEntity;
import dev.simulated_team.simulated.content.blocks.handle.ServerHandleHoldingHandler;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import dev.simulated_team.simulated.network.packets.RopeRidingPacket;
import foundry.veil.api.network.handler.ServerPacketContext;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import tictim.paraglider.api.movement.Movement;
import tictim.paraglider.api.movement.ParagliderPlayerStates;
import tictim.paraglider.api.stamina.Stamina;
import tictim.paraglider.api.vessel.VesselContainer;
import tictim.paraglider.config.Cfg;
import tictim.paraglider.config.FeatureCfg;
import tictim.paraglider.impl.movement.RemotePlayerMovement;
import tictim.paraglider.impl.movement.ServerPlayerMovement;

/** Loaded native rewards, progression, movement policy and offhand item ownership. */
public final class MovementRegression {
  private MovementRegression() {}

  public static void verify(ServerLevel level) {
    verifySettings();
    verifyOrbLoot(level);
    SurvivalStatueRegression.verifyRetiredExchange(level);
    UUID identity = UUID.fromString("b7a29954-311f-4940-b367-c8b388cc0093");
    Vec3 position = Vec3.atCenterOf(level.getSharedSpawnPos()).add(0, 40, 0);
    CompoundTag saved;
    try (var session =
        TestShipPlayerSession.create(level, identity, "MovementFixture", position, null)) {
      ServerPlayer player = session.player;
      verifySprintingAndGliding(player);
      verifyFallingSprint(player);
      verifyCreativeSprintingAndGliding(player);
      verifySwimming(level, player);
      verifyHookStamina(level, player);
      verifyClimbables(level, player);
      verifyHandleStamina(level, player);
      verifyZiplineStamina(level, player);
      verifyOffhandHook(level, player);
      verifyReforgedHook(level, player);
      HookMiningRegression.verify(level, player);
      SurvivalStatueRegression.verifyLegacy(player, false);
      verifyElderGuardianLoot(level, player);
      player.getInventory().setItem(0, new ItemStack(item("paraglider:spirit_orb"), 4));
      saved = player.saveWithoutId(new CompoundTag());
    }
    try (var session =
        TestShipPlayerSession.create(level, identity, "MovementFixture", position, saved)) {
      require(
          session.player.getInventory().countItem(item("paraglider:spirit_orb")) == 4,
          "Legacy Spirit Orbs must persist after reloading");
      VesselContainer vessels = VesselContainer.get(session.player);
      require(
          vessels.heartContainer() == 0
              && vessels.staminaVessel() == 0
              && vessels.essence() == 0
              && SurvivalProgression.legacyCredit(session.player) == 6,
          "Legacy credit and retired bonuses must persist after reloading");
    }
    try (var session =
        TestShipPlayerSession.create(
            level,
            UUID.fromString("3231fc2d-e2a6-4986-bdfc-0a09d269e2a2"),
            "EssenceFixture",
            position,
            null)) {
      SurvivalStatueRegression.verifyLegacy(session.player, true);
    }
  }

  private static void verifyOrbLoot(ServerLevel level) {
    Item orb = item("paraglider:spirit_orb");
    Vec3 origin = Vec3.atCenterOf(level.getSharedSpawnPos());
    var blockParams =
        new LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, origin)
            .withParameter(LootContextParams.TOOL, new ItemStack(Items.IRON_PICKAXE))
            .withParameter(LootContextParams.BLOCK_STATE, Blocks.SPAWNER.defaultBlockState())
            .create(LootContextParamSets.BLOCK);
    var spawnerLoot =
        level
            .getServer()
            .reloadableRegistries()
            .getLootTable(Blocks.SPAWNER.getLootTable())
            .getRandomItems(blockParams, 1532L);
    require(count(spawnerLoot, orb) == 0, "Spawner loot must not include a Spirit Orb");
    var chestParams =
        new LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, origin)
            .create(LootContextParamSets.CHEST);
    for (var chest :
        List.of(
            "ancient_city",
            "bastion_bridge",
            "bastion_hoglin_stable",
            "bastion_other",
            "bastion_treasure",
            "buried_treasure",
            "desert_pyramid",
            "jungle_temple",
            "nether_bridge",
            "stronghold_corridor",
            "stronghold_crossing",
            "stronghold_library",
            "trial_chambers/reward",
            "trial_chambers/reward_ominous",
            "underwater_ruin_big",
            "underwater_ruin_small",
            "woodland_mansion")) {
      var loot =
          level
              .getServer()
              .reloadableRegistries()
              .getLootTable(
                  ResourceKey.create(
                      Registries.LOOT_TABLE,
                      ResourceLocation.withDefaultNamespace("chests/" + chest)))
              .getRandomItems(chestParams, 1532L);
      require(count(loot, orb) == 0, "Chest loot must not include a Spirit Orb: " + chest);
    }
  }

  private static void verifyElderGuardianLoot(ServerLevel level, ServerPlayer player) {
    var guardian = java.util.Objects.requireNonNull(EntityType.ELDER_GUARDIAN.create(level));
    var params =
        new LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, player.position())
            .withParameter(LootContextParams.THIS_ENTITY, guardian)
            .withParameter(
                LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(player))
            .withParameter(LootContextParams.ATTACKING_ENTITY, player)
            .withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, player)
            .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
            .create(LootContextParamSets.ENTITY);
    var loot =
        level
            .getServer()
            .reloadableRegistries()
            .getLootTable(guardian.getLootTable())
            .getRandomItems(params, 1532L);
    require(
        count(loot, item("paraglider:spirit_orb")) == 0,
        "Elder guardian loot must not include a Spirit Orb");
  }

  private static int count(List<ItemStack> stacks, Item item) {
    return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
  }

  private static void verifySettings() {
    Cfg config = Cfg.get();
    require(
        config.updraft() && config.paraglidingConsumesStamina() && config.runningConsumesStamina(),
        "Gliding, updrafts, and sprint and swim costs must be enabled");
    require(
        config.startingHearts() == 10
            && config.maxHeartContainers() == 20
            && config.startingStamina() == 1000
            && config.maxStaminaVessels() == 10
            && config.staminaIncreasePerVessel() == 200,
        "Native health and stamina progression changed");
    FeatureCfg features = FeatureCfg.get();
    require(
        !features.enableSpiritOrbGens()
            && !features.enableHeartContainers()
            && !features.enableStaminaVessels()
            && features.enableVillageStructures(),
        "Spirit Orbs and permanent purchases must be retired while village statues remain");
    require(
        config.spiritOrbLoots()
            && config.spawnerSpiritOrbDrops() == 1.0
            && config.trialSpiritOrbDrops() == 2.0
            && config.ominousTrialSpiritOrbDrops() == 4.0
            && config.enderDragonDropsVessel()
            && config.witherDropsVessel()
            && config.raidGivesVessel()
            && config.elderGuardianDropsSpiritOrb(),
        "Native survival reward sources changed");
  }

  private static void verifySprintingAndGliding(ServerPlayer player) {
    ServerPlayerMovement movement = (ServerPlayerMovement) Movement.get(player);
    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    player.setOnGround(true);
    movement.update();
    Stamina stamina = Stamina.get(player);
    stamina.setStamina(1000);
    player.setSprinting(true);
    for (int tick = 0; tick < 199; tick++) movement.update();
    require(
        movement.state().id().equals(ResourceLocation.parse("paraglider:running"))
            && movement.staminaDelta() == -5.0
            && stamina.stamina() == 5.0
            && !stamina.isDepleted(),
        "A 1000-unit starting reserve must permit 199 full sprint ticks");
    movement.update();
    require(
        stamina.stamina() == 0.0 && stamina.isDepleted() && !player.isSprinting(),
        "The 200th sprint tick must deplete the reserve and stop sprinting");
    player.connection.handlePlayerCommand(
        new ServerboundPlayerCommandPacket(
            player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
    require(!player.isSprinting(), "The native start-sprint command bypassed exhaustion");

    stamina.setDepleted(false);
    stamina.setStamina(500);
    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("paraglider:paraglider")));
    player.setOnGround(false);
    player.setSprinting(true);
    player.setPos(player.getX(), player.getY() - 2.0, player.getZ());
    movement.update();
    require(
        movement.state().paragliding()
            && movement.staminaDelta() < 0.0
            && stamina.stamina() < 500.0,
        "Native gliding did not continue consuming the same reserve with a carried sprint flag");
    player.setSprinting(false);
    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    double remaining = stamina.stamina();
    for (int tick = 0; tick < 40; tick++) movement.update();
    require(stamina.stamina() == remaining, "Unsupported midair ticks recovered stamina");
    player.setOnGround(true);
    movement.update();
    require(stamina.stamina() > remaining, "Stamina did not recover on supported ground");
  }

  private static void verifyFallingSprint(ServerPlayer player) {
    var movement = (ServerPlayerMovement) Movement.get(player);
    var start = player.position();
    try {
      Stamina stamina = resetStamina(player, 500);
      player.setOnGround(true);
      player.setSprinting(true);
      tickMovement(player);
      require(stamina.stamina() == 495, "Ground sprint charges before the jump");

      player.setOnGround(false);
      player.setPos(start.add(0, 0.25, 0));
      tickMovement(player);
      require(
          movement.state().is(ParagliderPlayerStates.RUNNING) && stamina.stamina() == 490,
          "The upward sprint jump keeps its original cost");

      movement.setRecoveryDelay(0);
      for (int tick = 0; tick < 6; tick++) {
        player.setPos(player.position().add(0, -0.05, 0));
        tickMovement(player);
        require(
            player.isSprinting()
                && movement.state().is(ParagliderPlayerStates.MIDAIR)
                && movement.staminaDelta() == 0
                && stamina.stamina() == 490,
            "A carried sprint flag must neither spend nor restore stamina while falling");
      }

      player.setPos(start);
      player.setOnGround(true);
      tickMovement(player);
      require(
          movement.state().is(ParagliderPlayerStates.RUNNING) && stamina.stamina() == 485,
          "Sprint charging resumes on landing");
    } finally {
      player.setPos(start);
      player.setSprinting(false);
    }
  }

  private static void verifyCreativeSprintingAndGliding(ServerPlayer player) {
    Vec3 start = player.position();
    inCreative(
        player,
        () -> {
          player.setOnGround(true);
          player.setSprinting(true);
          verifyNoCreativeDebit(player, ParagliderPlayerStates.RUNNING);
          var prediction = new RemotePlayerMovement(player);
          prediction.syncMovement(ParagliderPlayerStates.RUNNING, 0, 0);
          require(prediction.staminaDelta() == 0, "Client sprint prediction respects Creative");

          player.setSprinting(false);
          player.setItemInHand(
              InteractionHand.MAIN_HAND, new ItemStack(item("paraglider:paraglider")));
          try {
            player.setOnGround(false);
            player.setPos(start.add(0, -2, 0));
            verifyNoCreativeDebit(player, ParagliderPlayerStates.PARAGLIDING);
          } finally {
            player.setPos(start);
            player.setOnGround(true);
            player.setDeltaMovement(Vec3.ZERO);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
          }
        });
  }

  private static void verifySwimming(ServerLevel level, ServerPlayer player) {
    BlockPos feet = player.blockPosition();
    var original = level.getBlockState(feet);
    try {
      level.setBlock(feet, Blocks.WATER.defaultBlockState(), 3);
      player.baseTick();
      player.setOnGround(false);
      player.setSprinting(false);
      player.setSwimming(false);
      require(player.isInWater(), "Swimming fixture did not touch water");

      var movement = (ServerPlayerMovement) Movement.get(player);
      var stamina = resetStamina(player, 500);
      tickMovement(player);
      require(
          stamina.stamina() == 497 && movement.staminaDelta() == -3,
          "Ordinary swimming did not spend the shared reserve");
      player.setSprinting(true);
      player.setSwimming(true);
      tickMovement(player);
      require(
          stamina.stamina() == 491 && movement.staminaDelta() == -6,
          "Fast swimming charged the wrong rate or charged twice");

      stamina.setStamina(1);
      tickMovement(player);
      require(
          stamina.isDepleted() && !player.isSwimming() && !player.isSprinting(),
          "Exhaustion did not disable fast swimming");
      for (int tick = 0; tick < 20; tick++) tickMovement(player);
      require(stamina.stamina() == 0, "Exhausted ordinary swimming recovered before shore");

      player.setOnGround(true);
      for (int tick = 0; tick < 11; tick++) tickMovement(player);
      require(stamina.stamina() > 0, "Standing in shallow water did not allow recovery");
      inCreative(
          player,
          () -> {
            player.setOnGround(false);
            player.setSprinting(false);
            player.setSwimming(false);
            verifyNoCreativeDebit(player, ParagliderPlayerStates.UNDERWATER);
            player.setSprinting(true);
            player.setSwimming(true);
            verifyNoCreativeDebit(player, ParagliderPlayerStates.SWIMMING);
            player.setSprinting(false);
            player.setSwimming(false);
          });
    } finally {
      level.setBlock(feet, original, 3);
      player.baseTick();
    }
  }

  private static void verifyHookStamina(ServerLevel level, ServerPlayer player) {
    Item hookItem = item("yo_hooks:iron_grappling_hook");
    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(hookItem));
    hookItem.use(level, player, InteractionHand.OFF_HAND);
    var data = (PlayerWithHookData) player;
    HookEntity hook = data.yo_hooks$getHook();
    require(hook != null, "Cannot bind native hook stamina fixture");
    try {
      hook.setPos(player.getEyePosition().add(0, 3, 0));
      CompoundTag saved = hook.saveWithoutId(new CompoundTag());
      saved.putBoolean("in_block", true);
      saved.putFloat("length", 3);
      hook.load(saved);

      var stamina = resetStamina(player, 500);
      player.setOnGround(false);
      tickMovement(player);
      require(
          SharedStamina.isUnsupportedHook(player) && stamina.stamina() == 497,
          "Stationary taut hook did not carry weight and charge stamina");
      inCreative(
          player,
          () -> {
            verifyNoCreativeDebit(player, ParagliderPlayerStates.MIDAIR);
            require(hook.isControlledBy(player), "Creative retains the attached grappling hook");
          });

      stamina.setStamina(1);
      tickMovement(player);
      require(
          stamina.isDepleted() && hook.getLength() > 3 && !hook.isRemoved(),
          "Hook depletion did not begin a slip before detaching");
      for (int tick = 0; tick < 19; tick++) tickMovement(player);
      require(hook.isRemoved(), "The exhausted unsupported hook did not detach");

      player.setOnGround(true);
      for (int tick = 0; tick < 11; tick++) tickMovement(player);
      require(stamina.stamina() > 0, "Landing after hook release did not resume recovery");
    } finally {
      hook.discard();
      data.yo_hooks$setHook(null);
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }
  }

  private static void verifyClimbables(ServerLevel level, ServerPlayer player) {
    Vec3 position = player.position();
    BlockPos base = BlockPos.containing(position).east();
    BlockPos backing = base.north();
    BlockPos lower = base.below();
    BlockState original = level.getBlockState(base);
    BlockState originalBacking = level.getBlockState(backing);
    BlockState originalLower = level.getBlockState(lower);
    BlockState originalLowerBacking = level.getBlockState(lower.north());
    try {
      BlockState ladder =
          Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
      level.setBlock(backing, Blocks.STONE.defaultBlockState(), 3);
      level.setBlock(lower.north(), Blocks.STONE.defaultBlockState(), 3);
      level.setBlock(lower, ladder, 3);
      for (BlockState state :
          List.of(
              ladder,
              Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true),
              Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE, 0),
              Blocks.OAK_TRAPDOOR
                  .defaultBlockState()
                  .setValue(TrapDoorBlock.FACING, Direction.SOUTH)
                  .setValue(TrapDoorBlock.OPEN, true))) {
        level.setBlock(base, state, 3);
        player.setPos(base.getX() + 0.5, base.getY() + 0.25, base.getZ() + 0.5);
        player.setOnGround(false);
        require(player.onClimbable(), "Fixture does not attach to " + state);
        tickMovement(player);
        var stamina = resetStamina(player, 500);
        tickMovement(player);
        require(stamina.stamina() == 500, "Stationary unsupported grip recovered or spent stamina");
        player.setPos(player.getX(), player.getY() + 0.125, player.getZ());
        tickMovement(player);
        require(stamina.stamina() == 497, "Observed ascent did not spend stamina on " + state);
        inCreative(
            player,
            () -> {
              player.setPos(player.position().add(0, 0.125, 0));
              verifyNoCreativeDebit(
                  player, ResourceLocation.parse("aeroscapes_reimagine:climbing"));
            });
        stamina.setStamina(0);
        stamina.setDepleted(true);
        var velocity = player.handleRelativeFrictionAndCalculateMovement(Vec3.ZERO, 0.6F);
        require(
            velocity.y < 0 && velocity.y > -0.15,
            "Exhausted ascent did not turn into a slow slide on " + state);
      }
    } finally {
      level.setBlock(base, original, 3);
      level.setBlock(backing, originalBacking, 3);
      level.setBlock(lower, originalLower, 3);
      level.setBlock(lower.north(), originalLowerBacking, 3);
      player.setPos(position);
      player.setDeltaMovement(Vec3.ZERO);
    }
  }

  private static void verifyHandleStamina(ServerLevel level, ServerPlayer player) {
    BlockPos pos = BlockPos.containing(player.getEyePosition()).above(2);
    BlockState original = level.getBlockState(pos);
    BlockState handleState =
        BuiltInRegistries.BLOCK
            .get(ResourceLocation.parse("simulated:iron_handle"))
            .defaultBlockState();
    try {
      level.setBlock(pos, handleState, 3);
      require(level.getBlockEntity(pos) instanceof HandleBlockEntity, "No native handle fixture");
      var handle = (HandleBlockEntity) level.getBlockEntity(pos);

      var stamina = resetStamina(player, 500);
      ServerHandleHoldingHandler.startHolding(player);
      handle.startGrabbingServer(player.getUUID(), 2);
      require(handle.hasPlayer(), "Native handle did not register the player");

      player.setOnGround(true);
      tickMovement(player);
      require(stamina.stamina() > 500, "The held handle charged while standing on support");
      stamina.setStamina(500);
      player.setOnGround(false);
      tickMovement(player);
      require(stamina.stamina() == 497, "Unsupported handle did not spend stamina");
      stamina.setStamina(1);
      tickMovement(player);
      require(stamina.isDepleted() && handle.hasPlayer(), "Handle skipped its exhaustion grace");
      for (int tick = 0; tick < 19; tick++) tickMovement(player);
      require(!handle.hasPlayer(), "Exhausted unsupported handle retained its native grip");

      ServerHandleHoldingHandler.startHolding(player);
      handle.startGrabbingServer(player.getUUID(), 2);
      require(!handle.hasPlayer(), "Airborne re-grab reset the expired exhaustion grace");
      inCreative(
          player,
          () -> {
            ServerHandleHoldingHandler.startHolding(player);
            handle.startGrabbingServer(player.getUUID(), 2);
            require(handle.hasPlayer(), "Creative can re-grab a handle when stamina is empty");
            try {
              verifyNoCreativeDebit(
                  player, ResourceLocation.parse("aeroscapes_reimagine:handle_grip"));
            } finally {
              handle.stopGrabbingServer(player.getUUID());
            }
          });
    } finally {
      ServerHandleHoldingHandler.stopHolding(player);
      level.setBlock(pos, original, 3);
    }
  }

  private static void verifyZiplineStamina(ServerLevel level, ServerPlayer player) {
    Vec3 eye = player.getEyePosition();
    var rope =
        new ServerRopeStrand(
            UUID.randomUUID(),
            List.of(
                new Vector3d(eye.x - 1, eye.y + 2, eye.z),
                new Vector3d(eye.x + 1, eye.y + 1, eye.z)));
    ServerLevelRopeManager manager = ServerLevelRopeManager.getOrCreate(level);
    manager.addStrand(rope);
    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item("create:wrench")));
    var context = new RopeContext(player);
    UUID ropeId = rope.getUUID();
    try {
      player.setOnGround(false);
      var stamina = resetStamina(player, 500);
      new RopeRidingPacket(ropeId, false).handle(context);
      tickMovement(player);
      require(stamina.stamina() == 499.5, "Wrench-started zipline did not take a small share");

      stamina.setStamina(0.25);
      tickMovement(player);
      require(
          stamina.isDepleted() && StaminaShipTravel.onZipline(player),
          "Zipline depletion skipped its grace");
      new RopeRidingPacket(ropeId, true).handle(context);
      require(
          !StaminaShipTravel.onZipline(player)
              && !ServerChainConveyorHandler.hangingPlayers.containsKey(player.getUUID()),
          "Normal zipline arrival did not finish during the exhaustion grace");

      player.setOnGround(true);
      tickMovement(player);
      player.setOnGround(false);
      new RopeRidingPacket(ropeId, false).handle(context);
      tickMovement(player);
      require(StaminaShipTravel.onZipline(player), "An empty starting reserve skipped ride grace");
      for (int tick = 0; tick < 19; tick++) tickMovement(player);
      require(
          !StaminaShipTravel.onZipline(player)
              && !ServerChainConveyorHandler.hangingPlayers.containsKey(player.getUUID()),
          "Exhausted zipline did not release the active native ride");
      inCreative(
          player,
          () -> {
            new RopeRidingPacket(ropeId, false).handle(context);
            require(
                StaminaShipTravel.onZipline(player),
                "Creative can rejoin a zipline when stamina is empty");
            verifyNoCreativeDebit(player, ResourceLocation.parse("aeroscapes_reimagine:zipline"));
          });
    } finally {
      new RopeRidingPacket(ropeId, true).handle(context);
      manager.removeStrand(ropeId);
      player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      resetStamina(player, 500);
      player.setOnGround(true);
    }
  }

  private static void inCreative(ServerPlayer player, Runnable verify) {
    GameType previous = player.gameMode.getGameModeForPlayer();
    player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
    try {
      require(player.isCreative(), "Set the fixture to Creative");
      verify.run();
    } finally {
      player.gameMode.changeGameModeForPlayer(previous);
    }
  }

  private static void verifyNoCreativeDebit(ServerPlayer player, ResourceLocation expectedState) {
    var movement = (ServerPlayerMovement) Movement.get(player);
    Stamina stamina = resetStamina(player, 500);
    stamina.setExtraStamina(80);
    try {
      tickMovement(player);
      require(
          movement.state().is(expectedState)
              && movement.staminaDelta() == 0
              && stamina.stamina() == 500
              && stamina.extraStamina() == 80,
          "Creative travel must preserve both reserves in " + expectedState);
    } finally {
      stamina.setExtraStamina(0);
    }
  }

  private static Stamina resetStamina(ServerPlayer player, double amount) {
    Movement.get(player).setRecoveryDelay(0);
    Stamina stamina = Stamina.get(player);
    stamina.setDepleted(false);
    stamina.setExtraStamina(0);
    stamina.setStamina(amount);
    return stamina;
  }

  private static void tickMovement(ServerPlayer player) {
    player.tickCount++;
    ((ServerPlayerMovement) Movement.get(player)).update();
  }

  private record RopeContext(ServerPlayer player) implements ServerPacketContext {
    @Override
    public Packet<?> createPacket(CustomPacketPayload payload) {
      throw new AssertionError("Unexpected payload");
    }

    @Override
    public void sendPacket(Packet<?> packet, PacketSendListener listener) {
      throw new AssertionError("Unexpected send");
    }

    @Override
    public void disconnect(Component reason) {
      throw new AssertionError(reason.getString());
    }
  }

  private static void verifyOffhandHook(ServerLevel level, ServerPlayer player) {
    Item hookItem = item("yo_hooks:iron_grappling_hook");
    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(hookItem));
    hookItem.use(level, player, InteractionHand.OFF_HAND);
    HookEntity hook = ((PlayerWithHookData) player).yo_hooks$getHook();
    require(
        hook != null && hook.getHoldingHand(player) == InteractionHand.OFF_HAND,
        "Native hook failed to recognize the active offhand stack");
    try {
      player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
      require(hook.isControlledBy(player), "Changing the main-hand mining tool released the hook");
    } finally {
      hook.discard();
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }
  }

  private static void verifyReforgedHook(ServerLevel level, ServerPlayer player) {
    var original = new ItemStack(item("yo_hooks:iron_grappling_hook"));
    var reach =
        ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse("yo_hooks:long_reach"));
    original.enchant(
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(reach), 2);
    var reforged = original.copy();
    var profile =
        ResourceLocation.parse("aeroscapes_reimagine:hook_legendary_stabilizer_with_first_catch");
    ModifierUtils.applyTierToStack(reforged, profile, TieredNeoAPI.getTierAttribute(profile));

    var data = (PlayerWithHookData) player;
    var origin = BlockPos.containing(player.getEyePosition());
    var anchor = origin.south();
    var originalOriginBlock = level.getBlockState(origin);
    var originalAnchorBlock = level.getBlockState(anchor);
    float previousExhaustion = player.getFoodData().getExhaustionLevel();
    try {
      level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
      level.setBlock(anchor, Blocks.STONE.defaultBlockState(), 3);
      float ordinaryCastCost = 0;
      for (var stack : List.of(original, reforged)) {
        boolean legendary = stack == reforged;
        player.getFoodData().setExhaustion(0);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        stack.getItem().use(level, player, InteractionHand.OFF_HAND);
        var hook = data.yo_hooks$getHook();
        require(hook != null && hook.isControlledBy(player), "Enchanted offhand hook cast failed");
        require(
            hook.getMaxRange() == 12 + 7 + (legendary ? 4 : 0),
            "Long Reach II and the reforge must both contribute to the native hook's cast range");
        float castCost = player.getFoodData().getExhaustionLevel();
        if (legendary) {
          require(
              Math.abs(castCost - ordinaryCastCost * 0.75F) < 0.0001F,
              "The legendary hook must reduce native cast hunger cost by 25 percent");
        } else {
          require(castCost > 0, "The ordinary hook did not apply native cast hunger cost");
          ordinaryCastCost = castCost;
        }
        // Seed 2 puts the first wear roll inside the legendary saving chance.
        player.getRandom().setSeed(2);
        hook.setDeltaMovement(new Vec3(0, 0, 1));
        hook.tick();
        require(hook.isInBlock(), "The cast hook did not attach to the fixture block");
        require(
            stack.getDamageValue() == (legendary ? 0 : 1),
            "The legendary hook did not avoid wear on the native attachment path");
        hook.discard();
      }
    } finally {
      if (data.yo_hooks$getHook() != null) data.yo_hooks$getHook().discard();
      level.setBlock(origin, originalOriginBlock, 3);
      level.setBlock(anchor, originalAnchorBlock, 3);
      player.getFoodData().setExhaustion(previousExhaustion);
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }
  }

  private static Item item(String id) {
    return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
