package dev.aeroscapes.equipment.held;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yision.fluidlogistics.registry.AllDataComponents;
import io.github.alittlemorecraft.held_models.BucketContentRendering;
import io.github.alittlemorecraft.held_models.BucketHeldRendering;
import io.github.alittlemorecraft.held_models.BucketVolume;
import io.github.alittlemorecraft.held_models.HeldModelsMod;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Keeps the native copper icon while drawing its actual fluid in the held vessel. */
@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class CopperBucketHeldRendering {
  static final ResourceLocation ITEM = ResourceLocation.parse("fluidlogistics:copper_bucket");
  private static final ModelResourceLocation BODY = model("copper_bucket");
  private static final ModelResourceLocation FILL = model("copper_bucket_fluid");
  private static final float CAPACITY = 5000;

  private CopperBucketHeldRendering() {}

  public static BakedModel resolve(BakedModel nativeModel, ItemStack stack) {
    if (!HeldModelsMod.isEnabled(ITEM)) return nativeModel;
    var content =
        stack.getOrDefault(AllDataComponents.COPPER_BUCKET_CONTENT, SimpleFluidContent.EMPTY);
    return route(nativeModel, () -> held(nativeModel, content));
  }

  public static int luminance(ItemStack stack) {
    if (!BuiltInRegistries.ITEM
        .getKey(stack.getItem())
        .toString()
        .equals("fluidlogistics:copper_bucket")) return 0;
    var content =
        stack.getOrDefault(AllDataComponents.COPPER_BUCKET_CONTENT, SimpleFluidContent.EMPTY);
    if (content.isEmpty()) return 0;
    var fluid = content.copy();
    var bucket = BuiltInRegistries.ITEM.getKey(fluid.getFluid().getBucket());
    var profile = BucketContentRendering.profile(bucket);
    return Math.max(
        fluid.getFluidType().getLightLevel(fluid), profile == null ? 0 : profile.light());
  }

  static BakedModel route(BakedModel nativeModel, Supplier<BakedModel> heldModel) {
    return new BakedModelWrapper<>(nativeModel) {
      @Override
      public BakedModel applyTransform(
          ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        return (HeldEquipmentRendering.held(context, ITEM) ? heldModel.get() : originalModel)
            .applyTransform(context, pose, leftHand);
      }
    };
  }

  private static BakedModel held(BakedModel nativeModel, SimpleFluidContent content) {
    var minecraft = Minecraft.getInstance();
    var manager = minecraft.getModelManager();
    var body = manager.getModel(BODY);
    if (body == manager.getMissingModel()) return nativeModel;
    if (content.isEmpty()) return BucketVolume.combine(body, null, false);
    var template = manager.getModel(FILL);
    if (template == manager.getMissingModel()) return nativeModel;
    var fluid = content.copy();
    var bucket = BuiltInRegistries.ITEM.getKey(fluid.getFluid().getBucket());
    return BucketVolume.combine(
        body,
        BucketHeldRendering.contents(
            template, bucket, fluid, fluid.getAmount() / CAPACITY, nativeModel),
        fluid.getFluid().getFluidType().isLighterThanAir());
  }

  @SubscribeEvent
  public static void register(ModelEvent.RegisterAdditional event) {
    if (!PackBucketAdapters.loaded("fluidlogistics")) return;
    event.register(BODY);
    event.register(FILL);
  }

  private static ModelResourceLocation model(String name) {
    return ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath("fluidlogistics", "item/equipment/held/" + name));
  }
}
