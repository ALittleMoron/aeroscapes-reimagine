package dev.aeroscapes.movement;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.blocks.handle.HandleBlock;
import dev.simulated_team.simulated.content.blocks.handle.HandleBlockEntity;
import dev.simulated_team.simulated.index.SimClickInteractions;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import tictim.paraglider.api.movement.Movement;

public final class HandleHangingPose {
  private static final float PALM = 8.5f;
  private static final float PIXELS = 16;
  private static final Map<AbstractClientPlayer, Pose> POSES = new WeakHashMap<>();
  private static volatile Holders holders = new Holders(null, Set.of());
  @Nullable private static ClientLevel level;

  private HandleHangingPose() {}

  public static void updateHolders(Collection<UUID> players) {
    holders = new Holders(Minecraft.getInstance().level, Set.copyOf(players));
  }

  public static boolean hasPose(AbstractClientPlayer player, float partialTick) {
    Pose pose = sample(player);
    return pose != null && pose.blend(partialTick) > 0;
  }

  public static boolean localHold(LocalPlayer player) {
    if (!mayHang(player) || player.onGround() || !HandleBlock.canInteractWithHandle(player))
      return false;
    var handler = SimClickInteractions.HANDLE_HANDLER;
    return handler.isActive() && handler.getInteractionPos() != null && !handler.movingSubLevel;
  }

  public static boolean firstPerson(
      LocalPlayer player, HumanoidArm arm, Matrix4f matrix, float partialTick) {
    Pose pose = sample(player);
    if (pose == null || pose.arm != arm || pose.anchor == null) return false;
    float blend = pose.blend(partialTick);
    if (blend <= 0) return false;

    var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
    var view = new Quaternionf(camera.rotation()).conjugate();
    Vec3 cameraPosition = camera.getPosition();
    var root = cameraModel(view, shoulder(player, arm, partialTick).subtract(cameraPosition));
    var target = cameraModel(view, pose.grip(partialTick).subtract(cameraPosition));
    var aim = Aim.between(root, target);
    var rotation = new Quaternionf().rotateZ(aim.roll).rotateX(aim.pitch);
    var scale = matrix.getScale(new Vector3f());
    scale.y = Mth.lerp(blend, scale.y, aim.length);
    var blendedRotation = matrix.getUnnormalizedRotation(new Quaternionf()).normalize();
    blendedRotation.slerp(rotation, blend);
    matrix.translationRotateScale(
        matrix.getTranslation(new Vector3f()).lerp(root, blend), blendedRotation, scale);
    return true;
  }

  public static boolean thirdPerson(
      AbstractClientPlayer player,
      PlayerModel<?> model,
      Matrix4f entityToModel,
      float partialTick) {
    Pose pose = sample(player);
    if (pose == null) return false;
    float blend = pose.blend(partialTick);
    if (blend <= 0) return false;
    boolean right = pose.arm == HumanoidArm.RIGHT;
    var arm = right ? model.rightArm : model.leftArm;
    var sleeve = right ? model.rightSleeve : model.leftSleeve;
    var root = new Vector3f(arm.x, arm.y, arm.z);
    var target =
        pose.anchor == null
            ? new Vector3f(arm.x + (right ? -1.5f : 1.5f), arm.y - PALM, arm.z - 2)
            : entityToModel
                .transformPosition(
                    vector(pose.grip(partialTick).subtract(worldPosition(player, partialTick))))
                .mul(PIXELS);
    var aim = Aim.between(root, target);
    arm.xRot = Mth.lerp(blend, arm.xRot, aim.pitch);
    arm.yRot = Mth.lerp(blend, arm.yRot, 0);
    arm.zRot = Mth.lerp(blend, arm.zRot, aim.roll);
    arm.yScale = Mth.lerp(blend, arm.yScale, aim.length);
    sleeve.copyFrom(arm);
    return true;
  }

  private static Vec3 worldPosition(AbstractClientPlayer player, float partialTick) {
    return Sable.HELPER.projectOutOfSubLevel(player.level(), player.getPosition(partialTick));
  }

  private static Vec3 shoulder(AbstractClientPlayer player, HumanoidArm arm, float partialTick) {
    float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
    float side = arm == HumanoidArm.RIGHT ? -5 / PIXELS : 5 / PIXELS;
    return worldPosition(player, partialTick)
        .add(side * Mth.cos(yaw), player.getEyeHeight() - 0.23, side * Mth.sin(yaw));
  }

  private static Vector3f cameraModel(Quaternionf view, Vec3 offset) {
    // Punchy's hand renderer turns the model 180 degrees about the view's Z axis.
    return view.transform(vector(offset)).mul(-PIXELS, -PIXELS, PIXELS);
  }

  private static Vector3f vector(Vec3 value) {
    return new Vector3f((float) value.x, (float) value.y, (float) value.z);
  }

  private record Aim(float pitch, float roll, float length) {
    private static Aim between(Vector3f shoulder, Vector3f grip) {
      var direction = new Vector3f(grip).sub(shoulder);
      float length = Mth.clamp(direction.length() / PALM, 0.82f, 1.22f);
      if (direction.lengthSquared() < 0.01f) return new Aim(-Mth.PI, 0, length);
      float planar = (float) Math.hypot(direction.x, direction.y);
      float pitch = (float) Math.atan2(direction.z, -planar);
      if (pitch > 0) pitch -= Mth.TWO_PI;
      float roll = (float) Math.atan2(direction.x, -direction.y);
      return new Aim(pitch, roll, length);
    }
  }

  @Nullable
  private static Pose sample(AbstractClientPlayer player) {
    if (!ModList.get().isLoaded("simulated")) return null;
    var clientLevel = Minecraft.getInstance().level;
    if (level != clientLevel) {
      POSES.clear();
      level = clientLevel;
    }
    if (level == null || player.level() != level || !mayHang(player)) {
      POSES.remove(player);
      return null;
    }

    var handler = SimClickInteractions.HANDLE_HANDLER;
    var observed = holders;
    boolean active =
        player instanceof LocalPlayer local
            ? localHold(local)
            : !player.onGround()
                && observed.level() == level
                && observed.players().contains(player.getUUID())
                && HandleBlock.canInteractWithHandle(player);
    InteractionHand hand = active ? handler.getHandOrNull(player) : null;
    var pose = POSES.get(player);
    if (hand != null) {
      var arm =
          hand == InteractionHand.MAIN_HAND
              ? player.getMainArm()
              : player.getMainArm().getOpposite();
      if (pose == null || pose.arm != arm || player.tickCount < pose.tick) {
        pose = new Pose(arm, player.tickCount - 1);
        POSES.put(player, pose);
      }
      var position = handler.getInteractionPos();
      if (player instanceof LocalPlayer
          && position != null
          && !position.equals(pose.position)
          && level.getBlockEntity(position) instanceof HandleBlockEntity handle) {
        pose.attach(player, handle);
      }
    }
    if (pose != null && pose.tick != player.tickCount) {
      pose.previous = pose.current;
      pose.current =
          HookHangMath.approach(pose.current, hand != null, player.tickCount - pose.tick);
      pose.tick = player.tickCount;
      if (hand == null && pose.previous == 0 && pose.current == 0) {
        POSES.remove(player);
        return null;
      }
    }
    return pose;
  }

  private static boolean mayHang(AbstractClientPlayer player) {
    return player.isAlive()
        && !player.isPassenger()
        && !player.isSpectator()
        && !player.isSleeping()
        && !player.getAbilities().flying
        && !player.isFallFlying()
        && !player.isInWaterOrBubble()
        && !player.isSwimming()
        && !Movement.get(player).state().paragliding();
  }

  private record Holders(@Nullable ClientLevel level, Set<UUID> players) {}

  private static final class Pose {
    private final HumanoidArm arm;
    private int tick;
    private float previous;
    private float current;
    @Nullable private BlockPos position;
    @Nullable private Vector3d anchor;
    @Nullable private ClientSubLevel ship;

    private Pose(HumanoidArm arm, int tick) {
      this.arm = arm;
      this.tick = tick;
    }

    private void attach(AbstractClientPlayer player, HandleBlockEntity handle) {
      position = handle.getBlockPos();
      ship =
          Sable.HELPER.getContaining(player.level(), position) instanceof ClientSubLevel containing
              ? containing
              : null;
      var axis = HandleBlock.getDirectionOfAxis(handle.getBlockState());
      var bar = new Vector3d(axis.getStepX(), axis.getStepY(), axis.getStepZ());
      var center = handle.getGrabCenter();
      Vec3 start = world(center, 1);
      Vec3 end = world(new Vector3d(center).add(bar), 1);
      double offset = shoulder(player, arm, 1).subtract(start).dot(end.subtract(start));
      // Pick one point on the bar at the start so the palm does not slide as the camera turns.
      anchor = center.fma(Math.clamp(offset, -0.30, 0.30), bar);
    }

    private Vec3 grip(float partialTick) {
      return world(anchor, partialTick);
    }

    private Vec3 world(Vector3d position, float partialTick) {
      Vector3d grip =
          ship == null
              ? position
              : ship.renderPose(partialTick).transformPosition(new Vector3d(position));
      return new Vec3(grip.x, grip.y, grip.z);
    }

    private float blend(float partialTick) {
      float value = Mth.lerp(Math.clamp(partialTick, 0, 1), previous, current);
      return value * value * (3 - 2 * value);
    }
  }
}
