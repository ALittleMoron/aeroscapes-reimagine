package dev.aeroscapes.atmosphere;

import com.teamtea.eclipticseasons.client.core.ExtraModelManager;
import com.teamtea.eclipticseasons.client.model.SnowyBakedModelWrapper;
import com.teamtea.eclipticseasons.client.model.SnowySeasonBakeModel;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class SeasonalSnowGeometry {
  // Seasonal coatings share the block's face planes. A fraction of a model pixel separates them.
  private static final float SURFACE_OFFSET = 1 / 128.0F;

  private SeasonalSnowGeometry() {}

  @SubscribeEvent
  public static void bakeDepthSeparatedSnow(ModelEvent.ModifyBakingResult event) {
    event
        .getModels()
        .replaceAll((key, model) -> isShapedSnow(key) ? new SurfaceModel(model) : model);
  }

  static boolean isShapedSnow(ModelResourceLocation model) {
    if (!model.id().getNamespace().equals("eclipticseasons")) return false;
    return switch (model.id().getPath()) {
      case "snowy_stairs", "snowy_slab", "block/stairs_top" -> true;
      default -> false;
    };
  }

  public static boolean isSnowReplacement(
      BakedModel model, BlockState state, BlockAndTintGetter level, BlockPos position) {
    return (model instanceof SnowyBakedModelWrapper<?> || model instanceof SnowySeasonBakeModel<?>)
        && ExtraModelManager.isModelReplaceable(state, level, position, model);
  }

  public static void liftSurface(int[] vertices, Direction direction) {
    int stride = vertices.length / 4;
    int axis = direction.getAxis().ordinal();
    float offset = SURFACE_OFFSET * direction.getAxisDirection().getStep();
    for (int vertex = 0; vertex < 4; vertex++) {
      int coordinate = vertex * stride + axis;
      float original = Float.intBitsToFloat(vertices[coordinate]);
      vertices[coordinate] = Float.floatToRawIntBits(original + offset);
    }
  }

  private static final class SurfaceModel extends BakedModelWrapper<BakedModel> {
    private final Map<BakedQuad, BakedQuad> lifted = new ConcurrentHashMap<>();

    SurfaceModel(BakedModel original) {
      super(original);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
      return liftQuads(super.getQuads(state, side, random));
    }

    @Override
    public List<BakedQuad> getQuads(
        BlockState state, Direction side, RandomSource random, ModelData data, RenderType layer) {
      return liftQuads(super.getQuads(state, side, random, data, layer));
    }

    private List<BakedQuad> liftQuads(List<BakedQuad> quads) {
      return quads.stream()
          .map(quad -> lifted.computeIfAbsent(quad, SurfaceModel::liftQuad))
          .toList();
    }

    private static BakedQuad liftQuad(BakedQuad quad) {
      int[] vertices = quad.getVertices().clone();
      liftSurface(vertices, quad.getDirection());
      return new BakedQuad(
          vertices,
          quad.getTintIndex(),
          quad.getDirection(),
          quad.getSprite(),
          quad.isShade(),
          quad.hasAmbientOcclusion());
    }
  }
}
