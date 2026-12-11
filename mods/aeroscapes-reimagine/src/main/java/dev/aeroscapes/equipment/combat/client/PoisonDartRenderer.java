package dev.aeroscapes.equipment.combat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.aeroscapes.equipment.combat.PoisonDartEntity;
import io.github.alittlemorecraft.held_models.HeldModelsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;

public final class PoisonDartRenderer extends EntityRenderer<PoisonDartEntity> {
  private static final ResourceLocation FLIGHT_MODEL =
      ResourceLocation.parse("aeroscapes_reimagine:modefite_items_override/poison_dart.json");
  private final ItemRenderer items;
  private final ThrownItemRenderer<PoisonDartEntity> flatRenderer;

  public PoisonDartRenderer(EntityRendererProvider.Context context) {
    super(context);
    items = context.getItemRenderer();
    flatRenderer = new ThrownItemRenderer<>(context);
  }

  @Override
  public void render(
      PoisonDartEntity dart,
      float yaw,
      float partialTick,
      PoseStack pose,
      MultiBufferSource buffers,
      int light) {
    if (!HeldModelsMod.isEnabled(ResourceLocation.parse("aeroscapes_reimagine:poison_dart"))
        || Minecraft.getInstance().getResourceManager().getResource(FLIGHT_MODEL).isEmpty()) {
      flatRenderer.render(dart, yaw, partialTick, pose, buffers, light);
      return;
    }
    if (dart.tickCount < 2 && entityRenderDispatcher.camera.getEntity().distanceToSqr(dart) < 12.25)
      return;

    var direction = dart.getDeltaMovement().normalize();
    pose.pushPose();
    try {
      // The shared model's point lies on its positive Y axis.
      if (direction.lengthSqr() > 0) {
        pose.mulPose(
            new Quaternionf()
                .rotationTo(
                    0, 1, 0, (float) direction.x, (float) direction.y, (float) direction.z));
      }
      items.renderStatic(
          dart.getItem(),
          ItemDisplayContext.NONE,
          light,
          OverlayTexture.NO_OVERLAY,
          pose,
          buffers,
          dart.level(),
          dart.getId());
    } finally {
      pose.popPose();
    }
    super.render(dart, yaw, partialTick, pose, buffers, light);
  }

  @Override
  public ResourceLocation getTextureLocation(PoisonDartEntity dart) {
    return flatRenderer.getTextureLocation(dart);
  }
}
