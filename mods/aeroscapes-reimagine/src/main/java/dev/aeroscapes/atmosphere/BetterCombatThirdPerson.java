package dev.aeroscapes.atmosphere;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractModifier;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class BetterCombatThirdPerson {
  private static final ResourceLocation ATTACK =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "better_combat_attack");

  private static final ResourceLocation SCYTHE =
      ResourceLocation.fromNamespaceAndPath("mca", "scythe");
  private static final Vec3f RIGHT_SHOULDER = new Vec3f(-5, 2, 0);
  private static final Vec3f LEFT_SHOULDER = new Vec3f(5, 2, 0);

  private BetterCombatThirdPerson() {}

  public static void track(AbstractClientPlayer player, ModifierLayer<?> layer, String clip) {
    var data = PlayerAnimationAccess.getPlayerAssociatedData(player);
    if (data.get(ATTACK) instanceof Grip grip) {
      grip.select(clip);
    } else {
      var grip = new Grip(layer);
      grip.select(clip);
      layer.addModifierBefore(grip);
      data.set(ATTACK, grip);
    }
  }

  public static boolean active(AbstractClientPlayer player, float partialTick) {
    if (!ModList.get().isLoaded("bettercombat") || FirstPersonMode.isFirstPersonPass())
      return false;
    var layer = PlayerAnimationAccess.getPlayerAssociatedData(player).get(ATTACK);
    return layer != null
        && layer.isActive()
        && player.isAlive()
        && !player.isSpectator()
        && !player.isSleeping()
        && !player.isUsingItem()
        && !ShortBladeAttackPresentation.actionInUse(player, partialTick);
  }

  public static boolean scytheReady(AbstractClientPlayer player, float partialTick) {
    return ModList.get().isLoaded("bettercombat")
        && !FirstPersonMode.isFirstPersonPass()
        && player.isAlive()
        && !player.isSpectator()
        && !player.isSleeping()
        && !player.isSwimming()
        && !player.isFallFlying()
        && !player.isUsingItem()
        && !ShortBladeAttackPresentation.actionInUse(player, partialTick)
        && SCYTHE.equals(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()));
  }

  static WeaponPose weaponPose(AbstractClientPlayer player, float delta, boolean idle) {
    IAnimation source;
    if (idle) {
      source = PlayerAnimationAccess.getPlayerAnimLayer(player);
    } else {
      var tracked = PlayerAnimationAccess.getPlayerAssociatedData(player).get(ATTACK);
      if (!(tracked instanceof Grip grip) || !grip.authoredWeapon || !grip.isActive()) return null;
      source = grip.layer;
    }
    source.setupAnim(delta);
    return new WeaponPose(
        sample(source, "torso", Vec3f.ZERO, delta),
        sample(source, "rightArm", RIGHT_SHOULDER, delta),
        sample(source, "leftArm", LEFT_SHOULDER, delta));
  }

  private static PartPose sample(IAnimation animation, String part, Vec3f base, float delta) {
    var point = animation.get3DTransform(part, TransformType.POSITION, delta, base);
    var angle = animation.get3DTransform(part, TransformType.ROTATION, delta, Vec3f.ZERO);
    return PartPose.offsetAndRotation(
        point.getX(), point.getY(), point.getZ(), angle.getX(), angle.getY(), angle.getZ());
  }

  record WeaponPose(PartPose torso, PartPose rightArm, PartPose leftArm) {}

  public static boolean keepsViewAdjustment(String part, boolean firstPerson) {
    return firstPerson
        || switch (part) {
          case "body", "leftLeg", "rightLeg" -> false;
          default -> true;
        };
  }

  static boolean isShortBlade(String clip) {
    return switch (clip) {
      case "aeroscapes_reimagine:short_blade_jab",
          "aeroscapes_reimagine:short_blade_slash",
          "aeroscapes_reimagine:short_blade_overhead" ->
          true;
      default -> false;
    };
  }

  private static final class Grip extends AbstractModifier {
    final ModifierLayer<?> layer;
    private boolean shortBlade;
    boolean authoredWeapon;

    Grip(ModifierLayer<?> layer) {
      this.layer = layer;
    }

    void select(String clip) {
      shortBlade = isShortBlade(clip);
      authoredWeapon =
          switch (clip) {
            case "aeroscapes_reimagine:mca_scythe_sweep_left",
                "aeroscapes_reimagine:mca_scythe_sweep_right",
                "aeroscapes_reimagine:forging_hammer_f5" ->
                true;
            default -> false;
          };
    }

    @Override
    public Vec3f get3DTransform(String part, TransformType type, float delta, Vec3f value) {
      var transformed = super.get3DTransform(part, type, delta, value);
      if (!shortBlade
          || type != TransformType.POSITION
          || !(part.equals("leftItem") || part.equals("rightItem"))) return transformed;
      float pitch = super.get3DTransform(part, TransformType.ROTATION, delta, Vec3f.ZERO).getX();
      return transformed.add(ShortBladeAttackPresentation.gripOffset(pitch));
    }
  }
}
