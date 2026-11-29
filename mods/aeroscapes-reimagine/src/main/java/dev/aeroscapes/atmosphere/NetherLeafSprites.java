package dev.aeroscapes.atmosphere;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class NetherLeafSprites implements SpriteSource {
  static final String BETTER_LEAVES = "file/Better-Leaves-9.6.zip";
  private static final ResourceLocation SILHOUETTE =
      ResourceLocation.parse("betternether:textures/block/rubeus_leaves.png");
  private static final MapCodec<NetherLeafSprites> CODEC = MapCodec.unit(NetherLeafSprites::new);
  private static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
  private static final List<Leaf> LEAVES =
      List.of(
          new Leaf("betternether", "gloomwood_leaves", "gloomwood_leaves"),
          new Leaf("betternether", "gloomwood_bleached_leaves", "gloomwood_bleached_leaves"),
          new Leaf("luminous_nether", "ash_leaves", "rootblock"));

  @SubscribeEvent
  public static void register(RegisterSpriteSourceTypesEvent event) {
    event.register(ResourceLocation.parse("aeroscapes_reimagine:nether_leaves"), TYPE);
  }

  @Override
  public SpriteSourceType type() {
    return TYPE;
  }

  static boolean isSupportedBlockstate(ResourceLocation id) {
    return LEAVES.stream().anyMatch(leaf -> leaf.blockstate().equals(id));
  }

  @Override
  public void run(ResourceManager resources, Output output) {
    var silhouette =
        resources.getResourceStack(SILHOUETTE).stream()
            .filter(resource -> BETTER_LEAVES.equals(resource.sourcePackId()))
            .findFirst();
    if (silhouette.isEmpty()) return;
    for (Leaf leaf : LEAVES) {
      add(resources, output, silhouette.get(), leaf, "");
      add(resources, output, silhouette.get(), leaf, "_e");
    }
  }

  private static void add(
      ResourceManager resources, Output output, Resource silhouette, Leaf leaf, String suffix) {
    var sprite =
        ResourceLocation.parse("aeroscapes_reimagine:block/nether_leaves/" + leaf.block() + suffix);
    resources
        .getResource(leaf.textureFile(suffix))
        .ifPresent(resource -> output.add(sprite, loader -> compose(resource, silhouette, sprite)));
  }

  private static SpriteContents compose(
      Resource original, Resource silhouette, ResourceLocation sprite) {
    try (var source = original.open();
        var mask = silhouette.open();
        NativeImage texture = NativeImage.read(source);
        NativeImage shape = NativeImage.read(mask)) {
      var result = expand(texture, shape);
      return new SpriteContents(
          sprite,
          new FrameSize(result.getWidth(), result.getHeight()),
          result,
          ResourceMetadata.EMPTY);
    } catch (IOException failure) {
      LogUtils.getLogger().warn("Cannot compose Better Leaves sprite {}", sprite, failure);
      return null;
    }
  }

  static NativeImage expand(NativeImage original, NativeImage silhouette) throws IOException {
    int tile = original.getWidth();
    if (tile != original.getHeight()
        || (tile & 1) != 0
        || silhouette.getWidth() != 32
        || silhouette.getHeight() != 32)
      throw new IOException(
          "Better Leaves expects a square even-sized leaf and a 32×32 silhouette");
    int size = 2 * tile;
    int inset = tile / 2;
    var result = new NativeImage(size, size, false);
    // Better Leaves uses the native tile in the middle and repeats its phase on the silhouette.
    for (int x = 0; x < size; x++)
      for (int y = 0; y < size; y++) {
        boolean center = x >= inset && x < inset + tile && y >= inset && y < inset + tile;
        int maskAlpha = silhouette.getPixelRGBA(x * 32 / size, y * 32 / size) >>> 24;
        int pixel =
            original.getPixelRGBA(Math.floorMod(x - inset, tile), Math.floorMod(y - inset, tile));
        result.setPixelRGBA(x, y, center || maskAlpha != 0 ? pixel : 0);
      }
    return result;
  }

  private record Leaf(String namespace, String block, String texture) {
    ResourceLocation blockstate() {
      return ResourceLocation.fromNamespaceAndPath(namespace, "blockstates/" + block + ".json");
    }

    ResourceLocation textureFile(String suffix) {
      return ResourceLocation.fromNamespaceAndPath(
          namespace, "textures/block/" + texture + suffix + ".png");
    }
  }
}
