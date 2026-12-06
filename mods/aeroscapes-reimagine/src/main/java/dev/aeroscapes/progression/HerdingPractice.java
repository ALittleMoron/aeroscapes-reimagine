package dev.aeroscapes.progression;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class HerdingPractice {
  private static final double BLOCKS_PER_XP = 16;
  private static final double MAX_WALK_STEP = 1;
  private static final Map<ServerLevel, HerdingPractice> LEVELS = new IdentityHashMap<>();

  private final Map<Animal, Following> followers = new IdentityHashMap<>();
  private final Map<ServerPlayer, Practice> players = new WeakHashMap<>();

  private HerdingPractice() {}

  static void register() {
    NeoForge.EVENT_BUS.addListener(HerdingPractice::tick);
    NeoForge.EVENT_BUS.addListener(HerdingPractice::unload);
  }

  public static void follow(
      PathfinderMob mob, @Nullable Player leader, Predicate<ItemStack> food, Object route) {
    if (!(mob instanceof Animal animal) || !(mob.level() instanceof ServerLevel level)) return;
    if (leader instanceof ServerPlayer player && canLead(player, animal, food)) {
      var herd = LEVELS.computeIfAbsent(level, ignored -> new HerdingPractice());
      long tick = level.getGameTime();
      var current = herd.followers.get(animal);
      if (current != null && current.leader == player && current.route == route) {
        current.seen = tick;
      } else {
        herd.followers.put(animal, new Following(player, food, route, tick, animal.tickCount));
      }
    } else {
      stop(mob, route);
    }
  }

  public static void stop(PathfinderMob mob, Object route) {
    if (!(mob instanceof Animal animal) || !(mob.level() instanceof ServerLevel level)) return;
    var herd = LEVELS.get(level);
    if (herd == null) return;
    var current = herd.followers.get(animal);
    if (current != null && current.route == route) herd.followers.remove(animal);
  }

  private static boolean canLead(ServerPlayer player, Animal animal, Predicate<ItemStack> food) {
    return PracticeActions.personal(player)
        && player.isAlive()
        && player.level() == animal.level()
        && !player.isPassenger()
        && !player.getAbilities().flying
        && !player.isFallFlying()
        && !player.isSwimming()
        && animal.isAlive()
        && !animal.isNoAi()
        && !animal.isPassenger()
        && !animal.isVehicle()
        && !animal.isLeashed()
        && (food.test(player.getMainHandItem()) || food.test(player.getOffhandItem()));
  }

  private static void tick(LevelTickEvent.Post event) {
    if (!(event.getLevel() instanceof ServerLevel level)) return;
    var herd = LEVELS.get(level);
    if (herd != null) herd.sample(level.getGameTime());
  }

  private static void unload(LevelEvent.Unload event) {
    if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
  }

  private void sample(long tick) {
    var credited = new IdentityHashMap<ServerPlayer, Double>();
    var entries = followers.entrySet().iterator();
    while (entries.hasNext()) {
      var entry = entries.next();
      var animal = entry.getKey();
      var follow = entry.getValue();
      var player = follow.leader;
      // A native goal can tick every other level tick while its navigation remains active.
      if (tick < follow.seen || tick - follow.seen > 1 || !canLead(player, animal, follow.food)) {
        entries.remove();
        continue;
      }
      var progress = players.computeIfAbsent(player, ignored -> new Practice());
      progress.samplePosition(player.position(), tick);
      if (animal.tickCount == follow.sampledTick) continue;
      follow.sampledTick = animal.tickCount;
      var path = animal.getNavigation().getPath();
      if (path == null || path.isDone() || !path.canReach()) continue;
      double distance = ledDistance(animal, progress.position, progress.movement);
      credited.merge(player, distance, Math::max);
    }
    credited.forEach(
        (player, distance) -> {
          var progress = players.get(player);
          progress.carry += distance;
          if (progress.carry >= BLOCKS_PER_XP) {
            progress.carry -= BLOCKS_PER_XP;
            PracticeActions.herd(player);
          }
        });
  }

  private static double ledDistance(Animal animal, Vec3 leader, Vec3 leaderMove) {
    double dx = animal.getX() - animal.xo;
    double dz = animal.getZ() - animal.zo;
    if (Math.hypot(dx, dz) > MAX_WALK_STEP || leaderMove.horizontalDistance() > MAX_WALK_STEP) {
      return 0;
    }
    double towardX = leader.x - animal.xo;
    double towardZ = leader.z - animal.zo;
    double separation = Math.hypot(towardX, towardZ);
    if (separation == 0) return 0;
    double animalProgress = (dx * towardX + dz * towardZ) / separation;
    double leaderProgress = (leaderMove.x * towardX + leaderMove.z * towardZ) / separation;
    return Math.max(0, Math.min(animalProgress, leaderProgress));
  }

  private static final class Following {
    private final ServerPlayer leader;
    private final Predicate<ItemStack> food;
    private final Object route;
    private long seen;
    private int sampledTick;

    private Following(
        ServerPlayer leader, Predicate<ItemStack> food, Object route, long seen, int sampledTick) {
      this.leader = leader;
      this.food = food;
      this.route = route;
      this.seen = seen;
      this.sampledTick = sampledTick;
    }
  }

  private static final class Practice {
    private Vec3 position = Vec3.ZERO;
    private Vec3 movement = Vec3.ZERO;
    private long sample = Long.MIN_VALUE;
    private double carry;

    private void samplePosition(Vec3 current, long tick) {
      if (sample == tick) return;
      // Network moves arrive between level ticks, so Entity.xo is not the player's last sample.
      movement = sample == tick - 1 ? current.subtract(position) : Vec3.ZERO;
      position = current;
      sample = tick;
    }
  }
}
