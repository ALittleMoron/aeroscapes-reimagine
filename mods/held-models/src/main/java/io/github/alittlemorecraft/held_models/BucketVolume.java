package io.github.alittlemorecraft.held_models;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.math.Transformation;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.SeparateTransformsModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** Creates a held vessel model from a body and its contents. */
public final class BucketVolume {
  private static final float FILL_BOTTOM = 1.8F / 16;
  private static final float GRIP_HEIGHT = 6.25F / 16;
  private static final float CAPACITY = 5000;

  private BucketVolume() {}

  public static BakedModel nativeIcon(BakedModel resolved) {
    // The provider rejects 3D bucket models before retexturing their flat icon.
    return resolved instanceof SeparateTransformsModel.Baked
        ? resolved.applyTransform(ItemDisplayContext.GUI, new PoseStack(), false)
        : resolved;
  }

  public static BakedModel combine(BakedModel body, BakedModel fill, boolean gas) {
    return new BakedModelWrapper<>(body) {
      @Override
      public BakedModel applyTransform(
          ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        var transformed = originalModel.applyTransform(context, pose, leftHand);
        if (gas) {
          // ItemRenderer centers the mesh next; keep the carrying grip fixed during inversion.
          pose.translate(0, GRIP_HEIGHT, 0);
          pose.mulPose(Axis.XP.rotationDegrees(-35));
          pose.mulPose(Axis.ZP.rotationDegrees(180));
          pose.translate(0, -GRIP_HEIGHT, 0);
        }
        return transformed == originalModel ? this : combine(transformed, fill, gas);
      }

      @Override
      public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        return fill == null ? List.of(this) : List.of(this, fill);
      }
    };
  }

  public static BakedModel fill(
      BakedModel template, TextureAtlasSprite sprite, int amount, boolean emissive) {
    Map<Direction, List<BakedQuad>> sides = new EnumMap<>(Direction.class);
    for (var side : Direction.values())
      sides.put(side, fillQuads(template, side, sprite, amount, emissive));
    var unculled = fillQuads(template, null, sprite, amount, emissive);
    return new BakedModelWrapper<>(template) {
      @Override
      public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return side == null ? unculled : sides.get(side);
      }

      @Override
      public List<BakedQuad> getQuads(
          BlockState state,
          Direction side,
          RandomSource random,
          ModelData data,
          RenderType renderType) {
        return getQuads(state, side, random);
      }

      @Override
      public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        return List.of(this);
      }

      @Override
      public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
        return List.of(
            emissive
                ? RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS)
                : RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
      }
    };
  }

  private static List<BakedQuad> fillQuads(
      BakedModel template,
      Direction side,
      TextureAtlasSprite sprite,
      int amount,
      boolean emissive) {
    return template.getQuads(null, side, RandomSource.create(42), ModelData.EMPTY, null).stream()
        .map(quad -> fillQuad(quad, sprite, amount, emissive))
        .toList();
  }

  static BakedQuad fillQuad(
      BakedQuad template, TextureAtlasSprite sprite, int amount, boolean emissive) {
    var vertices = template.getVertices().clone();
    float fraction = Math.clamp(amount / CAPACITY, 0, 1);
    float width = (3.7F + (4.8F - 3.7F) * fraction) / 4.8F;
    var source = template.getSprite();
    for (int vertex = 0; vertex < 4; vertex++) {
      int start = vertex * IQuadTransformer.STRIDE;
      int horizontal = start + IQuadTransformer.UV0;
      int vertical = horizontal + 1;
      vertices[horizontal] =
          Float.floatToRawIntBits(
              sprite.getU(source.getUOffset(Float.intBitsToFloat(vertices[horizontal]))));
      vertices[vertical] =
          Float.floatToRawIntBits(
              sprite.getV(source.getVOffset(Float.intBitsToFloat(vertices[vertical]))));
    }
    var result =
        new BakedQuad(
            vertices,
            1,
            template.getDirection(),
            sprite,
            template.isShade(),
            template.hasAmbientOcclusion());
    var transform =
        new Transformation(
            new Vector3f(.5F * (1 - width), FILL_BOTTOM * (1 - fraction), .5F * (1 - width)),
            null,
            new Vector3f(width, fraction, width),
            null);
    QuadTransformers.applying(transform).processInPlace(result);
    if (emissive) QuadTransformers.settingMaxEmissivity().processInPlace(result);
    return result;
  }
}
