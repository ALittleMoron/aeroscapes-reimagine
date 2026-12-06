package dev.aeroscapes.regression;

import com.cyberday1.neoorigins.event.PlayerLifecycleEvents;
import dev.aeroscapes.guide.FieldGuide;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.progression.SurvivalProgression;
import dev.aeroscapes.progression.TalentRefunds;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceIdentity;
import dev.aeroscapes.survival.SurvivalTalents;
import harmonised.pmmo.api.APIUtils;
import java.util.List;
import java.util.UUID;
import net.bettercombat.BetterCombatMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.puffish.skillsmod.SkillsMod;
import net.puffish.skillsmod.api.Skill;
import tictim.paraglider.api.movement.Movement;
import tictim.paraglider.api.stamina.Stamina;
import tictim.paraglider.impl.movement.ServerPlayerMovement;

final class SurvivalTalentRegression {
  private SurvivalTalentRegression() {}

  static void verify(ServerLevel level) {
    var position = Vec3.atBottomCenterOf(level.getSharedSpawnPos()).add(0, 32, 0);
    verifyCapacityRanks(level, position);
    UUID identity = UUID.randomUUID();
    CompoundTag saved;
    double expectedHealth;
    double baseCapacity;
    try (var session =
        TestShipPlayerSession.create(level, identity, "SurvivalTalents", position, null)) {
      var player = session.player;
      ProgressionRegression.listPlayer(level, player, true);
      try {
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setNoGravity(true);
        PlayerLifecycleEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        require(
            RaceIdentity.choose(
                player,
                Race.DWARF,
                0,
                CharacterClass.WARRIOR,
                "quick_block",
                Profession.BUILDER,
                "long_reach"),
            "Choose a Dwarf Warrior");
        // Age native spawn protection before measuring incoming damage and knockback.
        for (int tick = 0; tick < 60; tick++) player.tick();
        verifyMovementPractice(player);
        verifyPractice(player);
        ((ServerPlayerMovement) Movement.get(player)).update();
        baseCapacity = Stamina.get(player).maxStamina();
        verifyPurchases(level, player);
        player.setHealth(player.getMaxHealth());
        expectedHealth = player.getHealth();
        saved = player.saveWithoutId(new CompoundTag());
      } finally {
        ProgressionRegression.listPlayer(level, player, false);
      }
    }
    try (var session =
        TestShipPlayerSession.create(level, identity, "SurvivalTalents", position, saved)) {
      var player = session.player;
      ProgressionRegression.listPlayer(level, player, true);
      try {
        close(player.getHealth(), expectedHealth, "Fresh player load retains purchased health");
        PlayerLifecycleEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
        var checkpoint =
            player
                .server
                .getAdvancements()
                .get(
                    net.minecraft.resources.ResourceLocation.parse(
                        "aeroscapes_reimagine:guide/checkpoints/survival_talent"));
        player.getAdvancements().revoke(checkpoint, "done");
        require(!FieldGuide.completed(player, "survival_talent"), "Simulate a pre-checkpoint save");
        FieldGuide.login(new PlayerEvent.PlayerLoggedInEvent(player));
        require(
            FieldGuide.completed(player, "survival_talent"),
            "A completed purchase from a previous session counts on login");
        verifyRefund(player, baseCapacity);
      } finally {
        ProgressionRegression.listPlayer(level, player, false);
      }
    }
  }

  private static void verifyCapacityRanks(ServerLevel level, Vec3 position) {
    var nodes = List.of("trailwise", "capacity_1", "capacity_2", "capacity_3");
    for (var race : Race.values()) {
      int[] reserves =
          switch (race) {
            case HUMAN -> new int[] {1000, 1050, 1200, 1450, 1800};
            case DWARF -> new int[] {1100, 1150, 1325, 1600, 2000};
            case ELF -> new int[] {900, 950, 1075, 1250, 1500};
            case GOBLIN -> new int[] {850, 900, 1000, 1125, 1300};
          };
      try (var session =
          TestShipPlayerSession.create(
              level, UUID.randomUUID(), "ReserveFixture", position, null)) {
        var player = session.player;
        ProgressionRegression.listPlayer(level, player, true);
        try {
          PlayerLifecycleEvents.onPlayerLogin(new PlayerEvent.PlayerLoggedInEvent(player));
          require(
              RaceIdentity.choose(
                  player,
                  race,
                  0,
                  CharacterClass.WARRIOR,
                  "quick_block",
                  Profession.BUILDER,
                  "long_reach"),
              "Choose " + race + " for the native reserve comparison");
          APIUtils.setLevel(SurvivalProgression.SKILL, player, 19);
          ProgressionBridge.refresh(player);
          var movement = (ServerPlayerMovement) Movement.get(player);
          var stamina = Stamina.get(player);
          movement.update();
          close(stamina.maxStamina(), reserves[0], race + " starts with its racial reserve");
          for (int index = 0; index < nodes.size(); index++) {
            String node = nodes.get(index);
            buy(player, node);
            movement.update();
            close(stamina.maxStamina(), reserves[index + 1], race + " gains reserve from " + node);
          }
          require(
              SkillsMod.getInstance()
                      .getPointsLeft(player, SurvivalProgression.CATEGORY)
                      .orElseThrow()
                  == 0,
              race + " finishes the reserve route with ten points");
        } finally {
          ProgressionRegression.listPlayer(level, player, false);
        }
      }
    }
  }

  private static void verifyMovementPractice(ServerPlayer player) {
    long start = APIUtils.getXp(SurvivalProgression.SKILL, player);
    player.setOnGround(true);
    player.checkMovementStatistics(10, 0, 0);
    require(APIUtils.getXp(SurvivalProgression.SKILL, player) == start, "Walking earns no XP");
    player.setSprinting(true);
    player.checkMovementStatistics(5, 0, 0);
    require(
        APIUtils.getXp(SurvivalProgression.SKILL, player) == start, "Short sprint stores credit");
    player.checkMovementStatistics(5, 0, 0);
    player.setSprinting(false);
    require(APIUtils.getXp(SurvivalProgression.SKILL, player) == start + 1, "Sprinting 10 blocks");

    for (int jump = 0; jump < 5; jump++) player.jumpFromGround();
    player.setDeltaMovement(Vec3.ZERO);
    player.setOnGround(false);
    require(APIUtils.getXp(SurvivalProgression.SKILL, player) == start + 2, "Five normal jumps");
  }

  private static void verifyPractice(ServerPlayer player) {
    player.setHealth(player.getMaxHealth());
    var food = player.getFoodData();
    food.setFoodLevel(20);
    var bread = Items.BREAD.getDefaultInstance().get(DataComponents.FOOD);
    long start = APIUtils.getXp(SurvivalProgression.SKILL, player);
    food.eat(bread);
    player.heal(5.0F);
    require(
        APIUtils.getXp(SurvivalProgression.SKILL, player) == start,
        "At full health and hunger, eating and healing earn zero practice");

    require(
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 80, 1)),
        "Apply native absorption before the zero-practice control");
    float before = player.getHealth();
    float absorption = player.getAbsorptionAmount();
    require(absorption >= 2, "The player can absorb the complete hit");
    require(player.hurt(player.damageSources().generic(), 2), "Native absorbed hit is accepted");
    close(absorption - player.getAbsorptionAmount(), 2, "The hit spends actual absorption");
    close(player.getHealth(), before, "An absorbed hit removes no health");
    require(
        APIUtils.getXp(SurvivalProgression.SKILL, player) == start,
        "Fully absorbed damage earns no practice");
    player.removeEffect(MobEffects.ABSORPTION);
    player.setAbsorptionAmount(0);
    player.invulnerableTime = 0;
    require(player.hurt(player.damageSources().generic(), 2), "Native unabsorbed hit is accepted");
    close(before - player.getHealth(), 2, "Actual incoming damage");
    player.heal(100);
    food.setFoodLevel(19);
    food.eat(bread);
    require(
        APIUtils.getXp(SurvivalProgression.SKILL, player) == start + 36,
        "Damage, clamped healing and one hunger unit award separate actual amounts");
  }

  private static void verifyPurchases(ServerLevel level, ServerPlayer player) {
    var skills = SkillsMod.getInstance();
    var tree = SurvivalProgression.CATEGORY;
    APIUtils.setLevel(SurvivalProgression.SKILL, player, 3);
    ProgressionBridge.refresh(player);
    require(skills.getPointsLeft(player, tree).orElseThrow() == 1, "First earned Survival point");
    require(
        skills.getSkillState(player, tree, "poison_1").orElseThrow() == Skill.State.LOCKED,
        "Ordinary tree prerequisites still govern purchase");
    var movement = (ServerPlayerMovement) Movement.get(player);
    movement.update();
    var stamina = Stamina.get(player);
    double initialCapacity = stamina.maxStamina();
    require(!FieldGuide.completed(player, "survival_talent"), "Guide starts incomplete");
    buy(player, "trailwise");
    int tick = player.tickCount;
    player.tickCount = tick - tick % 20;
    FieldGuide.retry(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
    player.tickCount = tick;
    require(
        FieldGuide.completed(player, "survival_talent"),
        "Purchasing Trailwise completes the guide checkpoint");
    movement.update();
    require(skills.getPointsLeft(player, tree).orElseThrow() == 0, "Trailwise spends the point");
    close(stamina.maxStamina(), initialCapacity + 50, "Trailwise raises the native reserve");

    APIUtils.setLevel(SurvivalProgression.SKILL, player, 50);
    ProgressionBridge.refresh(player);
    player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
    player.doTick();
    double originalResistance = player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
    var attacker = EntityType.ZOMBIE.create(level);
    require(attacker != null, "Create a normal attacking mob");
    attacker.moveTo(player.getX() + 1, player.getY(), player.getZ());
    double originalKnockback = incomingKnockback(player, attacker);
    try {
      double startingRecovery = restingRecovery(player);
      double startingCost = sprintCost(player);
      skills.tryUnlockSkill(player, tree, "stamina_efficiency", false);
      require(
          skills.getSkillState(player, tree, "stamina_efficiency").orElseThrow()
              == Skill.State.LOCKED,
          "Stamina efficiency requires every reserve rank");
      double originalAttackDamage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
      Strike ordinary = strike(level, player);
      for (String node :
          List.of(
              "capacity_1",
              "capacity_2",
              "capacity_3",
              "stamina_efficiency",
              "recovery_1",
              "recovery_2",
              "recovery_3",
              "health_1",
              "health_2",
              "health_3",
              "strength_1",
              "strength_2",
              "poison_1",
              "poison_2",
              "knockback_1",
              "knockback_2")) {
        buy(player, node);
      }
      player.doTick();
      require(
          skills.getPointsLeft(player, tree).orElseThrow() == 0,
          "Live catalogue consumes the complete budget");
      close(
          restingRecovery(player),
          startingRecovery * 1.3,
          "Recovery talents increase a native resting tick");
      close(stamina.maxStamina(), initialCapacity + 900, "Dwarf stamina talent ceiling");
      close(
          sprintCost(player), startingCost * 0.85, "Efficiency reduces native running cost by 15%");
      Strike strengthened = strike(level, player);
      close(strengthened.primary(), ordinary.primary() + 2, "Strength raises primary sword damage");
      close(strengthened.sweep(), ordinary.sweep(), "Strength preserves the native sweep ratio");
      close(player.getMaxHealth(), 30, "Dwarf intrinsic health talent ceiling");
      close(
          player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),
          originalResistance + 0.16,
          "Survival knockback stacks with Dwarf, Warrior and armor");
      require(
          incomingKnockback(player, attacker) < originalKnockback,
          "The stacking resistance reduces an actual incoming hit");
      player.addEffect(new MobEffectInstance(MobEffects.POISON, 160, 0));
      require(
          player.getEffect(MobEffects.POISON).getDuration() == 96,
          "Ordinary poison lasts 60% as long");
      player.removeEffect(MobEffects.POISON);
      close(SurvivalTalents.strength(player), 2, "Two base damage from Strength");
      close(
          player.getAttributeValue(Attributes.ATTACK_DAMAGE),
          originalAttackDamage,
          "Strength is scoped to direct melee, outside the generic damage attribute");
      require(!SurvivalProgression.canAwardDiscovery(player), "Statues respect the point ceiling");
    } finally {
      attacker.discard();
    }
  }

  private static double sprintCost(ServerPlayer player) {
    var movement = (ServerPlayerMovement) Movement.get(player);
    var stamina = Stamina.get(player);
    stamina.setStamina(100);
    player.setOnGround(true);
    player.setSprinting(true);
    movement.update();
    player.setSprinting(false);
    return 100 - stamina.stamina();
  }

  private static double restingRecovery(ServerPlayer player) {
    var movement = (ServerPlayerMovement) Movement.get(player);
    Stamina stamina = Stamina.get(player);
    stamina.setStamina(100);
    movement.setRecoveryDelay(0);
    player.setOnGround(true);
    player.setSprinting(false);
    movement.update();
    return stamina.stamina() - 100;
  }

  private static Strike strike(ServerLevel level, ServerPlayer player) {
    var target = EntityType.PIG.create(level);
    var bystander = EntityType.PIG.create(level);
    require(target != null && bystander != null, "Create both sweep targets");
    target.moveTo(player.getX() + 1.3, player.getY(), player.getZ());
    bystander.moveTo(player.getX() + 1.3, player.getY(), player.getZ() + 0.65);
    require(level.addFreshEntity(target), "Register primary sweep target");
    try {
      require(level.addFreshEntity(bystander), "Register secondary sweep target");
      var previous = player.getMainHandItem();
      var combatConfig = BetterCombatMod.config;
      boolean previousVanillaSweep = combatConfig.allow_vanilla_sweeping;
      try {
        // Exercise the native sweep calculation independently of Better Combat's own sweep.
        combatConfig.allow_vanilla_sweeping = true;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SWORD));
        for (int elapsed = 0; elapsed < 20; elapsed++) player.doTick();
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(true);
        player.setSprinting(false);
        require(player.getAttackStrengthScale(0.5F) > 0.9F, "Charge the native sword sweep");
        float primaryHealth = target.getHealth();
        float sweepHealth = bystander.getHealth();
        player.attack(target);
        var result =
            new Strike(primaryHealth - target.getHealth(), sweepHealth - bystander.getHealth());
        require(result.sweep() > 0, "The nearby bystander was reached by a native sweep");
        return result;
      } finally {
        combatConfig.allow_vanilla_sweeping = previousVanillaSweep;
        player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        player.doTick();
      }
    } finally {
      target.discard();
      bystander.discard();
    }
  }

  private record Strike(double primary, double sweep) {}

  private static double incomingKnockback(
      ServerPlayer player, net.minecraft.world.entity.LivingEntity mob) {
    player.invulnerableTime = 0;
    player.setDeltaMovement(Vec3.ZERO);
    float before = player.getHealth();
    require(player.hurt(player.damageSources().mobAttack(mob), 2), "Native mob hit is accepted");
    require(player.getHealth() < before, "The mob hit removes actual health");
    double knockback = player.getDeltaMovement().horizontalDistance();
    player.setDeltaMovement(Vec3.ZERO);
    require(knockback > 0, "The mob hit produces a horizontal impulse");
    return knockback;
  }

  private static void verifyRefund(ServerPlayer player, double baseCapacity) {
    var movement = (ServerPlayerMovement) Movement.get(player);
    movement.update();
    var stamina = Stamina.get(player);
    stamina.setStamina(stamina.maxStamina());
    stamina.setExtraStamina(50);
    var current = RaceIdentity.identityGrants(player);
    var overlaps = RaceIdentity.identityGrantOverlaps(player);
    var preview = TalentRefunds.preview(player, current, overlaps, current).orElseThrow();
    var row =
        preview.pools().stream()
            .filter(bank -> bank.pool().equals(SurvivalProgression.SKILL))
            .findFirst()
            .orElseThrow();
    require(
        row.paid() == SurvivalProgression.POINT_CAP && row.loss() == 5,
        "Redistribution quotes the Survival pool");
    require(
        TalentRefunds.apply(player, current, overlaps, current, preview, () -> true),
        "Redistribution applies the quoted Survival refund");
    var skills = SkillsMod.getInstance();
    var tree = SurvivalProgression.CATEGORY;
    require(
        skills.getPointsLeft(player, tree).orElseThrow() == SurvivalProgression.POINT_CAP - 5,
        "Redistribution temporarily deducts only the loss");
    movement.update();
    close(
        stamina.maxStamina(), baseCapacity, "Refund returns stamina to its pre-purchase capacity");
    close(stamina.stamina(), stamina.maxStamina(), "Refund clamps the current reserve");
    close(stamina.extraStamina(), 50, "Refund preserves the separate temporary reserve");
    close(restingRecovery(player), 20, "Refund removes the native resting recovery bonus");
    close(sprintCost(player), 5, "Refund removes the stamina discount");
    player.doTick();
    close(player.getHealth(), player.getMaxHealth(), "Refund clamps health to the reduced cap");
    SurvivalProgression.awardPractice(player, 3_000);
    require(
        skills.getPointsLeft(player, tree).orElseThrow() == SurvivalProgression.POINT_CAP - 4,
        "Fresh practice restores a deducted point even at maximum level");
  }

  private static void buy(ServerPlayer player, String node) {
    var skills = SkillsMod.getInstance();
    skills.tryUnlockSkill(player, SurvivalProgression.CATEGORY, node, false);
    require(
        skills.getSkillState(player, SurvivalProgression.CATEGORY, node).orElseThrow()
            == Skill.State.UNLOCKED,
        "Learn " + node);
  }

  private static void close(double actual, double expected, String detail) {
    require(Math.abs(actual - expected) < 1.0e-4, detail + ": " + actual + " vs " + expected);
  }

  private static void require(boolean condition, String detail) {
    if (!condition) throw new IllegalStateException(detail);
  }
}
