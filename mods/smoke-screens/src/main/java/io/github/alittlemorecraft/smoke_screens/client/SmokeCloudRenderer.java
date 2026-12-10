package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeCloudRenderer {
  private static final ResourceLocation TEXTURE =
      ResourceLocation.fromNamespaceAndPath(
          "aeroscapes_reimagine", "textures/effect/smoke_cloud.png");
  private static final RenderType CORE = renderType(true);
  private static final RenderType MIST = renderType(false);
  private static final int RINGS = 30;
  private static final int SEGMENTS = 60;
  private static final double CORE_RADIUS = SmokeArrows.RADIUS + 0.04;
  private static final double CORE_WIDTH = 1.12;
  private static final int UPDATE_GRACE_TICKS = 80;
  private static final int DISSIPATION_TICKS = 20;
  private static final Map<Vec3, VisibleCloud> CLOUDS = new HashMap<>();
  private static final Vec3[][] MESH = mesh();
  private static final Puff[] PUFFS = puffs();
  private static ClientLevel level;
  private static long clientTick;

  private SmokeCloudRenderer() {}

  public static void accept(SmokeArrows.Cloud cloud) {
    ClientLevel current = Minecraft.getInstance().level;
    updateLevel(current);
    if (current == null || !current.dimension().location().equals(cloud.dimension())) return;
    Vec3 center = cloud.center();
    var previous = CLOUDS.get(center);
    if (!cloud.active()) {
      if (previous != null && previous.id() == cloud.end()) {
        CLOUDS.put(
            center,
            new VisibleCloud(
                previous.id(), previous.start(), Math.min(previous.dissipatesAt(), clientTick)));
      }
    } else if (previous == null || cloud.end() >= previous.id()) {
      long start = previous == null || cloud.end() != previous.id() ? clientTick : previous.start();
      CLOUDS.put(center, new VisibleCloud(cloud.end(), start, clientTick + UPDATE_GRACE_TICKS));
    }
  }

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    updateLevel(Minecraft.getInstance().level);
    clientTick++;
    CLOUDS.values().removeIf(cloud -> cloud.dissipatesAt() + DISSIPATION_TICKS <= clientTick);
  }

  private static void updateLevel(ClientLevel current) {
    if (current != level) {
      CLOUDS.clear();
      level = current;
    }
  }

  @SubscribeEvent
  public static void render(RenderLevelStageEvent event) {
    boolean corePass = event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
    if ((!corePass && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
        || CLOUDS.isEmpty()
        || level != Minecraft.getInstance().level) return;
    var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
    var camera = event.getCamera();
    var view = camera.getPosition();
    var stack = event.getPoseStack();
    var right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
    var up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation());
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
    RenderType type = corePass ? CORE : MIST;
    for (var cloud : CLOUDS.entrySet()) {
      Frame frame = cloud.getValue().frame(partial);
      if (frame.density() == 0.0F || corePass && !frame.opaque()) continue;
      Vec3 center = cloud.getKey();
      Vec3 offset = center.subtract(view);
      int light = lightAt(center);
      stack.pushPose();
      stack.translate(offset.x, offset.y, offset.z);
      var vertices = buffers.getBuffer(type);
      if (corePass) {
        drawCore(vertices, stack.last(), light);
      } else {
        drawDenseMist(vertices, stack.last(), right, up, light, frame, offset.scale(-1.0));
        drawPuffs(vertices, stack.last(), right, up, light, frame);
      }
      stack.popPose();
    }
    buffers.endBatch(type);
  }

  private static void drawCore(VertexConsumer output, PoseStack.Pose pose, int light) {
    int color = shade(150, 1.0F);
    for (int ring = 0; ring < RINGS; ring++) {
      for (int segment = 0; segment < SEGMENTS; segment++) {
        coreVertex(output, pose, MESH[ring][segment], color, light);
        coreVertex(output, pose, MESH[ring][segment + 1], color, light);
        coreVertex(output, pose, MESH[ring + 1][segment + 1], color, light);
        coreVertex(output, pose, MESH[ring + 1][segment], color, light);
      }
    }
  }

  private static void coreVertex(
      VertexConsumer output, PoseStack.Pose pose, Vec3 point, int color, int light) {
    // The center of the first sprite is white and opaque, so the core has no surface texture.
    output
        .addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
        .setUv(0.25F, 0.25F)
        .setColor(color)
        .setLight(light);
  }

  private static void drawDenseMist(
      VertexConsumer output,
      PoseStack.Pose pose,
      Vector3f right,
      Vector3f up,
      int light,
      Frame frame,
      Vec3 eye) {
    double distance = eye.length();
    if (distance < 0.10) return;
    Vec3 front = eye.scale(Math.min(distance * 0.72, CORE_RADIUS * frame.coreScale()) / distance);
    var across = new Vec3(right.x, right.y, right.z);
    var vertical = new Vec3(up.x, up.y, up.z);
    // Overlapping soft puffs also fill the center while the opaque core is absent.
    float opacity = 0.92F * frame.density();
    float radius = 2.68F * frame.plumeScale();
    billboard(
        output,
        pose,
        front.add(across.scale(-0.42 * frame.plumeScale())),
        right,
        up,
        radius,
        frame.age() * 0.008F,
        shade(167, opacity),
        0.5F,
        0.0F,
        light);
    billboard(
        output,
        pose,
        front.add(vertical.scale(0.49 * frame.plumeScale())),
        right,
        up,
        radius * 0.95F,
        2.4F - frame.age() * 0.006F,
        shade(172, opacity),
        0.0F,
        0.5F,
        light);
    billboard(
        output,
        pose,
        front.add(across.scale(0.56 * frame.plumeScale())),
        right,
        up,
        radius * 0.89F,
        frame.age() * 0.004F - 1.3F,
        shade(164, opacity),
        0.5F,
        0.5F,
        light);
  }

  private static void drawPuffs(
      VertexConsumer output,
      PoseStack.Pose pose,
      Vector3f right,
      Vector3f up,
      int light,
      Frame frame) {
    for (Puff puff : PUFFS) {
      float alpha = puff.alpha() * frame.wispOpacity();
      if (alpha <= 0.025F) continue;
      float roll = puff.angle() + frame.age() * puff.spin();
      Vec3 center =
          puff.center()
              .scale(frame.plumeScale())
              .add(puff.drift().scale(frame.age() * 0.015F + frame.dissipation() * 0.58F));
      float radius = puff.radius() * frame.plumeScale();
      billboard(
          output,
          pose,
          center,
          right,
          up,
          radius,
          roll,
          shade(puff.gray(), alpha),
          puff.u(),
          puff.v(),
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
    puffVertex(output, pose, center, across, vertical, -1, -1, u, v + 0.5F, color, light);
    puffVertex(output, pose, center, across, vertical, 1, -1, u + 0.5F, v + 0.5F, color, light);
    puffVertex(output, pose, center, across, vertical, 1, 1, u + 0.5F, v, color, light);
    puffVertex(output, pose, center, across, vertical, -1, 1, u, v, color, light);
  }

  private static void puffVertex(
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
    output
        .addVertex(
            pose,
            (float) center.x + side * across.x + height * vertical.x,
            (float) center.y + side * across.y + height * vertical.y,
            (float) center.z + side * across.z + height * vertical.z)
        .setUv(u, v)
        .setColor(color)
        .setLight(light);
  }

  public static boolean hidesTarget() {
    var game = Minecraft.getInstance();
    if (CLOUDS.isEmpty() || level != game.level) return false;
    Vec3 eye = game.gameRenderer.getMainCamera().getPosition();
    var hit = game.hitResult;
    for (var cloud : CLOUDS.entrySet()) {
      Vec3 center = cloud.getKey();
      Frame frame = cloud.getValue().frame(0.0F);
      if (!frame.opaque()) continue;
      if (inCore(eye.subtract(center), frame.coreScale())) return true;
      if (hit != null
          && hit.getType() != HitResult.Type.MISS
          && SmokeArrows.coversSightLine(center, eye, hit.getLocation())) return true;
    }
    return false;
  }

  @SubscribeEvent
  public static void obscuredView(RenderGuiEvent.Pre event) {
    var game = Minecraft.getInstance();
    if (CLOUDS.isEmpty() || level != game.level) return;
    Vec3 view = game.gameRenderer.getMainCamera().getPosition();
    float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
    for (var cloud : CLOUDS.entrySet()) {
      Vec3 center = cloud.getKey();
      Frame frame = cloud.getValue().frame(partial);
      if (frame.density() == 0.0F || !inCore(view.subtract(center), frame.coreScale())) continue;
      int light = lightAt(center);
      float brightness =
          0.38F
              + 0.62F
                  * Math.max(
                      LightTexture.block(light),
                      LightTexture.sky(light) * (1.0F - level.getSkyDarken() / 15.0F))
                  / 15.0F;
      var graphics = event.getGuiGraphics();
      graphics.fillGradient(
          0,
          0,
          graphics.guiWidth(),
          graphics.guiHeight(),
          shade(166 * brightness, frame.density()),
          shade(139 * brightness, frame.density()));
      return;
    }
  }

  private static boolean inCore(Vec3 offset, float scale) {
    double radius = CORE_RADIUS * scale + 0.16;
    return offset.multiply(1.0 / CORE_WIDTH, 1.0, 1.0 / CORE_WIDTH).lengthSqr() < radius * radius;
  }

  private static int lightAt(Vec3 center) {
    return LevelRenderer.getLightColor(level, BlockPos.containing(center.add(0.0, 0.6, 0.0)));
  }

  private static int shade(float value, float opacity) {
    int gray = Math.clamp(Math.round(value), 0, 247);
    return (Math.round(opacity * 255.0F) << 24) | ((gray + 7) << 16) | ((gray + 4) << 8) | gray;
  }

  private static RenderType renderType(boolean opaque) {
    return RenderType.create(
        opaque ? "aeroscapes_smoke_core" : "aeroscapes_smoke_mist",
        DefaultVertexFormat.PARTICLE,
        VertexFormat.Mode.QUADS,
        1536,
        false,
        !opaque,
        RenderType.CompositeState.builder()
            .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getParticleShader))
            .setTextureState(new RenderStateShard.TextureStateShard(TEXTURE, true, false))
            .setCullState(RenderStateShard.NO_CULL)
            .setLightmapState(RenderStateShard.LIGHTMAP)
            .setTransparencyState(
                opaque
                    ? RenderStateShard.NO_TRANSPARENCY
                    : RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setWriteMaskState(
                opaque ? RenderStateShard.COLOR_DEPTH_WRITE : RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));
  }

  private static Vec3[][] mesh() {
    Vec3[][] mesh = new Vec3[RINGS + 1][SEGMENTS + 1];
    for (int ring = 0; ring <= RINGS; ring++) {
      double latitude = Math.PI * ring / RINGS;
      for (int segment = 0; segment <= SEGMENTS; segment++) {
        double longitude = Math.TAU * (segment % SEGMENTS) / SEGMENTS;
        mesh[ring][segment] =
            direction(latitude, longitude).multiply(CORE_WIDTH, 1.0, CORE_WIDTH).scale(CORE_RADIUS);
      }
    }
    return mesh;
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
              (variant % 2) * 0.5F,
              (variant / 2) * 0.5F,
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

  private record VisibleCloud(long id, long start, long dissipatesAt) {
    Frame frame(float partial) {
      float age = (float) (clientTick - start) + partial;
      float dissipation = ease(((float) (clientTick - dissipatesAt) + partial) / DISSIPATION_TICKS);
      float growth = ease(age / 14.0F);
      return new Frame(
          age,
          dissipation,
          0.20F + 0.80F * growth - 0.20F * dissipation,
          ease(age / 7.0F) * (1.0F - dissipation),
          0.30F + 0.70F * growth + 0.38F * dissipation,
          ease(age / 11.0F) * (1.0F - dissipation));
    }
  }

  private record Frame(
      float age,
      float dissipation,
      float coreScale,
      float density,
      float plumeScale,
      float wispOpacity) {
    boolean opaque() {
      return coreScale >= 1.0F && dissipation == 0.0F && density >= 1.0F;
    }
  }

  private record Puff(
      Vec3 center,
      Vec3 drift,
      float radius,
      float alpha,
      int gray,
      float u,
      float v,
      float angle,
      float spin) {}
}
