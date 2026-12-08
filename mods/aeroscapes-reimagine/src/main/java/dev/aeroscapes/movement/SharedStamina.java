package dev.aeroscapes.movement;

import com.yori3o.yo_hooks.common.compat.sable.SableCompat;
import com.yori3o.yo_hooks.common.entity.HookEntity;
import com.yori3o.yo_hooks.common.util.interfaces.PlayerWithHookData;
import dev.aeroscapes.movement.glider.GliderFlight;
import dev.aeroscapes.survival.SurvivalTalents;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class SharedStamina {
  static final int GRACE_TICKS = 18;
  private static final ResourceLocation LEGACY_EXHAUSTION =
      ResourceLocation.fromNamespaceAndPath("paraglider", "exhaustion");
  private static final AttributeModifier EXHAUSTION =
      new AttributeModifier(
          StaminaReserve.id("stamina_exhaustion"),
          -0.3,
          AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

  private static final Map<ServerPlayer, Sample> SAMPLES = new WeakHashMap<>();

  private SharedStamina() {}

  @SubscribeEvent
  public static void playerTick(PlayerTickEvent.Post event) {
    Player player = event.getEntity();
    if (player instanceof ServerPlayer server) {
      tick(server);
    } else if (player.isLocalPlayer() && blocksFastMovement(player)) {
      stopFastMovement(player);
    }
  }

  public static void tick(ServerPlayer player) {
    if (!player.isAlive()) return;
    var reserve = StaminaReserve.get(player);
    Sample sample = beforeUpdate(player, reserve);
    boolean gliding = GliderFlight.update(player, reserve.hasAvailableStamina());
    Activity activity = activity(player, sample, gliding);
    reserve.tick(delta(player, activity), activity.recoveryDelay);
    afterUpdate(player, reserve, activity);
    StaminaNetwork.sync(player, reserve);
  }

  private static Activity activity(ServerPlayer player, Sample sample, boolean gliding) {
    if (player.isSpectator()) return Activity.UNSUPPORTED;
    if (player.getAbilities().flying)
      return player.isCreative() ? Activity.SUPPORTED : Activity.UNSUPPORTED;
    if (player.isFallFlying()) return Activity.UNSUPPORTED;
    if (sample.zipline) return Activity.ZIPLINE;
    if (sample.handle) return Activity.HANDLE;
    if (sample.conveyor || player.isPassenger()) return Activity.SUPPORTED;
    if (sample.hook != null) return Activity.HOOK;
    if (player.isSwimming()) return Activity.SWIMMING;
    if (player.isInWater())
      return player.onGround() && !player.isUnderWater() ? Activity.SUPPORTED : Activity.WADING;
    if (sample.ascending) return Activity.CLIMBING;
    if (sample.holding) return Activity.UNSUPPORTED;
    if (gliding) return Activity.GLIDING;
    if (player.isSprinting() && !player.isUsingItem() && !sample.falling) return Activity.RUNNING;
    return player.onGround() ? Activity.SUPPORTED : Activity.UNSUPPORTED;
  }

  private static double delta(ServerPlayer player, Activity activity) {
    if (activity.rate > 0) {
      return adjusted(activity.rate, player.getAttributeValue(StaminaReserve.RECOVERY) - 1);
    }
    if (activity.rate == 0 || player.isCreative()) return 0;
    double efficiency = player.getAttributeValue(StaminaReserve.EFFICIENCY) - 1;
    if (activity.efficiency != null)
      efficiency += player.getAttributeValue(activity.efficiency) - 1;
    return adjusted(activity.rate, efficiency) * SurvivalTalents.staminaCost(player);
  }

  private static double adjusted(double delta, double efficiency) {
    if (!Double.isFinite(efficiency)) return delta;
    double factor = 1 + Math.abs(efficiency);
    return (delta > 0) == (efficiency > 0) ? delta * factor : delta / factor;
  }

  public static boolean blocksFastMovement(Player player) {
    return !player.isCreative() && !player.isPassenger() && StaminaReserve.get(player).isDepleted();
  }

  public static boolean blocksHookReel(Player player) {
    return !player.isCreative() && !player.onGround() && StaminaReserve.get(player).isDepleted();
  }

  static void clear(ServerPlayer player) {
    SAMPLES.remove(player);
    if (hasSimulated()) StaminaShipTravel.clear(player);
  }

  public static boolean slippingOnClimbable(Player player) {
    return !player.isCreative()
        && !player.onGround()
        && !player.isPassenger()
        && player.onClimbable()
        && StaminaReserve.get(player).isDepleted();
  }

  public static boolean blocksGlider(ServerPlayer player) {
    Sample sample = sample(player);
    return sample.hook != null
        || sample.holding
        || sample.zipline
        || sample.handle
        || sample.conveyor;
  }

  /** Reports a native anchored rope bearing weight even when the player stays still. */
  public static boolean isUnsupportedHook(Player player) {
    if (player instanceof ServerPlayer server && hasSimulated()) {
      if (StaminaShipTravel.onZipline(server)
          || StaminaShipTravel.onHandle(server)
          || StaminaShipTravel.onConveyor(server)) return false;
    }
    return unsupportedHook(player) != null;
  }

  private static Sample beforeUpdate(ServerPlayer player, StaminaReserve reserve) {
    SurvivalTalents.refreshStamina(player);
    Sample sample = sample(player);
    boolean supported = player.onGround() || player.isPassenger();
    sample.zipline = hasSimulated() && StaminaShipTravel.onZipline(player);
    sample.conveyor = !sample.zipline && hasSimulated() && StaminaShipTravel.onConveyor(player);
    if ((supported && !sample.zipline) || !reserve.isDepleted()) {
      sample.exhaustionTick = Integer.MIN_VALUE;
      sample.warned = null;
    }
    sample.ascent(player);
    sample.hook = unsupportedHook(player);
    if (!supported
        && sample.slippingHook != null
        && sample.slippingHook == controlledHook(player)) {
      sample.hook = sample.slippingHook;
    } else {
      sample.slippingHook = null;
    }
    sample.handle =
        !supported
            && !sample.conveyor
            && !player.getAbilities().flying
            && !player.isInWaterOrBubble()
            && hasSimulated()
            && StaminaShipTravel.onHandle(player);
    if (blocksFastMovement(player)) stopFastMovement(player);
    return sample;
  }

  private static void afterUpdate(ServerPlayer player, StaminaReserve reserve, Activity activity) {
    if (blocksFastMovement(player)) stopFastMovement(player);
    applyExhaustionSpeed(
        player, reserve.isDepleted() && !player.isCreative() && !player.isSpectator());
    if (player.isCreative() || !reserve.isDepleted()) return;
    switch (activity) {
      case HOOK -> exhausted(player, Restraint.HOOK);
      case HANDLE -> exhausted(player, Restraint.HANDLE);
      case ZIPLINE -> exhausted(player, Restraint.ZIPLINE);
      default -> {}
    }
  }

  private static void applyExhaustionSpeed(ServerPlayer player, boolean exhausted) {
    var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
    if (speed == null) return;
    speed.removeModifier(LEGACY_EXHAUSTION);
    if (exhausted) {
      if (!speed.hasModifier(EXHAUSTION.id())) speed.addTransientModifier(EXHAUSTION);
    } else {
      speed.removeModifier(EXHAUSTION.id());
    }
  }

  private static void stopFastMovement(Player player) {
    if (player.isSprinting()) player.setSprinting(false);
    if (player.isSwimming()) player.setSwimming(false);
  }

  private static void exhausted(ServerPlayer player, Restraint restraint) {
    Sample sample = sample(player);
    if (sample.exhaustionTick == Integer.MIN_VALUE) sample.exhaustionTick = player.tickCount;
    if (sample.warned != restraint) {
      sample.warned = restraint;
      player.displayClientMessage(Component.translatable(restraint.warning), true);
    }

    if (player.tickCount - sample.exhaustionTick < GRACE_TICKS) {
      if (restraint == Restraint.HOOK && sample.hook != null) {
        sample.slippingHook = sample.hook;
        sample.hook.setLength(Math.min(sample.hook.getMaxRange(), sample.hook.getLength() + 0.07F));
      }
      return;
    }

    switch (restraint) {
      case HOOK -> {
        if (sample.hook != null) sample.hook.discard();
        sample.slippingHook = null;
      }
      case HANDLE -> StaminaShipTravel.releaseHandle(player);
      case ZIPLINE -> StaminaShipTravel.releaseZipline(player);
    }
  }

  private static @Nullable HookEntity unsupportedHook(Player player) {
    if (!ModList.get().isLoaded("yo_hooks")
        || !player.isAlive()
        || player.isCreative()
        || player.isSpectator()
        || player.onGround()
        || player.isPassenger()
        || player.isInWaterOrBubble()
        || player.isFallFlying()
        || player.getAbilities().flying) return null;

    HookEntity hook = controlledHook(player);
    if (hook == null) return null;
    Vec3 anchor = SableCompat.getHookPos(hook.position(), hook);
    if (anchor == null) return null;
    Vec3 eye = player.getEyePosition();
    if (hasSable()) eye = Sable.HELPER.projectOutOfSubLevel(player.level(), eye);
    Vec3 towardAnchor = anchor.subtract(eye);
    if (towardAnchor.y <= 0.1 || towardAnchor.length() + 0.12 < hook.getLength()) return null;
    return hook;
  }

  private static @Nullable HookEntity controlledHook(Player player) {
    if (!(player instanceof PlayerWithHookData data)) return null;
    HookEntity hook = data.yo_hooks$getHook();
    return hook != null && !hook.isRemoved() && hook.isInBlock() && hook.isControlledBy(player)
        ? hook
        : null;
  }

  private static boolean hasSable() {
    return ModList.get().isLoaded("sable");
  }

  private static boolean hasSimulated() {
    return ModList.get().isLoaded("simulated") && hasSable();
  }

  private static Sample sample(ServerPlayer player) {
    return SAMPLES.computeIfAbsent(player, key -> new Sample());
  }

  private enum Activity {
    SUPPORTED(20, 0, null),
    UNSUPPORTED(0, 0, null),
    RUNNING(-5, 10, StaminaReserve.RUNNING_EFFICIENCY),
    SWIMMING(-6, 10, StaminaReserve.SWIMMING_EFFICIENCY),
    WADING(-3, 10, null),
    CLIMBING(-3, 10, null),
    HOOK(-3, 10, null),
    HANDLE(-3, 10, null),
    ZIPLINE(-0.5, 10, null),
    GLIDING(-3, 10, StaminaReserve.GLIDING_EFFICIENCY);

    private final double rate;
    private final int recoveryDelay;
    private final @Nullable Holder<Attribute> efficiency;

    Activity(double rate, int recoveryDelay, @Nullable Holder<Attribute> efficiency) {
      this.rate = rate;
      this.recoveryDelay = recoveryDelay;
      this.efficiency = efficiency;
    }
  }

  private enum Restraint {
    HOOK("aeroscapes_reimagine.stamina.hook_slip"),
    HANDLE("aeroscapes_reimagine.stamina.handle_slip"),
    ZIPLINE("aeroscapes_reimagine.stamina.zipline_slip");

    private final String warning;

    Restraint(String warning) {
      this.warning = warning;
    }
  }

  private static final class Sample {
    private Level level;
    private SubLevel body;
    private boolean climbing;
    private double height;
    private boolean ascending;
    private boolean falling;
    private boolean holding;
    private HookEntity hook;
    private HookEntity slippingHook;
    private boolean handle;
    private boolean zipline;
    private boolean conveyor;
    private int exhaustionTick = Integer.MIN_VALUE;
    private Restraint warned;

    private void ascent(ServerPlayer player) {
      var currentLevel = player.level();
      SubLevel currentBody = hasSable() ? Sable.HELPER.getTrackingSubLevel(player) : null;
      double currentHeight =
          currentBody == null
              ? player.getY()
              : currentBody
                  .logicalPose()
                  .transformPositionInverse(
                      Sable.HELPER.projectOutOfSubLevel(player.level(), player.position()))
                  .y;
      double rise = currentHeight - height;
      boolean sameBody = level == currentLevel && body == currentBody;
      falling = !player.onGround() && (player.fallDistance > 0 || sameBody && rise < 0);
      boolean onClimbable =
          !player.isInWaterOrBubble() && !player.isPassenger() && player.onClimbable();
      ascending =
          onClimbable && climbing && sameBody && !player.onGround() && rise > 0.01 && rise <= 0.32;
      holding = onClimbable && !player.onGround();
      level = currentLevel;
      body = currentBody;
      climbing = onClimbable;
      height = currentHeight;
    }
  }
}
