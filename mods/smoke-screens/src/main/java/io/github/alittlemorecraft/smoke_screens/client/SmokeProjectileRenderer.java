package io.github.alittlemorecraft.smoke_screens.client;

import io.github.alittlemorecraft.smoke_screens.SmokeItems;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeProjectileRenderer {
  private SmokeProjectileRenderer() {}

  @SubscribeEvent
  public static void register(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(SmokeItems.PROJECTILE.get(), ThrownItemRenderer::new);
  }
}
