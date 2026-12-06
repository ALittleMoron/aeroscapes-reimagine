package dev.aeroscapes.clientregression;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yori3o.yo_hooks.common.entity.HookEntity;
import com.yori3o.yo_hooks.common.init.ComponentRegistry;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.athisworkshop.animalhusbandry.registry.ModAttachments;

final class HookAndLivestockRenderingCase {
  private HookAndLivestockRenderingCase() {}

  static void add(ClientTest test) {
    test.fixture("rescue");
    test.step(
        "The cow and goat render both the loot preview and initialized coats with available"
            + " textures",
        () -> {
          checkCoat(test, EntityType.COW, "cow");
          checkCoat(test, EntityType.GOAT, "goat");
        });
    for (String tier : List.of("copper", "iron", "gold", "diamond", "netherite"))
      test.step(
          "The "
              + tier
              + " grapple projectile uses its sculpted metal while the dropped head keeps its"
              + " sprite",
          () -> checkHook(test, tier));
  }

  private static <T extends Animal> void checkCoat(
      ClientTest test, EntityType<T> type, String animal) {
    // Advanced Loot Info creates preview entities without running spawn initialization.
    T preview = Objects.requireNonNull(type.create(test.game.level));
    var genetics = ModAttachments.getGenetics(preview);
    ClientTest.require(!genetics.isInitialized, "The " + animal + " must begin as a loot preview");
    var renderer = test.game.getEntityRenderDispatcher().getRenderer(preview);
    var previewTexture =
        ResourceLocation.withDefaultNamespace("textures/entity/" + animal + "/" + animal + ".png");
    ClientTest.require(
        previewTexture.equals(renderer.getTextureLocation(preview))
            && test.game.getResourceManager().getResource(previewTexture).isPresent(),
        "Missing base texture for " + animal + " loot preview");
    genetics.isInitialized = true;
    genetics.primaryColor = "brown";
    genetics.pattern = "solid";
    var inheritedTexture =
        ResourceLocation.fromNamespaceAndPath(
            "animalhusbandry", "textures/entity/" + animal + "/" + animal + "_brown_solid.png");
    ClientTest.require(
        inheritedTexture.equals(renderer.getTextureLocation(preview))
            && test.game.getResourceManager().getResource(inheritedTexture).isPresent(),
        "Initialized " + animal + " lost its inherited coat");
  }

  private static void checkHook(ClientTest test, String tier) {
    var player = Objects.requireNonNull(test.game.player);
    var level = test.game.level;
    var tool =
        new ItemStack(
            BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("yo_hooks", tier + "_grappling_hook")));
    var hook = new HookEntity(level, player, 24, tool, 0, false, 0);
    hook.moveTo(player.getX() + 3, player.getY() + 2, player.getZ(), 0, 0);
    tool.set(ComponentRegistry.HOOK_ID.get(), hook.getUUID().toString());
    var material =
        ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "item/equipment/" + tier);
    var sprite = test.game.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(material);
    ClientTest.require(
        material.equals(sprite.contents().name()), "Missing atlas material " + material);
    var vertices = new VertexSamples(sprite);
    var previous = player.getMainHandItem();
    player.setItemInHand(InteractionHand.MAIN_HAND, tool);
    try {
      test.game
          .getEntityRenderDispatcher()
          .getRenderer(hook)
          .render(hook, 0, 1, new PoseStack(), type -> vertices, LightTexture.FULL_BRIGHT);
    } finally {
      player.setItemInHand(InteractionHand.MAIN_HAND, previous);
    }
    ClientTest.require(
        vertices.sampledMetal, "Missing volumetric " + tier + " projectile material");

    var dropped = new VertexSamples(sprite);
    test.game
        .getItemRenderer()
        .renderStatic(
            hook.getHeadItem(),
            ItemDisplayContext.GROUND,
            LightTexture.FULL_BRIGHT,
            OverlayTexture.NO_OVERLAY,
            new PoseStack(),
            type -> dropped,
            level,
            0);
    ClientTest.require(
        dropped.rendered && !dropped.sampledMetal,
        "Dropped " + tier + " head lost its native icon");
  }

  private static final class VertexSamples implements VertexConsumer {
    private final TextureAtlasSprite metal;
    private boolean sampledMetal;
    private boolean rendered;

    private VertexSamples(TextureAtlasSprite metal) {
      this.metal = metal;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
      rendered = true;
      return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
      return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
      sampledMetal |=
          u > metal.getU0() && u < metal.getU1() && v > metal.getV0() && v < metal.getV1();
      return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
      return this;
    }
  }
}
