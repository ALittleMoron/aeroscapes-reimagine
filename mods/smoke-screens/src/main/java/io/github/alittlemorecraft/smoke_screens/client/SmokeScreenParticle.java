package io.github.alittlemorecraft.smoke_screens.client;

import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeScreenParticle extends TextureSheetParticle {
  private final float opacity;

  private SmokeScreenParticle(
      ClientLevel level,
      double x,
      double y,
      double z,
      double xSpeed,
      double ySpeed,
      double zSpeed,
      SpriteSet sprites) {
    super(level, x, y, z);
    pickSprite(sprites);
    quadSize = 0.9F + random.nextFloat() * 0.25F;
    lifetime = 20 + random.nextInt(9);
    opacity = 0.15F + random.nextFloat() * 0.12F;
    float shade = 0.88F + random.nextFloat() * 0.10F;
    setColor(shade, shade, shade);
    setAlpha(opacity * 0.24F);
    xd = xSpeed * 0.62;
    yd = 0.008 + Math.min(0.013, Math.abs(ySpeed) * 0.4);
    zd = zSpeed * 0.62;
    friction = 0.97F;
    hasPhysics = false;
  }

  @SubscribeEvent
  public static void register(RegisterParticleProvidersEvent event) {
    event.registerSpriteSet(
        SmokeArrows.SMOKE_SCREEN.get(),
        sprites ->
            (type, level, x, y, z, xSpeed, ySpeed, zSpeed) -> {
              BlockPos position = BlockPos.containing(x, y, z);
              if (level.getBlockState(position).isCollisionShapeFullBlock(level, position)) {
                return null;
              }
              return new SmokeScreenParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, sprites);
            });
  }

  @Override
  public ParticleRenderType getRenderType() {
    return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
  }

  @Override
  public void tick() {
    super.tick();
    float fadeIn = Math.min(1.0F, (age + 1.0F) / 5.0F);
    float fadeOut = Math.clamp((lifetime - age) / 11.0F, 0.0F, 1.0F);
    setAlpha(opacity * fadeIn * fadeOut);
  }
}
