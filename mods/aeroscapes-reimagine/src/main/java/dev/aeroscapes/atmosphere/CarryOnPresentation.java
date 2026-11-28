package dev.aeroscapes.atmosphere;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class CarryOnPresentation {
  private CarryOnPresentation() {}

  public static boolean firstPersonArms(AbstractClientPlayer player) {
    return Minecraft.getInstance().options.getCameraType().isFirstPerson()
        && !Native.FIRST_PERSON_BODY
        && cargo(player) != null;
  }

  public static boolean thirdPersonArms(AbstractClientPlayer player) {
    return !player.isVisuallySwimming() && !player.isFallFlying() && cargo(player) != null;
  }

  public static void renderFirstPersonArms(RenderHandEvent event) {
    var minecraft = Minecraft.getInstance();
    var player = minecraft.player;
    if (player == null
        || player.isInvisible()
        || !minecraft.options.getCameraType().isFirstPerson()
        || Native.FIRST_PERSON_BODY) return;
    var cargo = cargo(player);
    if (cargo == null) return;

    Grip grip = Grip.BLOCK;
    if (cargo == Cargo.ENTITY) {
      grip = Native.API.entityGrip(player);
      if (grip == null) return;
    }

    var skin = player.getSkin();
    var arms = skin.model() == PlayerSkin.Model.SLIM ? Arms.SLIM : Arms.WIDE;
    var baseLayer = RenderType.entitySolid(skin.texture());
    var sleeveLayer = RenderType.entityTranslucent(skin.texture());
    float delta = event.getPartialTick();
    float stride =
        Mth.sin(player.walkAnimation.position(delta) * 0.6662f) * player.walkAnimation.speed(delta);
    drawArm(
        event,
        baseLayer,
        sleeveLayer,
        arms.rightArm,
        arms.rightSleeve,
        player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE),
        grip,
        stride,
        1);
    drawArm(
        event,
        baseLayer,
        sleeveLayer,
        arms.leftArm,
        arms.leftSleeve,
        player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE),
        grip,
        stride,
        -1);
  }

  private static void drawArm(
      RenderHandEvent event,
      RenderType baseLayer,
      RenderType sleeveLayer,
      ModelPart arm,
      ModelPart sleeve,
      boolean showSleeve,
      Grip grip,
      float stride,
      int side) {
    // Move the shoulder with each step while the wrist keeps its contact with the cargo.
    var shoulder =
        new Vector3f(
            side * (grip.side() + 0.26f),
            -grip.height() - 0.26f + side * stride * 0.045f,
            -grip.depth() * 0.50f);
    var direction = new Vector3f(side * grip.side(), -grip.height(), -grip.depth()).sub(shoulder);
    float length = direction.length();
    direction.div(length);
    PoseStack pose = event.getPoseStack();
    MultiBufferSource buffers = event.getMultiBufferSource();
    pose.pushPose();
    try {
      pose.translate(shoulder.x, shoulder.y, shoulder.z);
      pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, direction.x, direction.y, direction.z));
      pose.scale(1, length / (12f / 16f), 1);
      pose.translate(-arm.x / 16f, (2 - arm.y) / 16f, -arm.z / 16f);
      int light = event.getPackedLight();
      arm.render(pose, buffers.getBuffer(baseLayer), light, OverlayTexture.NO_OVERLAY);
      if (showSleeve) {
        sleeve.render(pose, buffers.getBuffer(sleeveLayer), light, OverlayTexture.NO_OVERLAY);
      }
    } finally {
      pose.popPose();
    }
  }

  private static Cargo cargo(Player player) {
    return Native.API == null ? null : Native.API.cargo(player);
  }

  private record Grip(float side, float height, float depth) {
    private static final Grip BLOCK = new Grip(0.64f, 0.65f, 1.38f);
  }

  private record Arms(
      ModelPart rightArm, ModelPart rightSleeve, ModelPart leftArm, ModelPart leftSleeve) {
    private static final Arms SLIM = create(true);
    private static final Arms WIDE = create(false);

    private static Arms create(boolean slim) {
      var layer =
          LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64);
      var root = layer.bakeRoot();
      return new Arms(
          root.getChild("right_arm"),
          root.getChild("right_sleeve"),
          root.getChild("left_arm"),
          root.getChild("left_sleeve"));
    }
  }

  private enum Cargo {
    BLOCK,
    ENTITY
  }

  private record Native(
      Field clientConfig,
      Field renderArms,
      Method getCarryData,
      Method isCarrying,
      Method getActiveScript,
      Method getContentNbt,
      Method getRenderEntity,
      Object blockType,
      Object entityType) {
    private static final boolean FIRST_PERSON_BODY =
        ModList.get().isLoaded("firstperson") || ModList.get().isLoaded("firstpersonmod");
    private static final Native API = load();
    private static Object lastEntityData;
    private static Grip lastEntityGrip;

    private static Native load() {
      if (ModList.get()
          .getModContainerById("carryon")
          .filter(mod -> mod.getModInfo().getVersion().toString().equals("2.2.6"))
          .isEmpty()) return null;
      try {
        var data = Class.forName("tschipp.carryon.common.carry.CarryOnData");
        var type = Class.forName("tschipp.carryon.common.carry.CarryOnData$CarryType");
        var manager = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager");
        var render = Class.forName("tschipp.carryon.client.render.CarryRenderHelper");
        var config = Class.forName("tschipp.carryon.Constants").getField("CLIENT_CONFIG");
        return new Native(
            config,
            config.getType().getField("renderArms"),
            manager.getMethod("getCarryData", Player.class),
            data.getMethod("isCarrying", type),
            data.getMethod("getActiveScript"),
            data.getMethod("getContentNbt"),
            render.getMethod("getRenderEntity", Player.class),
            type.getField("BLOCK").get(null),
            type.getField("ENTITY").get(null));
      } catch (ReflectiveOperationException failure) {
        throw new IllegalStateException(
            "Cannot access the pinned Carry On presentation API", failure);
      }
    }

    Cargo cargo(Player player) {
      try {
        if (!renderArms.getBoolean(clientConfig.get(null))) return null;
        var data = getCarryData.invoke(null, player);
        if (!((Optional<?>) getActiveScript.invoke(data)).isEmpty()) return null;
        if ((boolean) isCarrying.invoke(data, blockType)) return Cargo.BLOCK;
        return (boolean) isCarrying.invoke(data, entityType) ? Cargo.ENTITY : null;
      } catch (ReflectiveOperationException failure) {
        throw new IllegalStateException("Cannot read the Carry On render state", failure);
      }
    }

    Grip entityGrip(Player player) {
      try {
        var data = getContentNbt.invoke(getCarryData.invoke(null, player));
        if (data == null) return null;
        if (data == lastEntityData) return lastEntityGrip;
        // The native render helper reconstructs an entity from the cargo data on each call.
        var entity = (Entity) getRenderEntity.invoke(null, player);
        lastEntityData = data;
        if (entity == null) {
          lastEntityGrip = null;
        } else {
          float width = entity.getBbWidth();
          float depth = 0.8f * (width + 0.1f) + 0.07f;
          float height = Math.min(0.5f * entity.getBbHeight() + 0.08f, 0.56f * depth);
          lastEntityGrip = new Grip(Math.max(0.13f, 0.38f * width), height, depth);
        }
        return lastEntityGrip;
      } catch (ReflectiveOperationException failure) {
        throw new IllegalStateException("Cannot resolve Carry On living cargo", failure);
      }
    }
  }
}
