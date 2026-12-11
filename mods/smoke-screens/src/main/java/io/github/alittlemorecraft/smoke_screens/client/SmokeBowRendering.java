package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import io.github.alittlemorecraft.smoke_screens.SmokeBowAmmo;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class SmokeBowRendering {
  private static final ModelResourceLocation HELD_ARROW =
      ModelResourceLocation.standalone(
          ResourceLocation.parse("held_models:item/smoke_screens/smoke_arrow"));
  private static final ModelResourceLocation FLAT_ARROW =
      ModelResourceLocation.standalone(
          ResourceLocation.parse("smoke_screens:item/flat/smoke_arrow"));
  private static final ResourceLocation BOW_SPRITE =
      ResourceLocation.withDefaultNamespace("item/bows");
  private static final ResourceLocation FLAME_SPRITE =
      ResourceLocation.withDefaultNamespace("item/flame_0");
  private static final Map<BakedModel, EnumMap<ItemDisplayContext, BakedModel>> REFINED =
      new IdentityHashMap<>();
  private static final List<Nock> NOCKS =
      List.of(new Nock(13.10F, 10.25F), new Nock(13.04F, 15.40F), new Nock(12.93F, 17.24F));

  private SmokeBowRendering() {}

  public static boolean drawsSmoke(
      @Nullable LivingEntity shooter, ItemStack bow, ItemDisplayContext context) {
    if (shooter == null || !bow.is(Items.BOW) || !SmokeBowAmmo.isNocked(shooter)) return false;
    if (!context.firstPerson()
        && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
        && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return false;
    boolean mainHand = isLeft(context) == (shooter.getMainArm() == HumanoidArm.LEFT);
    return mainHand == (shooter.getUsedItemHand() == InteractionHand.MAIN_HAND);
  }

  @SubscribeEvent
  public static void registerModels(ModelEvent.RegisterAdditional event) {
    event.register(FLAT_ARROW);
  }

  @SubscribeEvent
  public static void reloadModels(ModelEvent.BakingCompleted event) {
    REFINED.clear();
  }

  private static boolean isLeft(ItemDisplayContext context) {
    return context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
        || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
  }

  public static BakedModel refined(
      ResourceLocation id, BakedModel original, ItemDisplayContext context) {
    if (!id.getNamespace().equals("minecraft")) return original;
    String path = id.getPath();
    for (int stage = 0; stage < NOCKS.size(); stage++) {
      boolean plain =
          path.equals("item/bows/held_bow_" + stage)
              || path.equals("item/alternative/bow/bow_old_arrow_" + stage);
      boolean flame =
          path.equals("item/enchants/bow/held_bow_" + stage + "_flame")
              || path.equals("item/alternative/bow/flame/bow_old_arrow_" + stage);
      if (plain || flame) {
        var nock = NOCKS.get(stage);
        int bowFaces = (stage == 0 ? 62 : 68) + (flame ? 2 : 0);
        return REFINED
            .computeIfAbsent(original, model -> new EnumMap<>(ItemDisplayContext.class))
            .computeIfAbsent(context, view -> replaceArrow(original, nock, bowFaces, view));
      }
    }
    return original;
  }

  private static BakedModel replaceArrow(
      BakedModel original, Nock nock, int bowFaces, ItemDisplayContext context) {
    var originalQuads = quads(original);
    // Refined Tools 3.0 puts its arrow first, including when its older arrow option is enabled.
    int arrowFaces = originalQuads.size() - bowFaces;
    if ((arrowFaces != 66 && arrowFaces != 46)
        || originalQuads.subList(0, arrowFaces).stream()
            .anyMatch(quad -> !quad.getSprite().contents().name().equals(BOW_SPRITE))) {
      return original;
    }

    var manager = Minecraft.getInstance().getModelManager();
    var arrow = manager.getModel(HELD_ARROW);
    boolean flat = arrow == manager.getMissingModel();
    if (flat) arrow = manager.getModel(FLAT_ARROW);
    if (arrow == manager.getMissingModel()) return original;
    var transform = nock.transform(flat, context);
    var replacement = new ArrayList<BakedQuad>(bowFaces + 64);
    for (var quad : originalQuads.subList(arrowFaces, originalQuads.size())) {
      if (quad.getSprite().contents().name().equals(FLAME_SPRITE)) {
        var flame =
            transform.transformPosition(
                flat ? new Vector3f(0.82F, 0.82F, 0.5F) : new Vector3f(0.5F, 0.9F, 0.5F));
        flame.y += isLeft(context) ? -0.075F : 0.075F;
        replacement.add(moveQuadTo(quad, flame));
      } else {
        replacement.add(quad);
      }
    }
    replacement.addAll(
        QuadTransformers.applying(new Transformation(transform)).process(quads(arrow)));
    return new NockedBow(original, List.copyOf(replacement));
  }

  private static BakedQuad moveQuadTo(BakedQuad quad, Vector3f destination) {
    var centre = new Vector3f();
    int[] vertices = quad.getVertices();
    for (int base = IQuadTransformer.POSITION;
        base < vertices.length;
        base += IQuadTransformer.STRIDE) {
      centre.add(
          Float.intBitsToFloat(vertices[base]),
          Float.intBitsToFloat(vertices[base + 1]),
          Float.intBitsToFloat(vertices[base + 2]));
    }
    var translation = new Matrix4f().translation(destination.sub(centre.mul(0.25F)));
    return QuadTransformers.applying(new Transformation(translation)).process(quad);
  }

  private static List<BakedQuad> quads(BakedModel model) {
    return model.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null);
  }

  private record Nock(float stringY, float stringZ) {
    private Matrix4f transform(boolean flat, ItemDisplayContext context) {
      // Aim from the centre of the moving string through the rest beside the bow grip.
      double across = context.firstPerson() ? 2.2 : 1.7;
      double forward = stringZ - 6;
      double lift = context.firstPerson() ? 2.5 : 14.75 - stringY;
      float yaw = (float) Math.atan2(across, forward);
      // Refined Tools turns both left-hand bow poses upside down in model space.
      float pitch = (float) Math.atan2(isLeft(context) ? -lift : lift, Math.hypot(across, forward));
      var pose =
          new Matrix4f()
              .translate(0.5F, stringY / 16, stringZ / 16)
              .rotateY(yaw)
              .rotateX(-(float) Math.PI / 2 + pitch);
      if (flat) {
        return pose.rotateY((float) Math.PI / 2)
            .rotateZ((float) Math.PI / 4)
            .scale(0.83F)
            .translate(-0.15625F, -0.15625F, -0.5F);
      }
      // The nocked shaft follows the bow's full draw length while retaining the held arrow profile.
      return pose.scale(1, 1.2F, 1).translate(-0.5F, -0.05625F, -0.5F);
    }
  }

  private static final class NockedBow extends BakedModelWrapper<BakedModel> {
    private final List<BakedQuad> quads;

    private NockedBow(BakedModel original, List<BakedQuad> quads) {
      super(original);
      this.quads = quads;
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state, @Nullable Direction side, RandomSource random) {
      return side == null ? quads : List.of();
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state,
        @Nullable Direction side,
        RandomSource random,
        ModelData data,
        @Nullable RenderType renderType) {
      return getQuads(state, side, random);
    }

    @Override
    public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
      return List.of(this);
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
      originalModel.applyTransform(context, pose, leftHand);
      return this;
    }
  }
}
