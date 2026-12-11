package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import io.github.alittlemorecraft.smoke_screens.SmokeCoordinates;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Vector3f;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeCloudRenderer {
  private static final ResourceLocation TEXTURE =
      ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "textures/effect/smoke_volume.png");
  private static final RenderType MIST = renderType();
  private static final int DISSIPATION_TICKS = 20;
  private static final float ATLAS_SIZE = 1024.0F;
  private static final float ATLAS_PUFF_SIZE = 128.0F;
  private static final int PUFF_LEVELS = 15;
  // Match the slice layout and extinction scale in mist.fsh.
  private static final int SHEETS = 11;
  private static final double DENSE_EXTINCTION = 2.0;
  private static final double THIN_EXTINCTION = 0.34;
  private static final Map<Long, SmokeArrows.Cloud> CLOUDS = new HashMap<>();
  private static final Puff[] PUFFS = puffs();
  private static ClientLevel level;
  private static ShaderInstance mistShader;

  private SmokeCloudRenderer() {}

  @SubscribeEvent
  public static void registerShader(RegisterShadersEvent event) throws IOException {
    event.registerShader(
        new ShaderInstance(
            event.getResourceProvider(),
            ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "mist"),
            DefaultVertexFormat.PARTICLE),
        shader -> mistShader = shader);
  }

  public static void accept(SmokeArrows.Cloud cloud) {
    ClientLevel current = Minecraft.getInstance().level;
    updateLevel(current);
    if (current == null || !current.dimension().location().equals(cloud.dimension())) return;
    long now = current.getGameTime();
    if (now - cloud.end() >= DISSIPATION_TICKS) return;
    if (!cloud.active() && !CLOUDS.containsKey(cloud.id())) return;
    CLOUDS.put(cloud.id(), cloud);
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    updateLevel(Minecraft.getInstance().level);
    if (level == null) return;
    long now = level.getGameTime();
    CLOUDS.values().removeIf(cloud -> now - cloud.end() >= DISSIPATION_TICKS);
  }

  private static void updateLevel(ClientLevel current) {
    if (current != level) {
      CLOUDS.clear();
      level = current;
    }
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL
        || mistShader == null
        || !hasClouds()) return;

    var camera = event.getCamera();
    var view = camera.getPosition();
    var forward = new Vec3(camera.getLookVector());
    var right = new Vector3f(camera.getLeftVector()).negate();
    var up = camera.getUpVector();
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
    var clouds = visibleClouds(event, view, partial);
    if (clouds.isEmpty()) return;

    var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
    var vertices = buffers.getBuffer(MIST);
    var stack = new PoseStack();
    stack.mulPose(event.getModelViewMatrix());
    float interior = 0.0F;
    for (Frame cloud : clouds) {
      float depth = (float) (1.10 - cloud.offset().length() / cloud.radius());
      interior =
          Math.max(interior, ease(depth / 0.32F) * cloud.density() * (1.0F - cloud.thinning()));
    }
    for (Frame cloud : clouds) {
      double weight = cloud.thinning() > 0.0F ? hazeWeight(cloud, clouds) : 1.0;
      int light = lightAt(cloud.center());
      stack.pushPose();
      stack.translate(cloud.offset().x, cloud.offset().y, cloud.offset().z);
      drawFog(vertices, stack.last(), forward, right, up, light, cloud, weight, interior);
      drawPuffs(vertices, stack.last(), forward, right, up, light, cloud, weight, interior);
      stack.popPose();
    }
    buffers.endBatch(MIST);
  }

  private static List<Frame> visibleClouds(RenderLevelStageEvent event, Vec3 view, float partial) {
    var visible = new ArrayList<Frame>();
    long now = level.getGameTime();
    for (var cloud : CLOUDS.values()) {
      float age = Math.max(0.0F, now - cloud.start() + partial);
      float dissipation = ease((now - cloud.end() + partial) / DISSIPATION_TICKS);
      float density = ease(age / 7.0F) * (1.0F - dissipation);
      if (density == 0.0F) continue;
      float growth = ease(age / 14.0F);
      double scale = cloud.radius() / SmokeArrows.RADIUS;
      float radius = cloud.radius() * (0.20F + 0.80F * growth - 0.20F * dissipation);
      float plumeScale = (float) (scale * (0.30F + 0.70F * growth + 0.38F * dissipation));
      float drift = (age * 0.015F + dissipation * 0.58F) * (float) scale;
      double reach = 6.55 * plumeScale + 0.52 * drift;
      Vec3 center = cloud.center();
      if (!event.getFrustum().isVisible(AABB.ofSize(center, reach * 2, reach * 2, reach * 2))) {
        continue;
      }
      visible.add(
          new Frame(
              center,
              center.subtract(view),
              radius,
              plumeScale,
              drift,
              reach,
              age,
              density,
              ease(age / 11.0F) * (1.0F - dissipation),
              cloud.thinning(Math.min(now + partial, cloud.end()))));
    }
    return visible;
  }

  private static double hazeWeight(Frame cloud, List<Frame> clouds) {
    // Any thinned clouds on the same sight line share the opacity budget.
    double distance = cloud.offset().length();
    double count = 1.0;
    for (Frame other : clouds) {
      if (other == cloud || other.thinning() == 0.0F) continue;
      double otherDistance = other.offset().length();
      if (distance <= cloud.reach() || otherDistance <= other.reach()) {
        count += other.thinning() * other.density();
      } else {
        double spread =
            Math.asin(cloud.reach() / distance) + Math.asin(other.reach() / otherDistance);
        double alignment = cloud.offset().dot(other.offset()) / (distance * otherDistance);
        if (alignment >= Math.cos(spread)) count += other.thinning() * other.density();
      }
    }
    return 1.0 / count;
  }

  private static void drawFog(
      VertexConsumer output,
      PoseStack.Pose pose,
      Vec3 forward,
      Vector3f right,
      Vector3f up,
      int light,
      Frame cloud,
      double weight,
      float interior) {
    double radius = cloud.radius() * 1.43;
    double centerDepth = cloud.offset().dot(forward);
    // Depth testing against the finished world lets a nearby body stand in front of
    // most sheets, with the remaining fog still covering the distance.
    double extinctionPerSheet =
        DENSE_EXTINCTION + cloud.thinning() * (THIN_EXTINCTION * weight - DENSE_EXTINCTION);
    for (int sheet = 0; sheet < SHEETS; sheet++) {
      double along = (2.0 * sheet + 1.0) / SHEETS - 1.0;
      double depth = centerDepth + along * radius;
      if (depth < 0.055) continue;
      float visibility = nearVisibility(interior, depth);
      double extinction = cloud.density() * visibility * extinctionPerSheet;
      int alpha = (int) Math.round(255.0 * extinction / DENSE_EXTINCTION);
      if (alpha == 0) continue;
      Vec3 center = forward.scale(along * radius);
      float crossSection = (float) (radius * Math.sqrt(1.0 - along * along));
      var across = new Vector3f(right).mul(crossSection);
      var vertical = new Vector3f(up).mul(crossSection);
      int color = shade(163.0F + 6.0F * (float) Math.sin(along * 4.0 + cloud.age() * 0.022));
      color = (alpha << 24) | (color & 0x00ffffff);
      // Fog uses a negative UV band for its slice number and in-plane coordinates.
      float left = -1.25F - sheet;
      float rightEdge = -1.75F - sheet;
      billboardVertex(output, pose, center, across, vertical, -1, -1, left, -1, color, light);
      billboardVertex(output, pose, center, across, vertical, 1, -1, rightEdge, -1, color, light);
      billboardVertex(output, pose, center, across, vertical, 1, 1, rightEdge, 1, color, light);
      billboardVertex(output, pose, center, across, vertical, -1, 1, left, 1, color, light);
    }
  }

  private static float nearVisibility(float interior, double depth) {
    return 1.0F - interior * (1.0F - ease((float) ((depth - 0.95) / 1.10)));
  }

  private static void drawPuffs(
      VertexConsumer output,
      PoseStack.Pose pose,
      Vec3 forward,
      Vector3f right,
      Vector3f up,
      int light,
      Frame cloud,
      double weight,
      float interior) {
    double weakOpacity = THIN_EXTINCTION / DENSE_EXTINCTION * weight;
    float cloudOpacity =
        cloud.wispOpacity() * (1.0F - cloud.thinning() * (float) (1.0 - weakOpacity));
    for (Puff puff : PUFFS) {
      Vec3 center = puff.center().scale(cloud.plumeScale()).add(puff.drift().scale(cloud.drift()));
      double depth = cloud.offset().add(center).dot(forward);
      if (depth < 0.055) continue;
      float alpha = puff.alpha() * cloudOpacity * nearVisibility(interior, depth);
      // Store opacity in the sprite so shader packs can sample it with the cloud texture.
      int opacityLevel = Math.round((float) Math.sqrt(alpha) * PUFF_LEVELS);
      if (opacityLevel == 0) continue;
      float u = (256 * (opacityLevel % 4) + 128 * (puff.variant() % 2) + 0.5F) / ATLAS_SIZE;
      float v = (256 * (opacityLevel / 4) + 128 * (puff.variant() / 2) + 0.5F) / ATLAS_SIZE;
      float roll = puff.angle() + cloud.age() * puff.spin();
      billboard(
          output,
          pose,
          center,
          right,
          up,
          puff.radius() * cloud.plumeScale(),
          roll,
          shade(puff.gray()),
          u,
          v,
          light);
    }
  }

  private static void billboard(
      VertexConsumer output,
      PoseStack.Pose pose,
      Vec3 center,
      Vector3f right,
      Vector3f up,
      float radius,
      float roll,
      int color,
      float u,
      float v,
      int light) {
    float sin = (float) Math.sin(roll) * radius;
    float cos = (float) Math.cos(roll) * radius;
    var across = new Vector3f(right).mul(cos).fma(sin, up);
    var vertical = new Vector3f(up).mul(cos * 0.88F).fma(-sin * 0.88F, right);
    float span = (ATLAS_PUFF_SIZE - 1.0F) / ATLAS_SIZE;
    billboardVertex(output, pose, center, across, vertical, -1, -1, u, v + span, color, light);
    billboardVertex(
        output, pose, center, across, vertical, 1, -1, u + span, v + span, color, light);
    billboardVertex(output, pose, center, across, vertical, 1, 1, u + span, v, color, light);
    billboardVertex(output, pose, center, across, vertical, -1, 1, u, v, color, light);
  }

  private static void billboardVertex(
      VertexConsumer output,
      PoseStack.Pose pose,
      Vec3 center,
      Vector3f across,
      Vector3f vertical,
      int side,
      int height,
      float u,
      float v,
      int color,
      int light) {
    mistVertex(
        output,
        pose,
        (float) center.x + side * across.x + height * vertical.x,
        (float) center.y + side * across.y + height * vertical.y,
        (float) center.z + side * across.z + height * vertical.z,
        u,
        v,
        color,
        light);
  }

  private static void mistVertex(
      VertexConsumer output,
      PoseStack.Pose pose,
      float x,
      float y,
      float z,
      float u,
      float v,
      int color,
      int light) {
    output.addVertex(pose, x, y, z).setUv(u, v).setColor(color).setLight(light);
  }

  public static boolean hidesTarget() {
    if (!hasClouds()) return false;
    var game = Minecraft.getInstance();
    var hit = game.hitResult;
    Vec3 eye = game.gameRenderer.getMainCamera().getPosition();
    return hidesIndicator(
        eye,
        hit == null || hit.getType() == HitResult.Type.MISS
            ? eye
            : SmokeCoordinates.world(level, hit.getLocation()));
  }

  public static boolean hidesEntityIndicator(Entity entity, float partial) {
    if (!hasClouds()) return false;
    Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    return hidesIndicator(eye, SmokeCoordinates.world(level, entity.getEyePosition(partial)));
  }

  @SubscribeEvent(priority = EventPriority.LOWEST)
  public static void hideName(RenderNameTagEvent event) {
    if (hidesEntityIndicator(event.getEntity(), event.getPartialTick())) {
      event.setCanRender(TriState.FALSE);
    }
  }

  @SubscribeEvent
  public static void hideBlockOutline(RenderHighlightEvent.Block event) {
    if (hasClouds()
        && hidesIndicator(
            event.getCamera().getPosition(),
            SmokeCoordinates.world(level, event.getTarget().getLocation()))) {
      event.setCanceled(true);
    }
  }

  private static boolean hasClouds() {
    return !CLOUDS.isEmpty() && level == Minecraft.getInstance().level;
  }

  private static boolean hidesIndicator(Vec3 eye, Vec3 target) {
    long now = level.getGameTime();
    for (var cloud : CLOUDS.values()) {
      if (!cloud.active() || now >= cloud.end()) continue;
      if (eye.distanceToSqr(cloud.center()) < cloud.radius() * cloud.radius()
          || SmokeArrows.coversSightLine(cloud.center(), cloud.radius(), eye, target)) return true;
    }
    return false;
  }

  private static int lightAt(Vec3 center) {
    return LevelRenderer.getLightColor(level, BlockPos.containing(center.add(0.0, 0.6, 0.0)));
  }

  private static int shade(float value) {
    int gray = Math.clamp(Math.round(value), 0, 247);
    return 0xff000000 | ((gray + 7) << 16) | ((gray + 4) << 8) | gray;
  }

  private static RenderType renderType() {
    return RenderType.create(
        "smoke_screens_mist",
        DefaultVertexFormat.PARTICLE,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        true,
        RenderType.CompositeState.builder()
            .setShaderState(new RenderStateShard.ShaderStateShard(() -> mistShader))
            .setTextureState(new RenderStateShard.TextureStateShard(TEXTURE, true, false))
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));
  }

  private static Puff[] puffs() {
    int bodyCount = 36;
    var random = RandomSource.create(37391);
    Puff[] puffs = new Puff[bodyCount + 18];
    for (int i = 0; i < puffs.length; i++) {
      boolean wisp = i >= bodyCount;
      Vec3 axis =
          wisp
              ? direction(1.15 + random.nextDouble() * 0.95, i * 2.399963)
              : direction(Math.acos(1.0 - 2.0 * (i + 0.5) / bodyCount), i * 2.399963);
      Vec3 center =
          axis.multiply(wisp ? 3.62 : 3.20, 3.06, wisp ? 3.62 : 3.20)
              .scale(0.94 + 0.19 * random.nextDouble());
      Vec3 drift =
          new Vec3(
              axis.z * 0.27 + axis.x * 0.19,
              0.21 + 0.22 * random.nextDouble(),
              -axis.x * 0.27 + axis.z * 0.19);
      int variant = 1 + random.nextInt(3);
      float size = (wisp ? 1.12F : 1.71F) + 0.77F * random.nextFloat();
      float alpha = (wisp ? 0.22F : 0.66F) + 0.18F * random.nextFloat();
      int gray = Math.round(164 + (float) axis.y * 15 + 32 * random.nextFloat());
      puffs[i] =
          new Puff(
              center,
              drift,
              size,
              alpha,
              gray,
              variant,
              random.nextFloat() * (float) Math.TAU,
              0.018F * (random.nextFloat() - 0.5F));
    }
    return puffs;
  }

  private static Vec3 direction(double latitude, double longitude) {
    double ring = Math.sin(latitude);
    return new Vec3(ring * Math.cos(longitude), Math.cos(latitude), ring * Math.sin(longitude));
  }

  private static float ease(float phase) {
    float value = Math.clamp(phase, 0.0F, 1.0F);
    return value * value * (3.0F - 2.0F * value);
  }

  private record Frame(
      Vec3 center,
      Vec3 offset,
      float radius,
      float plumeScale,
      float drift,
      double reach,
      float age,
      float density,
      float wispOpacity,
      float thinning) {}

  private record Puff(
      Vec3 center,
      Vec3 drift,
      float radius,
      float alpha,
      int gray,
      int variant,
      float angle,
      float spin) {}
}
