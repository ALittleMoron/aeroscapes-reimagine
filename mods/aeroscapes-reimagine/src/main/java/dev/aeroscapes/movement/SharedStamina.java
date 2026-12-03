package dev.aeroscapes.movement;

import com.yori3o.yo_hooks.common.compat.sable.SableCompat;
import com.yori3o.yo_hooks.common.entity.HookEntity;
import com.yori3o.yo_hooks.common.util.interfaces.PlayerWithHookData;
import dev.aeroscapes.survival.SurvivalTalents;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import tictim.paraglider.api.movement.MovementPlugin;
import tictim.paraglider.api.movement.ParagliderPlayerStates;
import tictim.paraglider.api.plugin.ParagliderPlugin;
import tictim.paraglider.api.stamina.Stamina;
import tictim.paraglider.config.Cfg;

@ParagliderPlugin
public final class SharedStamina implements MovementPlugin {
  static final int GRACE_TICKS = 18;
  private static final ResourceLocation HOOK = id("hook_suspension");
  private static final ResourceLocation CLIMBING = id("climbing");
  private static final ResourceLocation HOLDING_CLIMBABLE = id("holding_climbable");
  private static final ResourceLocation HANDLE = id("handle_grip");
  private static final ResourceLocation ZIPLINE = id("zipline");
  private static final ResourceLocation POWERED_CONVEYOR = id("powered_conveyor");
  private static final ResourceLocation RESTING_IN_SHALLOWS = id("resting_in_shallows");
  private static final Map<ServerPlayer, Sample> SAMPLES = new WeakHashMap<>();

  @Override
  public void registerNewStates(PlayerStateRegister register) {
    register.register(HOOK, -3.0);
    register.register(CLIMBING, -3.0);
    register.register(HOLDING_CLIMBABLE, 0.0);
    register.register(HANDLE, -3.0);
    register.register(ZIPLINE, -0.5);
    register.register(POWERED_CONVEYOR, ParagliderPlayerStates.ON_VEHICLE_STAMINA_DELTA);
    register.register(RESTING_IN_SHALLOWS, ParagliderPlayerStates.IDLE_STAMINA_DELTA);
  }

  @Override
  public void registerStateConnections(PlayerStateConnectionRegister register) {
    var idle = ParagliderPlayerStates.IDLE;
    register.connect(idle, ZIPLINE, context -> sample(context.player()).zipline, 6.75);
    register.connect(idle, HANDLE, context -> sample(context.player()).handle, 6.5);
    register.connect(idle, POWERED_CONVEYOR, context -> sample(context.player()).conveyor, 6.25);
    register.connect(idle, HOOK, context -> sample(context.player()).hook != null, 5.5);

    // Native priorities are 5 for fast swimming, 4 for water, 3 for gliding, 2 for sprinting.
    register.connect(idle, CLIMBING, context -> sample(context.player()).ascending, 3.75);
    register.connect(idle, HOLDING_CLIMBABLE, context -> sample(context.player()).holding, 3.5);
    // A carried sprint flag must not outrank free fall once descent begins.
    register.connect(
        idle,
        ParagliderPlayerStates.MIDAIR,
        context -> context.player().isSprinting() && context.accumulatedFallDistance() > 0,
        2.5);
    register.connect(
        idle,
        RESTING_IN_SHALLOWS,
        context -> {
          ServerPlayer player = context.player();
          return player.isInWater() && player.onGround() && !player.isUnderWater();
        },
        4.25);
  }

  @Override
  public void modifyRegisteredStates(PlayerStateModifier modifier) {
    modifier.changeDefaultStaminaDelta(ParagliderPlayerStates.RUNNING, -5.0);
    modifier.changeDefaultStaminaDelta(ParagliderPlayerStates.UNDERWATER, -3.0);
    modifier.changeDefaultStaminaDelta(ParagliderPlayerStates.BREATHING_UNDERWATER, -3.0);
    modifier.changeDefaultStaminaDelta(ParagliderPlayerStates.FLYING, 0.0);
  }

  public static boolean blocksFastMovement(Player player) {
    return !player.isCreative()
        && !player.isPassenger()
        && Cfg.get().runningConsumesStamina()
        && Stamina.get(player).isDepleted();
  }

  public static boolean blocksHookReel(Player player) {
    return !player.isCreative() && !player.onGround() && Stamina.get(player).isDepleted();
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
        && Stamina.get(player).isDepleted();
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

  public static void beforeUpdate(ServerPlayer player) {
    SurvivalTalents.refreshStamina(player);
    Sample sample = sample(player);
    boolean supported = player.onGround() || player.isPassenger();
    sample.zipline = hasSimulated() && StaminaShipTravel.onZipline(player);
    sample.conveyor = !sample.zipline && hasSimulated() && StaminaShipTravel.onConveyor(player);
    if ((supported && !sample.zipline) || !Stamina.get(player).isDepleted()) {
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
  }

  public static void afterUpdate(ServerPlayer player, ResourceLocation state) {
    if (blocksFastMovement(player)) stopFastMovement(player);
    if (player.isCreative() || !Stamina.get(player).isDepleted()) return;
    if (state.equals(HOOK)) {
      exhausted(player, Restraint.HOOK);
    } else if (state.equals(HANDLE)) {
      exhausted(player, Restraint.HANDLE);
    } else if (state.equals(ZIPLINE)) {
      exhausted(player, Restraint.ZIPLINE);
    }
  }

  private static void stopFastMovement(ServerPlayer player) {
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
    if (!player.isAlive()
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

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", path);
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
