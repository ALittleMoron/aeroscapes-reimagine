package dev.aeroscapes.quests.rescue.client;

import dev.aeroscapes.quests.rescue.RescueResident;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class RescueResidentRenderer
    extends MobRenderer<RescueResident, VillagerModel<RescueResident>> {
  private static final ResourceLocation TEXTURE =
      ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png");

  private RescueResidentRenderer(EntityRendererProvider.Context context) {
    super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
  }

  @SubscribeEvent
  public static void register(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(RescueResident.TYPE.get(), RescueResidentRenderer::new);
  }

  @Override
  public ResourceLocation getTextureLocation(RescueResident resident) {
    return TEXTURE;
  }
}
