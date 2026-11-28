package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.equipment.combat.BeastmasterState.Group;
import dev.aeroscapes.equipment.combat.BeastmasterState.Member;
import dev.aeroscapes.equipment.combat.BeastmasterState.Species;
import dev.aeroscapes.magic.SpellKnowledge;
import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.races.ClassProgression;
import dev.aeroscapes.races.RaceIdentity;
import dev.ryanhcode.sable.Sable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.athisworkshop.animalhusbandry.registry.neoforge.ModAttachmentsImpl;

public final class BeastmasterCompanions {
  private static final String OWNER = "aeroscapes_reimagine:beastmaster_owner";
  private static final String PERSISTENCE = "beastmaster_persistence";
  private static final String COOLDOWN = "beastmaster_cooldown";
  private static final String RECALL = "beastmaster_recall";
  private static final String FOCUS = "beastmaster_focus_attack";
  private static final int TEMPORARY_TICKS = 60 * 20;
  private static final int BASE_COOLDOWN_TICKS = 150 * 20;
  private static final int TRAINED_COOLDOWN_TICKS = 120 * 20;
  private static final int FOCUS_RANGE = 24;
  private static final int FOLLOW_RANGE = 32;
  private static final int COMMAND_TICKS = 100;
  private static final int ACTION_CHECK_TICKS = 10;
  private static final float FOOD_HEALING = 4.0F;
  private static final int[] LANDING_HEIGHTS = {0, 1, -1, 2, -2};
  private static final Set<Mob> SPAWNING = new HashSet<>();
  private static final WeakHashMap<Mob, Command> COMMANDS = new WeakHashMap<>();

  private record Command(UUID owner, @Nullable LivingEntity target, long until) {}

  private record Placement(PathfinderMob mob, Member member) {}

  private record Arrival(List<Member> members, String reason) {
    static Arrival refused(String reason) {
      return new Arrival(List.of(), reason);
    }
  }

  private BeastmasterCompanions() {}

  public static void register() {
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::join);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::leave);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::tickPlayer);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::tickCompanion);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BeastmasterShipFollow::teleported);
    NeoForge.EVENT_BUS.addListener(BeastmasterShipFollow::loggedOut);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::keepWolfTarget);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BeastmasterCompanions::death);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::incoming);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::damaged);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::protectDrops);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::protectExperience);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::interact);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::interactSpecific);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::grief);
    NeoForge.EVENT_BUS.addListener(BeastmasterCompanions::changeDimension);
  }

  public static boolean learned(ServerPlayer player, String node) {
    return ClassProgression.hasCombatTalent(player, node);
  }

  public static int cooldownTicks(ServerPlayer player, String node) {
    if (Species.byNode(node) == null) return 0;
    var server = player.server;
    long remaining =
        BeastmasterState.get(server).owner(player.getUUID()).cooldownUntil() - now(server);
    return Math.clamp(remaining, 0, Integer.MAX_VALUE);
  }

  static int cooldownDuration(ServerPlayer player, String node) {
    if (Species.byNode(node) == null) return 0;
    int duration = BeastmasterState.get(player.server).owner(player.getUUID()).cooldownDuration();
    // Older saves retain the deadline but have no recorded duration.
    return duration > 0 ? duration : summonCooldown(player);
  }

  private static int summonCooldown(ServerPlayer player) {
    return learned(player, COOLDOWN) ? TRAINED_COOLDOWN_TICKS : BASE_COOLDOWN_TICKS;
  }

  public static String status(ServerPlayer player, String node) {
    if (Species.byNode(node) == null) return "";
    var group = currentGroup(player);
    if (group == null) return "";
    if (group.destination() != null) return "beastmaster_pending";
    return group.persistent() ? "beastmaster_persistent" : "beastmaster_temporary";
  }

  static BeastmasterNetwork.Snapshot roster(ServerPlayer owner) {
    var group = currentGroup(owner);
    if (group == null || group.destination() != null) {
      return new BeastmasterNetwork.Snapshot(List.of());
    }
    var species = group.species();
    var food =
        BuiltInRegistries.ITEM
            .getTag(species.food)
            .map(tag -> tag.stream().map(holder -> new ItemStack(holder.value())).toList())
            .orElseGet(List::of);
    long remainingTicks = group.persistent() ? -1 : group.expiresAt() - now(owner.server);
    double defaultDamage = species.damage * (group.stronger() ? 1.5 : 1.0);
    var members = new ArrayList<BeastmasterNetwork.Member>(group.members().size());
    for (var member : group.members()) {
      var entity = loaded(owner.server, member);
      LivingEntity living = entity instanceof LivingEntity mob ? mob : null;
      if (living != null && !living.isAlive()) continue;
      double damage =
          living != null && living.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)
              ? living.getAttributeValue(Attributes.ATTACK_DAMAGE)
              : defaultDamage;
      members.add(
          new BeastmasterNetwork.Member(
              member.identity(),
              species.entityType.toString(),
              member.name(),
              living == null ? member.health() : living.getHealth(),
              living == null ? species.health : living.getMaxHealth(),
              damage,
              living == null ? 0 : living.getArmorValue(),
              remainingTicks,
              food,
              group.protectedGroup()));
    }
    return new BeastmasterNetwork.Snapshot(members);
  }

  static void rename(ServerPlayer owner, UUID identity, String submitted) {
    if (!PracticeActions.personal(owner) || !owner.isAlive()) return;
    var name = submitted.strip();
    if (!BeastmasterNetwork.validName(name)) return;
    var group = currentGroup(owner);
    if (group == null || group.destination() != null) return;
    var members = new ArrayList<>(group.members());
    for (int index = 0; index < members.size(); index++) {
      var member = members.get(index);
      if (!member.identity().equals(identity)) continue;
      var entity = loaded(owner.server, member);
      if (entity != null && !entity.isAlive()) return;
      members.set(index, member.withName(name));
      var state = BeastmasterState.get(owner.server);
      state.put(
          owner.getUUID(),
          state.owner(owner.getUUID()).cooldownUntil(),
          group.withMembers(members));
      if (entity != null) applyName(entity, name);
      return;
    }
  }

  private static void applyName(Entity entity, String name) {
    entity.setCustomName(name.isEmpty() ? null : Component.literal(name));
  }

  public static String reason(ServerPlayer player, String node) {
    String reason = accessReason(player, node);
    if (!reason.isEmpty() || Species.byNode(node) != null) return reason;
    return order(player, node).reason();
  }

  private static String accessReason(ServerPlayer player, String node) {
    if (!learned(player, node)) return "beastmaster_unlearned";
    if (player.isCreative() || player.isSpectator()) return "beastmaster_mode";
    if (!PracticeActions.personal(player) || !player.isAlive() || player.isSleeping())
      return "beastmaster_inactive";
    var species = Species.byNode(node);
    if (species == null)
      return node.equals(RECALL) || node.equals(FOCUS) ? "" : "beastmaster_unavailable";
    if (cooldownTicks(player, node) > 0) return "cooldown";
    return BuiltInRegistries.ENTITY_TYPE.containsKey(species.entityType)
        ? ""
        : "beastmaster_species_unavailable";
  }

  private record Order(List<PathfinderMob> members, @Nullable LivingEntity target, String reason) {}

  private static Order order(ServerPlayer player, String node) {
    var group = currentGroup(player);
    boolean pending = group != null && group.destination() != null;
    List<PathfinderMob> members =
        group == null || pending ? new ArrayList<>() : localMembers(player, group);
    members.addAll(
        player
            .serverLevel()
            .getEntitiesOfClass(
                Wolf.class,
                player.getBoundingBox().inflate(FOLLOW_RANGE),
                wolf ->
                    wolf.isAlive()
                        && wolf.isTame()
                        && player.getUUID().equals(wolf.getOwnerUUID())
                        && ownerId(wolf) == null
                        && wolf.distanceToSqr(player) <= FOLLOW_RANGE * FOLLOW_RANGE));
    if (members.isEmpty())
      return new Order(members, null, pending ? "beastmaster_pending" : "beastmaster_no_group");
    if (!node.equals(FOCUS)) return new Order(members, null, "");
    var target = focusTarget(player);
    if (target == null) return new Order(members, null, "beastmaster_no_target");
    if (!focusEligible(player, target))
      return new Order(members, null, "beastmaster_protected_target");
    return new Order(members, target, "");
  }

  public static boolean activate(ServerPlayer player, String node) {
    reconcile(player);
    String reason = accessReason(player, node);
    if (reason.isEmpty()) {
      var species = Species.byNode(node);
      if (species != null) reason = summon(player, species);
      else {
        var order = order(player, node);
        reason = order.reason();
        if (reason.isEmpty()) applyOrder(player, order);
      }
    }
    if (!reason.isEmpty()) SpellKnowledge.message(player, reason);
    return reason.isEmpty();
  }

  private static void applyOrder(ServerPlayer player, Order order) {
    var command = new Command(player.getUUID(), order.target(), now(player.server) + COMMAND_TICKS);
    for (var mob : order.members()) {
      if (mob instanceof Wolf wolf) {
        wolf.setOrderedToSit(false);
        wolf.setInSittingPose(false);
      }
      COMMANDS.put(mob, command);
      if (order.target() == null) recall(mob, player);
      else mob.setTarget(order.target());
    }
  }

  public static int groupCount(ServerPlayer player) {
    var group = currentGroup(player);
    return group == null ? 0 : group.members().size();
  }

  public static boolean pending(ServerPlayer player) {
    var group = currentGroup(player);
    return group != null && group.destination() != null;
  }

  public static boolean isCompanionOf(Entity entity, ServerPlayer player) {
    return player.getUUID().equals(ownerId(entity)) && companionIdentity(entity) != null;
  }

  @Nullable
  public static UUID companionIdentity(Entity entity) {
    if (!(entity.level() instanceof ServerLevel level)) return null;
    var group = activeGroup(entity, level);
    var member = group == null ? null : group.member(entity.getUUID());
    return member == null ? null : member.identity();
  }

  private static String summon(ServerPlayer player, Species species) {
    long now = now(player.server);
    int count = learned(player, species.node + "_count") ? species.limit : 1;
    var members = new ArrayList<Member>(count);
    for (int slot = 0; slot < count; slot++) {
      UUID identity = UUID.randomUUID();
      members.add(
          new Member(identity, identity, player.level().dimension().location(), species.health));
    }
    var fresh =
        new Group(
            species,
            learned(player, PERSISTENCE) ? 0 : now + TEMPORARY_TICKS,
            learned(player, species.node + "_damage"),
            learned(player, species.node + "_protection"),
            null,
            members);
    var placed = place(player, fresh);
    if (!placed.reason().isEmpty()) return placed.reason();
    var state = BeastmasterState.get(player.server);
    var previous = state.owner(player.getUUID()).group();
    int delay = summonCooldown(player);
    state.put(player.getUUID(), now + delay, delay, fresh.withMembers(placed.members()));
    discard(player.server, previous);
    var level = player.serverLevel();
    level.playSound(
        null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS);
    for (var member : placed.members()) {
      var entity = level.getEntity(member.entityId());
      if (entity != null)
        level.sendParticles(
            ParticleTypes.POOF,
            entity.getX(),
            entity.getY() + 0.35,
            entity.getZ(),
            8,
            0.3,
            0.25,
            0.3,
            0.02);
    }
    return "";
  }

  /** Called only after a successful paid Waystone move has settled. */
  public static void waystoneArrived(ServerPlayer player) {
    BeastmasterShipFollow.clear(player);
    reconcile(player);
    var state = BeastmasterState.get(player.server);
    var owner = state.owner(player.getUUID());
    var previous = owner.group();
    if (previous == null || !previous.persistent()) return;
    var destination = player.level().dimension().location();
    var survivors = new ArrayList<Member>(previous.members().size());
    for (var member : previous.members()) {
      var entity = loaded(player.server, member);
      if (entity == null) survivors.add(member);
      else if (entity instanceof LivingEntity living && living.isAlive())
        survivors.add(member.withHealth(living.getHealth()));
    }
    var pending =
        survivors.isEmpty()
            ? null
            : new Group(
                previous.species(),
                0,
                previous.stronger(),
                previous.protectedGroup(),
                destination,
                survivors);
    state.put(player.getUUID(), owner.cooldownUntil(), pending);
    discard(player.server, previous);
    retryArrival(player);
  }

  private static void retryArrival(ServerPlayer player) {
    var state = BeastmasterState.get(player.server);
    var owner = state.owner(player.getUUID());
    var group = owner.group();
    if (group == null || !player.level().dimension().location().equals(group.destination())) return;
    var landed = place(player, group);
    if (landed.reason().isEmpty()) {
      var arrived =
          new Group(
              group.species(), 0, group.stronger(), group.protectedGroup(), null, landed.members());
      state.put(player.getUUID(), owner.cooldownUntil(), arrived);
    }
  }

  public static void reconcile(ServerPlayer player) {
    var state = BeastmasterState.get(player.server);
    var owner = state.owner(player.getUUID());
    var group = owner.group();
    if (group == null) {
      if (owner.cooldownUntil() <= now(player.server)) state.put(player.getUUID(), 0, null);
      return;
    }
    if (expired(group, player.server)) {
      dismiss(player);
      return;
    }
    if (!ProgressionBridge.categoriesAvailable()) return;
    if (!learned(player, group.species().node)
        || group.persistent() && !learned(player, PERSISTENCE)) {
      dismiss(player);
      return;
    }

    boolean stronger = learned(player, group.species().node + "_damage");
    boolean protection = learned(player, group.species().node + "_protection");
    if (stronger != group.stronger() || protection != group.protectedGroup()) {
      var updated =
          new Group(
              group.species(),
              group.expiresAt(),
              stronger,
              protection,
              group.destination(),
              group.members());
      state.put(player.getUUID(), owner.cooldownUntil(), updated);
      for (var member : group.members()) {
        if (loaded(player.server, member) instanceof Mob mob) setDamage(mob, updated);
      }
    }
  }

  private static void dismiss(ServerPlayer player) {
    var state = BeastmasterState.get(player.server);
    var owner = state.owner(player.getUUID());
    state.put(player.getUUID(), owner.cooldownUntil(), null);
    discard(player.server, owner.group());
  }

  private static void discard(MinecraftServer server, @Nullable Group group) {
    if (group == null) return;
    for (var member : group.members()) {
      var entity = loaded(server, member);
      if (entity != null) entity.discard();
    }
  }

  private static Arrival place(ServerPlayer player, Group group) {
    var level = player.serverLevel();
    var type = BuiltInRegistries.ENTITY_TYPE.getOptional(group.species().entityType).orElse(null);
    if (type == null) return Arrival.refused("beastmaster_species_unavailable");
    var placements = new ArrayList<Placement>(group.members().size());
    var occupied = new ArrayList<AABB>(group.members().size());
    for (var member : group.members()) {
      if (!(type.create(level) instanceof PathfinderMob mob))
        return Arrival.refused("beastmaster_species_unavailable");
      if (!placeNear(player, mob, occupied)) return Arrival.refused("beastmaster_no_space");
      mob.getPersistentData().putUUID(OWNER, player.getUUID());
      configure(mob, group, player.getUUID(), member.health());
      applyName(mob, member.name());
      occupied.add(mob.getBoundingBox());
      placements.add(
          new Placement(
              mob,
              new Member(
                  member.identity(),
                  mob.getUUID(),
                  level.dimension().location(),
                  mob.getHealth(),
                  member.name())));
    }

    // A member can join only its committed roster. Reserve these entities during the atomic
    // attempt.
    boolean complete = false;
    try {
      for (var placement : placements) {
        var mob = placement.mob();
        SPAWNING.add(mob);
        try {
          if (!level.addFreshEntity(mob) || mob.isRemoved())
            return Arrival.refused("beastmaster_spawn_refused");
        } finally {
          SPAWNING.remove(mob);
        }
      }
      complete = true;
      return new Arrival(placements.stream().map(Placement::member).toList(), "");
    } finally {
      if (!complete) {
        for (var placement : placements) {
          if (placement.mob().isAddedToLevel()) placement.mob().discard();
        }
      }
    }
  }

  private static boolean placeNear(ServerPlayer player, PathfinderMob mob, List<AABB> occupied) {
    Vec3 position = landingNear(player, mob, occupied, false);
    if (position == null) return false;
    mob.moveTo(position, player.getYRot(), 0);
    return true;
  }

  @Nullable
  static Vec3 shoreLandingNear(ServerPlayer player, PathfinderMob mob) {
    return landingNear(player, mob, List.of(), true);
  }

  @Nullable
  private static Vec3 landingNear(
      ServerPlayer player, PathfinderMob mob, List<AABB> occupied, boolean onShore) {
    var level = player.serverLevel();
    var origin = player.blockPosition();
    for (int radius = 1; radius <= 3; radius++) {
      for (int x = -radius; x <= radius; x++) {
        for (int z = -radius; z <= radius; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
          for (int height : LANDING_HEIGHTS) {
            var position = origin.offset(x, height, z);
            if (!level.isLoaded(position)) continue;
            Vec3 landing = Vec3.atBottomCenterOf(position);
            AABB bounds = mob.getBoundingBox().move(landing.subtract(mob.position()));
            if (!bounds.intersects(player.getBoundingBox().inflate(0.1))
                && occupied.stream().noneMatch(bounds::intersects)
                && level.getWorldBorder().isWithinBounds(bounds)
                && level.noCollision(mob, bounds)
                && !level.containsAnyLiquid(bounds)
                && safeFooting(mob, level, position.getY(), bounds, onShore)) return landing;
          }
        }
      }
    }
    return null;
  }

  private static boolean safeFooting(
      PathfinderMob mob, ServerLevel level, int y, AABB bounds, boolean onShore) {
    for (int x = (int) Math.floor(bounds.minX); x <= (int) Math.floor(bounds.maxX - 1.0E-5); x++) {
      for (int z = (int) Math.floor(bounds.minZ);
          z <= (int) Math.floor(bounds.maxZ - 1.0E-5);
          z++) {
        var floor = new BlockPos(x, y - 1, z);
        if (!level.isLoaded(floor)) return false;
        var surface = level.getBlockState(floor);
        if (!surface.isFaceSturdy(level, floor, Direction.UP)
            || surface.is(Blocks.MAGMA_BLOCK)
            || surface.is(Blocks.CAMPFIRE)
            || surface.is(Blocks.SOUL_CAMPFIRE)) return false;
        if (onShore && !walkableShore(mob, level, floor.above())) return false;
      }
    }
    return true;
  }

  private static boolean walkableShore(PathfinderMob mob, ServerLevel level, BlockPos feet) {
    var context = new PathfindingContext(level, mob);
    var pathType = WalkNodeEvaluator.getPathTypeStatic(context, feet.mutable());
    if (pathType == PathType.WALKABLE) return true;
    if (pathType != PathType.WATER_BORDER) return false;
    // An early water neighbour can mask a hazard on the opposite side of a pier.
    for (var nearby : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 1, 1))) {
      if (!level.isLoaded(nearby)) return false;
      switch (context.getPathTypeFromState(nearby.getX(), nearby.getY(), nearby.getZ())) {
        case DAMAGE_FIRE, DANGER_FIRE, LAVA, DAMAGE_OTHER, DANGER_OTHER, DAMAGE_CAUTIOUS -> {
          return false;
        }
        default -> {}
      }
    }
    return true;
  }

  private static void configure(PathfinderMob mob, Group group, UUID owner, float health) {
    if (mob instanceof Wolf wolf) {
      wolf.setOwnerUUID(owner);
      wolf.setTame(true, false);
      wolf.setOrderedToSit(false);
      wolf.setInSittingPose(false);
      wolf.setPersistentAngerTarget(null);
    }
    if (mob instanceof Fox fox) fox.setSitting(false);
    var healthAttribute = mob.getAttribute(Attributes.MAX_HEALTH);
    if (healthAttribute != null) healthAttribute.setBaseValue(group.species().health);
    mob.setHealth(Math.min(mob.getMaxHealth(), health));
    setDamage(mob, group);
    mob.setCanPickUpLoot(false);
    mob.setPersistenceRequired();
    mob.removeAllGoals(goal -> true);
    mob.targetSelector.removeAllGoals(goal -> true);
    mob.goalSelector.addGoal(0, new FloatGoal(mob));
    mob.goalSelector.addGoal(1, new MeleeAttackGoal(mob, 1.2, true));
  }

  private static void setDamage(Mob mob, Group group) {
    var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
    if (attack != null)
      attack.setBaseValue(group.species().damage * (group.stronger() ? 1.5 : 1.0));
  }

  private static void tickPlayer(PlayerTickEvent.Post event) {
    if (event.getEntity() instanceof ServerPlayer player
        && player.isAlive()
        && player.tickCount % ACTION_CHECK_TICKS == 0) {
      reconcile(player);
      retryArrival(player);
    }
  }

  private static void tickCompanion(EntityTickEvent.Pre event) {
    if (!(event.getEntity() instanceof PathfinderMob mob)
        || !(mob.level() instanceof ServerLevel level)) return;
    var id = ownerId(mob);
    if (id == null) {
      if (mob instanceof Wolf wolf) {
        if (wolf.isTame()
            && wolf.tickCount % ACTION_CHECK_TICKS == 0
            && followToShore(wolf, wolf.getOwner() instanceof ServerPlayer player ? player : null))
          return;
        tickTamedWolf(wolf, level);
      }
      return;
    }
    if (SPAWNING.contains(mob)) return;
    var group = activeGroup(mob, level);
    if (group == null) {
      mob.discard();
      event.setCanceled(true);
      return;
    }
    if (mob.tickCount % ACTION_CHECK_TICKS != 0) return;
    updateHealth(mob, level, group);
    var owner = level.getServer().getPlayerList().getPlayer(id);
    if (followToShore(mob, owner)) return;
    if (owner == null || !owner.isAlive() || owner.level() != level) {
      mob.setTarget(null);
      mob.getNavigation().stop();
      return;
    }
    control(mob, owner);
  }

  private static boolean followToShore(PathfinderMob mob, @Nullable ServerPlayer owner) {
    if (!BeastmasterShipFollow.follow(mob, owner)) return false;
    COMMANDS.remove(mob);
    return true;
  }

  private static void tickTamedWolf(Wolf wolf, ServerLevel level) {
    var command = COMMANDS.get(wolf);
    if (command == null) return;
    var owner = commandOwner(wolf, level, command);
    var target = command.target();
    if (owner == null
        || target != null && !inFocusRange(owner, target)
        || target == null && wolf.distanceToSqr(owner) <= 3 * 3) {
      COMMANDS.remove(wolf);
      if (target != null && wolf.getTarget() == target) wolf.setTarget(null);
      return;
    }
    if (target == null && wolf.tickCount % ACTION_CHECK_TICKS == 0) recall(wolf, owner);
    else if (target != null && wolf.getTarget() != target) wolf.setTarget(target);
  }

  private static void keepWolfTarget(LivingChangeTargetEvent event) {
    if (!(event.getEntity() instanceof Wolf wolf)
        || !(wolf.level() instanceof ServerLevel level)
        || ownerId(wolf) != null) return;
    var command = COMMANDS.get(wolf);
    if (command == null) return;
    var owner = commandOwner(wolf, level, command);
    var target = command.target();
    if (owner != null && (target == null || inFocusRange(owner, target))) {
      // Native wolf defense goals resume after the brief player order.
      event.setNewAboutToBeSetTarget(target);
    }
  }

  @Nullable
  private static ServerPlayer commandOwner(Wolf wolf, ServerLevel level, Command command) {
    var id = wolf.getOwnerUUID();
    if (!command.owner().equals(id)
        || !wolf.isTame()
        || wolf.isOrderedToSit()
        || command.until() <= now(level.getServer())) return null;
    var owner = level.getServer().getPlayerList().getPlayer(id);
    return owner != null
            && owner.isAlive()
            && owner.level() == level
            && wolf.distanceToSqr(owner) <= FOLLOW_RANGE * FOLLOW_RANGE
        ? owner
        : null;
  }

  private static void control(PathfinderMob mob, ServerPlayer owner) {
    var command = COMMANDS.get(mob);
    long now = now(owner.server);
    if (command != null && command.until() > now) {
      var target = command.target();
      if (target == null) {
        recall(mob, owner);
        return;
      }
      if (inFocusRange(owner, target)) {
        mob.setTarget(target);
        return;
      }
    }
    COMMANDS.remove(mob);
    var attacking = owner.getLastHurtMob();
    boolean recentlyAttacked = owner.tickCount - owner.getLastHurtMobTimestamp() <= COMMAND_TICKS;
    if (recentlyAttacked
        && safeTarget(owner, attacking)
        && owner.distanceToSqr(attacking) <= 16 * 16) {
      mob.setTarget(attacking);
      return;
    }
    var attacker = owner.getLastHurtByMob();
    if (hostile(owner, attacker) && owner.distanceToSqr(attacker) <= 16 * 16) {
      mob.setTarget(attacker);
      return;
    }
    var target = mob.getTarget();
    if (hostile(owner, target) && owner.distanceToSqr(target) <= 16 * 16) return;
    if (mob.distanceToSqr(owner) <= 16 * 16) {
      var nearby =
          mob.level()
              .getEntitiesOfClass(
                  LivingEntity.class,
                  mob.getBoundingBox().inflate(10),
                  candidate -> hostile(owner, candidate) && mob.hasLineOfSight(candidate));
      target = nearby.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
      if (target != null) {
        mob.setTarget(target);
        return;
      }
    }
    recall(mob, owner);
  }

  private static void recall(PathfinderMob mob, ServerPlayer owner) {
    mob.setTarget(null);
    double distance = mob.distanceToSqr(owner);
    if (distance > 3 * 3 && distance <= FOLLOW_RANGE * FOLLOW_RANGE) {
      mob.getNavigation().moveTo(owner, 1.2);
    } else {
      mob.getNavigation().stop();
    }
  }

  @Nullable
  private static LivingEntity focusTarget(ServerPlayer owner) {
    var start = owner.getEyePosition();
    // The vanilla view-vector helper samples the previous rotation at partial tick zero.
    var ray = owner.getLookAngle().scale(FOCUS_RANGE);
    var level = owner.serverLevel();
    var block =
        level.clip(
            new ClipContext(
                start, start.add(ray), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
    var hit =
        ProjectileUtil.getEntityHitResult(
            level,
            owner,
            start,
            block.getLocation(),
            owner.getBoundingBox().expandTowards(ray).inflate(1),
            entity ->
                entity.isPickable()
                    && !owner.getUUID().equals(ownerId(entity))
                    && !(entity instanceof TamableAnimal animal
                        && owner.getUUID().equals(animal.getOwnerUUID())),
            0);
    return hit != null && hit.getEntity() instanceof LivingEntity target ? target : null;
  }

  private static boolean inFocusRange(ServerPlayer owner, @Nullable LivingEntity target) {
    if (target == null || !focusEligible(owner, target)) return false;
    var box = target.getBoundingBox();
    var center = box.getCenter();
    var worldCenter = Sable.HELPER.projectOutOfSubLevel(owner.level(), center);
    var eye = Sable.HELPER.projectOutOfSubLevel(owner.level(), owner.getEyePosition());
    return box.move(worldCenter.subtract(center)).distanceToSqr(eye) <= FOCUS_RANGE * FOCUS_RANGE;
  }

  private static boolean focusEligible(ServerPlayer owner, @Nullable LivingEntity target) {
    return target instanceof Mob mob
        && safeTarget(owner, target)
        && !mob.isLeashed()
        && mob.countPlayerPassengers() == 0
        && !(target instanceof Saddleable saddleable && saddleable.isSaddled())
        && !(target instanceof Bucketable animal && animal.fromBucket())
        && !(target instanceof Allay allay
            && allay.getBrain().hasMemoryValue(MemoryModuleType.LIKED_PLAYER))
        && !(target instanceof Npc)
        && !(target instanceof IronGolem)
        && !(target instanceof SnowGolem)
        && !(target instanceof AbstractHorse horse && horse.isTamed())
        && !(target instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
        && !domesticated(target);
  }

  private static boolean domesticated(LivingEntity target) {
    if (!ModList.get().isLoaded("animalhusbandry")) return false;
    var care = target.getExistingDataOrNull(ModAttachmentsImpl.CARE_DATA);
    return care != null
        && (care.isDomesticated || care.ownerUUID != null || !care.coOwners.isEmpty());
  }

  private static boolean hostile(ServerPlayer owner, @Nullable LivingEntity target) {
    return target instanceof Enemy && safeTarget(owner, target);
  }

  private static boolean safeTarget(ServerPlayer owner, @Nullable LivingEntity target) {
    return target != null
        && target.isAlive()
        && target.level() == owner.level()
        && !(target instanceof Player)
        && !(target instanceof TamableAnimal tamable && tamable.isTame())
        && ownerId(target) == null
        && !owner.isAlliedTo(target);
  }

  private static List<PathfinderMob> localMembers(ServerPlayer owner, Group group) {
    var result = new ArrayList<PathfinderMob>(group.members().size());
    for (var member : group.members()) {
      if (loaded(owner.server, member) instanceof PathfinderMob mob
          && mob.isAlive()
          && mob.level() == owner.level()
          && mob.distanceToSqr(owner) <= FOLLOW_RANGE * FOLLOW_RANGE) result.add(mob);
    }
    return result;
  }

  @Nullable
  private static Entity loaded(MinecraftServer server, Member member) {
    var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, member.dimension()));
    return level == null ? null : level.getEntity(member.entityId());
  }

  @Nullable
  private static Group currentGroup(ServerPlayer owner) {
    var group = BeastmasterState.get(owner.server).owner(owner.getUUID()).group();
    return group == null || expired(group, owner.server) ? null : group;
  }

  @Nullable
  private static Group activeGroup(Entity entity, ServerLevel level) {
    var id = ownerId(entity);
    if (id == null) return null;
    var server = level.getServer();
    var group = BeastmasterState.get(server).owner(id).group();
    if (group == null || group.destination() != null || expired(group, server)) return null;
    var member = group.member(entity.getUUID());
    return member != null && member.dimension().equals(level.dimension().location()) ? group : null;
  }

  private static boolean expired(Group group, MinecraftServer server) {
    return !group.persistent() && group.expiresAt() <= now(server);
  }

  private static long now(MinecraftServer server) {
    return server.overworld().getGameTime();
  }

  @Nullable
  private static UUID ownerId(Entity entity) {
    if (!(entity instanceof Fox)
        && !(entity instanceof Wolf)
        && !Species.BEAR.entityType.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())))
      return null;
    var data = entity.getPersistentData();
    return data.hasUUID(OWNER) ? data.getUUID(OWNER) : null;
  }

  private static void join(EntityJoinLevelEvent event) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || !(event.getEntity() instanceof PathfinderMob mob)
        || SPAWNING.contains(mob)) return;
    var owner = ownerId(mob);
    if (owner == null || level.getServer().overworld() == null) return;
    var group = activeGroup(mob, level);
    var member = group == null ? null : group.member(mob.getUUID());
    if (member == null || !mob.isAlive()) event.setCanceled(true);
    else {
      configure(mob, group, owner, Math.min(mob.getHealth(), member.health()));
      applyName(mob, member.name());
    }
  }

  private static void leave(EntityLeaveLevelEvent event) {
    if (!(event.getLevel() instanceof ServerLevel level)
        || !(event.getEntity() instanceof PathfinderMob mob)
        || level.getServer().overworld() == null) return;
    var group = activeGroup(mob, level);
    if (group == null) return;
    // Chunk tracking can end before NeoForge assigns an unload reason.
    var reason = mob.getRemovalReason();
    if (reason != null && reason.shouldDestroy()) removeMember(mob, level, group);
    else updateHealth(mob, level, group);
  }

  private static void updateHealth(Mob mob, ServerLevel level, Group group) {
    var member = group.member(mob.getUUID());
    if (member != null && mob.getHealth() > 0 && mob.getHealth() != member.health()) {
      var replacement = member.withHealth(mob.getHealth());
      rewriteMembers(
          mob,
          level,
          group,
          group.members().stream().map(old -> old.equals(member) ? replacement : old).toList());
    }
  }

  private static void removeMember(Entity mob, ServerLevel level, Group group) {
    rewriteMembers(
        mob,
        level,
        group,
        group.members().stream()
            .filter(member -> !member.entityId().equals(mob.getUUID()))
            .toList());
  }

  private static void rewriteMembers(
      Entity mob, ServerLevel level, Group group, List<Member> members) {
    var owner = ownerId(mob);
    if (owner == null) return;
    var state = BeastmasterState.get(level.getServer());
    state.put(
        owner,
        state.owner(owner).cooldownUntil(),
        members.isEmpty() ? null : group.withMembers(members));
  }

  private static void death(LivingDeathEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) {
      BeastmasterShipFollow.clear(player);
      dismiss(player);
    } else if (event.getEntity().level() instanceof ServerLevel level) {
      var group = activeGroup(event.getEntity(), level);
      if (group != null) removeMember(event.getEntity(), level, group);
    }
  }

  private static void incoming(LivingIncomingDamageEvent event) {
    if (!(event.getEntity().level() instanceof ServerLevel level)) return;
    var source = event.getSource().getEntity();
    if (source != null && ownerId(source) != null) {
      var group = activeGroup(source, level);
      var owner = level.getServer().getPlayerList().getPlayer(ownerId(source));
      if (group == null || owner == null || !safeTarget(owner, event.getEntity())) {
        event.setCanceled(true);
        return;
      }
    }
    var group = activeGroup(event.getEntity(), level);
    if (group != null && group.protectedGroup()) event.setAmount(event.getAmount() * 0.75F);
  }

  private static void damaged(LivingDamageEvent.Post event) {
    if (!(event.getEntity().level() instanceof ServerLevel level)) return;
    if (event.getEntity() instanceof Mob mob) {
      var group = activeGroup(mob, level);
      if (group != null) updateHealth(mob, level, group);
    }
    if (!(event.getSource().getEntity() instanceof Mob companion)
        || activeGroup(companion, level) == null) return;
    var owner = level.getServer().getPlayerList().getPlayer(ownerId(companion));
    if (owner != null) {
      var subclass = RaceIdentity.subclass(owner);
      PracticeActions.awardRangerSummonHit(
          owner, event, subclass != null && subclass.id().equals("beastmaster"));
    }
  }

  private static void protectDrops(LivingDropsEvent event) {
    if (ownerId(event.getEntity()) != null) event.setCanceled(true);
  }

  private static void protectExperience(LivingExperienceDropEvent event) {
    if (ownerId(event.getEntity()) != null) event.setDroppedExperience(0);
  }

  private static void interact(PlayerInteractEvent.EntityInteract event) {
    var owner = ownerId(event.getTarget());
    if (owner == null) return;
    event.setCanceled(true);
    if (!(event.getEntity() instanceof ServerPlayer player)
        || !owner.equals(player.getUUID())
        || !PracticeActions.personal(player)
        || !player.isAlive()
        || !(event.getTarget() instanceof Mob companion)
        || !companion.isAlive()
        || companion.getHealth() >= companion.getMaxHealth()) return;
    var level = player.serverLevel();
    var group = activeGroup(companion, level);
    var stack = event.getItemStack();
    if (group == null || !stack.is(group.species().food)) return;
    float before = companion.getHealth();
    companion.heal(FOOD_HEALING);
    if (companion.getHealth() <= before) return;
    stack.consume(1, player);
    updateHealth(companion, level, group);
    event.setCancellationResult(InteractionResult.CONSUME);
  }

  private static void interactSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
    if (ownerId(event.getTarget()) != null) event.setCanceled(true);
  }

  private static void grief(EntityMobGriefingEvent event) {
    if (ownerId(event.getEntity()) != null) event.setCanGrief(false);
  }

  private static void changeDimension(EntityTravelToDimensionEvent event) {
    if (ownerId(event.getEntity()) != null) event.setCanceled(true);
  }
}
