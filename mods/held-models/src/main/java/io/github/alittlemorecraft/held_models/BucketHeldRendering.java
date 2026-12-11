package io.github.alittlemorecraft.held_models;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/** Selects volume after provider state resolution, immediately before the one hand transform. */
@EventBusSubscriber(modid = HeldModelsMod.ID, value = Dist.CLIENT)
public final class BucketHeldRendering {
  private static final ModelResourceLocation BODY = model("bucket_body");
  private static final ModelResourceLocation FILL = model("bucket_fill");
  private static final ModelResourceLocation VANILLA_BODY =
      ModelResourceLocation.standalone(
          ResourceLocation.withDefaultNamespace("item/equipment/held/bucket"));

  private static Adapter adapter = new Adapter() {};

  private BucketHeldRendering() {}

  public static void register(Adapter provider) {
    adapter = Objects.requireNonNull(provider);
  }

  static float surface(ItemStack stack) {
    return adapter.halfContents(stack) ? 5.4F / 16 : 9F / 16;
  }

  public static BakedModel select(
      BakedModel nativeModel, ItemStack stack, ItemDisplayContext context) {
    if (!contextHeld(context) || !usesHeldModel(stack)) return nativeModel;
    return select(nativeModel, true, authored(stack), context, () -> held(stack, nativeModel));
  }

  public static boolean usesHeldModel(ItemStack stack) {
    if (!HeldModelsMod.isEnabled(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return false;
    var level = Minecraft.getInstance().level;
    return level == null
        ? BucketPresentation.physical(stack.getItem())
        : BucketPresentation.physical(stack, level.registryAccess());
  }

  public static boolean needsVolume(ItemStack stack) {
    return usesHeldModel(stack) && !authored(stack);
  }

  private static boolean authored(ItemStack stack) {
    return stack.is(Items.BUCKET) || adapter.usesOwnVessel(stack);
  }

  public static boolean contextHeld(ItemDisplayContext context) {
    return switch (context) {
      case FIRST_PERSON_LEFT_HAND,
          FIRST_PERSON_RIGHT_HAND,
          THIRD_PERSON_LEFT_HAND,
          THIRD_PERSON_RIGHT_HAND ->
          true;
      default -> false;
    };
  }

  static BakedModel select(
      BakedModel nativeModel,
      boolean physical,
      boolean authored,
      ItemDisplayContext context,
      Supplier<BakedModel> held) {
    return physical && !authored && contextHeld(context) ? held.get() : nativeModel;
  }

  private static BakedModel held(ItemStack stack, BakedModel nativeModel) {
    var minecraft = Minecraft.getInstance();
    var manager = minecraft.getModelManager();
    var body =
        manager.getModel(
            stack.is(Items.WATER_BUCKET) || stack.is(Items.LAVA_BUCKET) ? VANILLA_BODY : BODY);
    var template = manager.getModel(FILL);
    var fluid = FluidUtil.getFluidContained(stack).orElseGet(() -> fluid(stack));
    float fraction =
        adapter.halfContents(stack)
            ? .5F
            : stack.is(Items.MILK_BUCKET) ? adapter.milkAmount(nativeModel) / 5000F : 1;
    var contents =
        contents(
            template, BuiltInRegistries.ITEM.getKey(stack.getItem()), fluid, fraction, nativeModel);
    return new Vessel(
        BucketVolume.combine(
            body, contents, !fluid.isEmpty() && fluid.getFluidType().isLighterThanAir()));
  }

  public static BakedModel contents(
      BakedModel template,
      ResourceLocation bucket,
      FluidStack fluid,
      float fraction,
      BakedModel icon) {
    if (fraction <= 0) return null;
    var minecraft = Minecraft.getInstance();
    var profile = BucketContentRendering.profile(bucket);
    boolean nativeSurface =
        adapter.usesNativeSurface(bucket)
            || bucket.toString().equals("minecraft:water_bucket")
            || bucket.toString().equals("minecraft:lava_bucket");
    if (nativeSurface) profile = null;
    ResourceLocation texture = profile == null ? null : profile.sprite();
    int tint = profile == null ? -1 : profile.tint();
    boolean emissive = profile != null && profile.light() > 0;
    if (!fluid.isEmpty()) {
      var extensions = IClientFluidTypeExtensions.of(fluid.getFluid());
      if (texture == null) {
        texture = extensions.getStillTexture(fluid);
        if (texture == null) texture = extensions.getStillTexture();
        tint = extensions.getTintColor(fluid);
      }
      emissive |= fluid.getFluidType().getLightLevel(fluid) > 0;
    }
    ResourceLocation overrideTexture = adapter.surfaceTexture(bucket, icon);
    if (overrideTexture != null) texture = overrideTexture;
    if (texture == null) return null;
    var sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    if (nativeSurface)
      return tinted(
          BucketVolume.fill(template, sprite, Math.round(fraction * 5000), emissive), tint);
    double ticks =
        minecraft.level == null
            ? 0
            : minecraft.level.getGameTime()
                + minecraft.getTimer().getGameTimeDeltaPartialTick(false);
    return BucketContentRendering.create(
        template, sprite, profile, fraction, tint, emissive, ticks);
  }

  static FluidStack fluid(ItemStack stack) {
    var level = Minecraft.getInstance().level;
    var custom = adapter.fluid(stack, level == null ? null : level.registryAccess());
    if (custom != null) return custom;
    return stack.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY
        ? new FluidStack(bucket.content, 1000)
        : FluidStack.EMPTY;
  }

  public interface Adapter {
    default boolean usesOwnVessel(ItemStack stack) {
      return false;
    }

    default boolean halfContents(ItemStack stack) {
      return false;
    }

    default int milkAmount(BakedModel nativeModel) {
      return 5000;
    }

    default boolean usesNativeSurface(ResourceLocation item) {
      return false;
    }

    @Nullable
    default ResourceLocation surfaceTexture(ResourceLocation item, BakedModel icon) {
      return null;
    }

    @Nullable
    default FluidStack fluid(ItemStack stack, @Nullable RegistryAccess registries) {
      return null;
    }
  }

  static BakedModel tinted(BakedModel source, int color) {
    Map<Direction, List<BakedQuad>> sides = new EnumMap<>(Direction.class);
    for (var side : Direction.values()) sides.put(side, tinted(source, side, color));
    var unculled = tinted(source, null, color);
    return new BakedModelWrapper<>(source) {
      @Override
      public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return side == null ? unculled : sides.get(side);
      }

      @Override
      public List<BakedQuad> getQuads(
          BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        return getQuads(state, side, random);
      }

      @Override
      public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        return List.of(this);
      }
    };
  }

  private static List<BakedQuad> tinted(BakedModel source, Direction side, int color) {
    return source.getQuads(null, side, RandomSource.create(42), ModelData.EMPTY, null).stream()
        .map(
            quad -> {
              var vertices = quad.getVertices().clone();
              int packed = color & 0xFF00FF00 | (color >>> 16 & 255) | (color & 255) << 16;
              for (int vertex = 0; vertex < 4; vertex++)
                vertices[vertex * IQuadTransformer.STRIDE + IQuadTransformer.COLOR] = packed;
              return new BakedQuad(
                  vertices,
                  -1,
                  quad.getDirection(),
                  quad.getSprite(),
                  quad.isShade(),
                  quad.hasAmbientOcclusion());
            })
        .toList();
  }

  public static boolean vessel(BakedModel model) {
    return model instanceof Vessel;
  }

  @SubscribeEvent
  public static void register(ModelEvent.RegisterAdditional event) {
    if (!ItemModelResources.enabled()) return;
    event.register(BODY);
    event.register(FILL);
    event.register(VANILLA_BODY);
  }

  @SubscribeEvent
  public static void reloaded(ModelEvent.BakingCompleted event) {
    BucketContentRendering.clear();
  }

  private static ModelResourceLocation model(String name) {
    return ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "item/" + name));
  }

  private static final class Vessel extends BakedModelWrapper<BakedModel> {
    private Vessel(BakedModel body) {
      super(body);
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
      originalModel.applyTransform(context, pose, leftHand);
      return this;
    }
  }
}
