package io.github.alittlemorecraft.held_models;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Native custom renderers need their incoming context before they render inner models. */
@EventBusSubscriber(modid = HeldModelsMod.ID, value = Dist.CLIENT)
public final class HeldEquipmentRendering {
  private static final ModelResourceLocation LUNCHBOX = model("nutritionalbalance", "lunchbox");
  private static final ModelResourceLocation ALTIMETER =
      model("supplementaries", "altimeter_template");
  private static final ModelResourceLocation PYRIUM_HAFT =
      ModelResourceLocation.standalone(
          ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "item/pyrium_staff_haft"));
  private static final ModelResourceLocation PYRIUM_SHAFT =
      model("irons_spellbooks", "pyrium_staff_shaft");
  private static final Map<ResourceLocation, ModelResourceLocation> HOOK_HEADS =
      List.of("copper", "iron", "gold", "diamond", "netherite").stream()
          .map(tier -> tier + "_hook_head")
          .collect(
              Collectors.toUnmodifiableMap(
                  name -> ResourceLocation.fromNamespaceAndPath("yo_hooks", name),
                  name -> model("yo_hooks", name)));
  private static final Map<BakedModel, BakedModel> ALTIMETERS = new IdentityHashMap<>();

  private HeldEquipmentRendering() {}

  public static boolean held(ItemDisplayContext context) {
    if (!ItemModelResources.enabled()) return false;
    return switch (context) {
      case FIRST_PERSON_LEFT_HAND,
          FIRST_PERSON_RIGHT_HAND,
          THIRD_PERSON_LEFT_HAND,
          THIRD_PERSON_RIGHT_HAND ->
          true;
      default -> false;
    };
  }

  public static BakedModel lunchbox(ItemDisplayContext context, BakedModel original) {
    var model = lunchboxModel(context);
    return model == null ? original : model;
  }

  @Nullable
  public static BakedModel lunchboxModel(ItemDisplayContext context) {
    if (!held(context)) return null;
    var manager = Minecraft.getInstance().getModelManager();
    var model = manager.getModel(LUNCHBOX);
    return model == manager.getMissingModel() ? null : model;
  }

  public static BakedModel sandpaper(ItemDisplayContext context, BakedModel original) {
    if (!held(context)) return original;
    // Create renders the body with NONE after the outer hand transform already ran.
    return original.applyTransform(
        context,
        new PoseStack(),
        context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
            || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND);
  }

  public static BakedModel altimeter(ItemDisplayContext context, BakedModel original) {
    if (!held(context)) return original;
    return ALTIMETERS.computeIfAbsent(original, HeldEquipmentRendering::altimeter);
  }

  private static BakedModel altimeter(BakedModel original) {
    var manager = Minecraft.getInstance().getModelManager();
    var template =
        manager.getModel(
            ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(
                    "supplementaries", "item/altimeter_template")));
    return altimeter(original, template, manager.getModel(ALTIMETER), manager.getMissingModel());
  }

  static BakedModel altimeter(
      BakedModel original, BakedModel template, BakedModel held, BakedModel missing) {
    if (template == missing || held == missing) return original;
    var quads =
        new ArrayList<>(
            original.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null));
    quads.removeAll(template.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null));
    quads.addAll(held.getQuads(null, null, RandomSource.create(0), ModelData.EMPTY, null));
    return new BakedModelWrapper<>(original) {
      @Override
      public java.util.List<BakedQuad> getQuads(
          net.minecraft.world.level.block.state.BlockState state,
          net.minecraft.core.Direction side,
          RandomSource random) {
        return side == null ? quads : java.util.List.of();
      }

      @Override
      public java.util.List<BakedQuad> getQuads(
          net.minecraft.world.level.block.state.BlockState state,
          net.minecraft.core.Direction side,
          RandomSource random,
          ModelData data,
          net.minecraft.client.renderer.RenderType renderType) {
        return side == null ? quads : java.util.List.of();
      }

      @Override
      public java.util.List<BakedModel> getRenderPasses(
          net.minecraft.world.item.ItemStack stack, boolean fabulous) {
        return java.util.List.of(this);
      }

      @Override
      public BakedModel applyTransform(
          ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        original.applyTransform(context, pose, leftHand);
        return this;
      }
    };
  }

  @Nullable
  public static BakedModel hookHead(ItemStack stack) {
    if (!ItemModelResources.enabled()) return null;
    var id = HOOK_HEADS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    if (id == null) return null;
    var manager = Minecraft.getInstance().getModelManager();
    var mesh = manager.getModel(id);
    return mesh == manager.getMissingModel() ? null : mesh;
  }

  @SubscribeEvent
  public static void register(ModelEvent.RegisterAdditional event) {
    if (!ItemModelResources.enabled()) return;
    if (ItemModelResources.usesExternalPacks() || HeldModelsMod.loaded("nutritionalbalance"))
      event.register(LUNCHBOX);
    if (ItemModelResources.usesExternalPacks() || HeldModelsMod.loaded("supplementaries"))
      event.register(ALTIMETER);
    if (ItemModelResources.usesExternalPacks() || HeldModelsMod.loaded("irons_spellbooks"))
      event.register(PYRIUM_SHAFT);
    var mods = ModList.get();
    if (mods != null && mods.isLoaded("yo_hooks")) HOOK_HEADS.values().forEach(event::register);
  }

  @SubscribeEvent
  public static void bakePyriumShaft(ModelEvent.ModifyBakingResult event) {
    if (!ItemModelResources.enabled()) return;
    var models = event.getModels();
    var original = models.get(PYRIUM_HAFT);
    var shaft = models.get(PYRIUM_SHAFT);
    if (original != null
        && shaft != null
        && !shaft
            .getParticleIcon(ModelData.EMPTY)
            .contents()
            .name()
            .equals(MissingTextureAtlasSprite.getLocation()))
      models.put(PYRIUM_HAFT, pyriumShaft(original, shaft));
  }

  static BakedModel pyriumShaft(BakedModel original, BakedModel shaft) {
    return new BakedModelWrapper<>(original) {
      @Override
      public BakedModel applyTransform(
          ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        // Iron's reads getTransforms() again when placing the head and floating orb.
        BakedModel nativeModel = super.applyTransform(context, pose, leftHand);
        return held(context) ? shaft : nativeModel;
      }
    };
  }

  @SubscribeEvent
  public static void reload(ModelEvent.BakingCompleted event) {
    ItemModelResources.modelsBaked(Minecraft.getInstance().getResourceManager());
    ALTIMETERS.clear();
  }

  private static ModelResourceLocation model(String namespace, String item) {
    return ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(namespace, "item/equipment/held/" + item));
  }
}
