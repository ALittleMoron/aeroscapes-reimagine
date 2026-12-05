package dev.aeroscapes.weathering;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class CharredWoodModels {
  private CharredWoodModels() {}

  @SubscribeEvent
  public static void bake(ModelEvent.ModifyBakingResult event) {
    var blocks =
        Set.of(CharredWoodMapping.blocks()).stream()
            .map(BuiltInRegistries.BLOCK::getKey)
            .collect(Collectors.toSet());
    var wrapped = new IdentityHashMap<BakedModel, TintedModel>();
    event
        .getModels()
        .replaceAll(
            (key, model) ->
                blocks.contains(key.id())
                        && !ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())
                    ? wrapped.computeIfAbsent(model, TintedModel::new)
                    : model);
  }

  @SubscribeEvent
  public static void colors(RegisterColorHandlersEvent.Block event) {
    event.register((state, world, pos, tint) -> color(state), CharredWoodMapping.blocks());
  }

  private static int color(BlockState state) {
    String name = state.getValue(CharredWoodMapping.MATERIAL);
    var wood = CharredWoodMapping.wood(name);
    if (wood == null) return 0xffffffff;
    int rgb = wood.getColor().col;
    int accent = Math.floorMod(name.hashCode(), 31);
    int red = 127 + (rgb >> 16 & 255) / 3 + accent;
    int green = 127 + (rgb >> 8 & 255) / 3 + accent;
    int blue = 127 + (rgb & 255) / 3 + accent;
    return 0xff000000 | (red << 16) | (green << 8) | blue;
  }

  private static final class TintedModel extends BakedModelWrapper<BakedModel> {
    private TintedModel(BakedModel parent) {
      super(parent);
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state, @Nullable Direction face, RandomSource random) {
      return tint(super.getQuads(state, face, random));
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state,
        @Nullable Direction face,
        RandomSource random,
        ModelData data,
        @Nullable RenderType layer) {
      return tint(super.getQuads(state, face, random, data, layer));
    }

    private static List<BakedQuad> tint(List<BakedQuad> quads) {
      return quads.stream().map(TintedModel::tint).toList();
    }

    private static BakedQuad tint(BakedQuad quad) {
      ResourceLocation sprite = quad.getSprite().contents().name();
      if (!sprite.getNamespace().equals("immersive_weathering")
          || !sprite.getPath().startsWith("block/charred")
          || sprite.getPath().contains("_lit")) return quad;
      return new BakedQuad(
          quad.getVertices(),
          0,
          quad.getDirection(),
          quad.getSprite(),
          quad.isShade(),
          quad.hasAmbientOcclusion());
    }
  }
}
