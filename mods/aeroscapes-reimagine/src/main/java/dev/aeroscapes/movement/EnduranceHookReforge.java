package dev.aeroscapes.movement;

import dev.aeroscapes.equipment.ReforgeProfiles;
import dev.aeroscapes.mixin.reforge.endurance.EnduranceHookGeometryAccess;
import io.github.alittlemorecraft.endurance.hook.Hooks;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class EnduranceHookReforge {
  public static final float HUNGER_SCALE = 1.1F;
  private static final ClientDeployment CLIENT = new ClientDeployment();

  private EnduranceHookReforge() {}

  public static int reelBonus(ItemStack stack, boolean ascent) {
    return switch (ReforgeProfiles.basePath(stack)) {
      case "hook_poor" -> -10;
      case "hook_fine" -> 12;
      case "hook_exceptional" -> 22;
      case "hook_epic_ascent", "hook_legendary_stabilizer" -> ascent ? 30 : 15;
      case "hook_epic_descent" -> ascent ? 15 : 30;
      default -> 0;
    };
  }

  public static float reelMultiplier(ItemStack stack, boolean ascent) {
    return (100 + reelBonus(stack, ascent)) / 100.0F;
  }

  public static double payOut(double speed, ItemStack hook) {
    return speed > 0 ? speed * reelMultiplier(hook, false) : speed;
  }

  public static void exhaust(ServerPlayer player, ItemStack hook, float amount) {
    player.causeFoodExhaustion(HookReforgeBonuses.of(hook).applyHungerSaving(amount));
  }

  public static @Nullable Deployment deployment(ServerPlayer player) {
    return Hooks.anchorIdentity(player) instanceof Deployment active ? active : null;
  }

  public static boolean taut(Player player) {
    if (!(player instanceof ServerPlayer server)) return player.isLocalPlayer() && CLIENT.taut;
    var active = deployment(server);
    if (active == null || active.aeroscapes$travelPoints().isEmpty()) return false;
    var points = active.aeroscapes$travelPoints();
    var from = EnduranceHookGeometryAccess.aeroscapes$worldEye(player);
    double total = 0;
    for (var point : points) {
      total += from.distanceTo(point);
      from = point;
    }
    return total >= active.aeroscapes$length();
  }

  public static void clearClientHook() {
    CLIENT.stack = ItemStack.EMPTY;
    CLIENT.taut = false;
    CLIENT.usedCatch = false;
  }

  public static void beginClientTravel() {
    CLIENT.taut = false;
  }

  public static void setClientStack(ItemStack stack) {
    CLIENT.stack = stack;
  }

  public static ItemStack clientStack() {
    return CLIENT.stack;
  }

  public static Vec3 stabilize(
      Player player,
      Vec3 adjusted,
      Vec3 incoming,
      Vec3 playerFromPivot,
      double radius,
      double length) {
    var server = player instanceof ServerPlayer actual ? deployment(actual) : null;
    var stack =
        server == null
            ? player.isLocalPlayer() ? CLIENT.stack : ItemStack.EMPTY
            : server.aeroscapes$stack();
    if (stack.isEmpty()) return adjusted;

    boolean taut = playerFromPivot.lengthSqr() >= radius * radius;
    if (player.isLocalPlayer()) CLIENT.taut = taut;
    String profile = ReforgeProfiles.path(stack);
    if (profile.equals("hook_legendary_stabilizer")) {
      return player.isShiftKeyDown() ? adjustSway(adjusted, playerFromPivot, 0.45) : adjusted;
    }
    if (!taut) return adjusted;
    return switch (profile) {
      case "hook_poor_with_sway" -> adjustSway(adjusted, playerFromPivot, -0.12);
      case "hook_fine_with_steadiness" ->
          adjusted.horizontalDistanceSqr() < 0.16
              ? adjustSway(adjusted, playerFromPivot, 0.16)
              : adjusted;
      case "hook_exceptional_with_short_rope" ->
          length <= 6.0 ? adjustSway(adjusted, playerFromPivot, 0.22) : adjusted;
      case "hook_epic_descent_with_short_rope" ->
          length <= 8.0 ? adjustSway(adjusted, playerFromPivot, 0.30) : adjusted;
      case "hook_legendary_stabilizer_with_first_catch" ->
          firstCatch(adjusted, incoming, playerFromPivot, server);
      default -> adjusted;
    };
  }

  private static Vec3 adjustSway(Vec3 velocity, Vec3 playerFromPivot, double damping) {
    var radial = playerFromPivot.multiply(1, 0, 1).normalize();
    var lateral = velocity.multiply(1, 0, 1).subtract(radial.scale(velocity.dot(radial)));
    return velocity.subtract(lateral.scale(damping));
  }

  private static Vec3 firstCatch(
      Vec3 velocity, Vec3 previous, Vec3 playerFromPivot, @Nullable Deployment deployment) {
    boolean first =
        deployment != null ? deployment.aeroscapes$takeFirstCatch() : CLIENT.takeCatch();
    if (!first || playerFromPivot.y >= -0.1 || previous.y >= -0.20) return velocity;
    return new Vec3(velocity.x, velocity.y * 0.60, velocity.z);
  }

  public interface Deployment {
    ItemStack aeroscapes$stack();

    List<Vec3> aeroscapes$travelPoints();

    double aeroscapes$length();

    boolean aeroscapes$takeFirstCatch();
  }

  private static final class ClientDeployment {
    private ItemStack stack = ItemStack.EMPTY;
    private boolean taut;
    private boolean usedCatch;

    private boolean takeCatch() {
      if (usedCatch) return false;
      usedCatch = true;
      return true;
    }
  }
}
