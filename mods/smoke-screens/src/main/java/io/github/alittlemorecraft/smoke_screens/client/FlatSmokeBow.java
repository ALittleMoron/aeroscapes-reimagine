package io.github.alittlemorecraft.smoke_screens.client;

import com.mojang.serialization.MapCodec;
import io.github.alittlemorecraft.smoke_screens.SmokeScreensMod;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = SmokeScreensMod.ID, value = Dist.CLIENT)
public final class FlatSmokeBow implements SpriteSource {
  private static final SpriteSourceType TYPE =
      new SpriteSourceType(MapCodec.unit(FlatSmokeBow::new));
  private static final List<Pull> PULLS = List.of(new Pull(0), new Pull(1), new Pull(2));
  private static final List<Pixel> CANISTER =
      List.of(
          new Pixel(0, 1, 0xff998866),
          new Pixel(1, 1, 0xffbdaa88),
          new Pixel(2, 1, 0xff4c79b8),
          new Pixel(0, 2, 0xff665535),
          new Pixel(1, 2, 0xff96815e),
          new Pixel(2, 2, 0xffae9873),
          new Pixel(1, 3, 0xff665535),
          new Pixel(2, 3, 0xff3d6099),
          new Pixel(3, 3, 0xff2f4569));
  private static volatile List<Pull> active = List.of();

  @SubscribeEvent
  public static void registerSprites(RegisterSpriteSourceTypesEvent event) {
    event.register(
        ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "nocked_smoke_bow"), TYPE);
  }

  @SubscribeEvent
  public static void registerModels(ModelEvent.RegisterAdditional event) {
    PULLS.forEach(pull -> event.register(pull.model()));
  }

  public static BakedModel select(BakedModel original) {
    var sprite = original.getParticleIcon(ModelData.EMPTY).contents().name();
    for (var pull : active) {
      if (pull.original().equals(sprite)) {
        var manager = Minecraft.getInstance().getModelManager();
        var baked = manager.getModel(pull.model());
        if (baked != manager.getMissingModel()) return baked;
      }
    }
    return original;
  }

  @Override
  public SpriteSourceType type() {
    return TYPE;
  }

  @Override
  public void run(ResourceManager manager, Output output) {
    active =
        PULLS.stream()
            .filter(
                pull ->
                    isVanilla(manager, pull.modelFile()) && isVanilla(manager, pull.textureFile()))
            .toList();
    for (var pull : PULLS) {
      var installed = manager.getResource(pull.textureFile());
      if (installed.isEmpty()) continue;
      var resource = installed.orElseThrow();
      if (active.contains(pull)) {
        output.add(pull.sprite(), loader -> compose(loader, pull, resource));
      } else {
        output.add(pull.sprite(), resource);
      }
    }
  }

  private static boolean isVanilla(ResourceManager manager, ResourceLocation file) {
    return manager
        .getResource(file)
        .filter(resource -> "vanilla".equals(resource.sourcePackId()))
        .isPresent();
  }

  private static @Nullable SpriteContents compose(
      SpriteResourceLoader loader, Pull pull, Resource resource) {
    return loader.loadSprite(
        pull.sprite(),
        resource,
        (id, frame, image, metadata) -> {
          if (image.getWidth() == 16 && image.getHeight() == 16) {
            // The tip moves one pixel along the diagonal at each native draw stage.
            for (var pixel : CANISTER) {
              image.setPixelRGBA(
                  1 + pull.stage() + pixel.x(), pull.stage() + pixel.y(), pixel.color());
            }
          }
          return new SpriteContents(id, frame, image, metadata);
        });
  }

  private record Pixel(int x, int y, int color) {}

  private record Pull(
      int stage,
      ResourceLocation original,
      ResourceLocation sprite,
      ModelResourceLocation model,
      ResourceLocation textureFile,
      ResourceLocation modelFile) {
    private Pull(int stage) {
      this(
          stage,
          ResourceLocation.withDefaultNamespace("item/bow_pulling_" + stage),
          ResourceLocation.fromNamespaceAndPath(
              SmokeScreensMod.ID, "item/nocked_smoke_bow_" + stage));
    }

    private Pull(int stage, ResourceLocation original, ResourceLocation sprite) {
      this(
          stage,
          original,
          sprite,
          ModelResourceLocation.standalone(sprite),
          original.withPath(path -> "textures/" + path + ".png"),
          original.withPath(path -> "models/" + path + ".json"));
    }
  }
}
