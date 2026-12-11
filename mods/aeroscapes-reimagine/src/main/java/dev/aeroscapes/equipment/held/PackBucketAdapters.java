package dev.aeroscapes.equipment.held;

import com.crispytwig.naturalist.world.item.CaughtEntityItem;
import com.ninni.teallib.api.common.entity.catchable.Catchable;
import com.ninni.teallib.api.common.entity.catchable.CustomInventoryRendering;
import com.ninni.teallib.api.common.item.CatchableMobBucketItem;
import io.github.alittlemorecraft.held_models.BucketContentRendering;
import io.github.alittlemorecraft.held_models.BucketCreatures;
import io.github.alittlemorecraft.held_models.BucketCreatures.CreaturePose;
import io.github.alittlemorecraft.held_models.BucketHeldRendering;
import io.github.alittlemorecraft.held_models.BucketPresentation;
import io.github.alittlemorecraft.held_models.BucketVolume;
import io.github.alittlemorecraft.held_models.HeldModelsConfig.Category;
import io.github.alittlemorecraft.held_models.HeldModelsMod;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;

public final class PackBucketAdapters
    implements BucketPresentation.Adapter, BucketHeldRendering.Adapter, BucketCreatures.Adapter {
  private static final ResourceLocation OCTOPUS_VESSEL =
      ResourceLocation.parse("spawn:captured_octopus");
  private static final ResourceLocation ANGLER_BUCKET =
      ResourceLocation.parse("spawn:angler_fish_bucket");
  private static final ResourceLocation SLIME_VESSEL =
      ResourceLocation.parse("quark:slime_in_a_bucket");
  private static final Set<String> HALF_FULL =
      Set.of(
          "naturalist:duck_bucket",
          "spawn:baby_seal_bucket",
          "spawn:coastal_crab_bucket",
          "spawn:captured_octopus",
          "quark:slime_in_a_bucket");
  private static final Map<String, CreaturePose> POSES =
      Map.of(
          "naturalist:duck", new CreaturePose(180, 0, -20, 0, 0, false, -.05F, -1, 0),
          "minecraft:slime", new CreaturePose(180, 0, -45, 0, 0, false, 0, -1, 0),
          "tide:blazing_swordfish", new CreaturePose(180, 0, -55, 80, .10F, true, -.22F, 1, 0),
          "spawn:coastal_crab", new CreaturePose(90, 90, 0, 0, 0, false, 0, -1, 0),
          "spawn:seal", new CreaturePose(135, 0, -30, 0, 0, false, 0, -1, 90),
          "spawn:octopus", new CreaturePose(180, 0, 0, 0, 0, false, -.075F, -1, 0),
          "spawn:seahorse", new CreaturePose(180, 0, 0, 0, .18F, true, 0, -1, 0));

  private PackBucketAdapters() {}

  public static void register() {
    var adapter = new PackBucketAdapters();
    BucketPresentation.register(adapter);
    BucketHeldRendering.register(adapter);
    BucketCreatures.register(adapter);
    BucketContentRendering.registerProfiles(
        ResourceLocation.parse("aeroscapes_reimagine:pack_bucket_contents.json"));
  }

  public static Map<ResourceLocation, Category> supportedItems() {
    var items = new HashMap<ResourceLocation, Category>();
    for (var entry : BuiltInRegistries.ITEM.entrySet()) {
      ResourceLocation id = entry.getKey().location();
      if (!id.getNamespace().equals("minecraft")
          && (BucketPresentation.physical(entry.getValue()) || id.equals(OCTOPUS_VESSEL))) {
        items.put(id, Category.BUCKETS);
      }
    }
    return Map.copyOf(items);
  }

  static boolean loaded(String id) {
    var mods = ModList.get();
    return mods != null && mods.isLoaded(id);
  }

  @Override
  public boolean physical(Item item, boolean vanilla) {
    if (loaded("naturalist") && item instanceof CaughtEntityItem) return false;
    if (vanilla) return true;
    if (loaded("teallib")
        && item instanceof CatchableMobBucketItem
        && new ItemStack(item).getCraftingRemainingItem().is(Items.BUCKET)) return true;
    ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
    return id.equals(SLIME_VESSEL) || id.equals(CopperBucketHeldRendering.ITEM);
  }

  @Override
  public boolean physical(ItemStack stack, RegistryAccess registries, boolean physical) {
    if (physical) return true;
    if (!id(stack).equals(OCTOPUS_VESSEL)) return false;
    var container = captureContainer(stack, registries);
    return container.is(Items.BUCKET) || container.is(Items.WATER_BUCKET);
  }

  @Override
  public boolean usesOwnVessel(ItemStack stack) {
    return id(stack).equals(CopperBucketHeldRendering.ITEM);
  }

  @Override
  public boolean halfContents(ItemStack stack) {
    return HALF_FULL.contains(id(stack).toString());
  }

  @Override
  public int milkAmount(BakedModel nativeModel) {
    return milkFillAmount(nativeModel);
  }

  public static int milkFillAmount(BakedModel nativeModel) {
    for (var quad :
        nativeModel.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)) {
      var sprite = quad.getSprite();
      if (sprite == null) continue;
      switch (sprite.contents().name().toString()) {
        case "eatinganimation:item/milk_bucket_drinking_0":
          return 2500;
        case "eatinganimation:item/milk_bucket_drinking_1":
          return 1250;
        case "eatinganimation:item/milk_bucket_drinking_2":
          return 0;
        default:
          break;
      }
    }
    return 5000;
  }

  @Override
  public boolean usesNativeSurface(ResourceLocation item) {
    return switch (item.toString()) {
      case "aeronautics:levitite_blend_bucket", "create:chocolate_bucket" -> true;
      default -> false;
    };
  }

  @Override
  public @Nullable ResourceLocation surfaceTexture(ResourceLocation item, BakedModel icon) {
    if (!item.equals(SLIME_VESSEL)) return null;
    BakedModel nativeIcon = BucketVolume.nativeIcon(icon);
    for (var quad :
        nativeIcon.getQuads(null, null, RandomSource.create(42), ModelData.EMPTY, null)) {
      var name = quad.getSprite().contents().name();
      if (name.getNamespace().equals("quark") && name.getPath().contains("slime_in_a_bucket"))
        return name;
    }
    return null;
  }

  @Override
  public @Nullable FluidStack fluid(ItemStack stack, @Nullable RegistryAccess registries) {
    if (halfContents(stack) && !id(stack).equals(SLIME_VESSEL))
      return new FluidStack(Fluids.WATER, 1000);
    if (registries != null
        && id(stack).equals(OCTOPUS_VESSEL)
        && captureContainer(stack, registries).is(Items.WATER_BUCKET))
      return new FluidStack(Fluids.WATER, 1000);
    return null;
  }

  public static int luminance(ItemStack stack) {
    ResourceLocation item = id(stack);
    if (!HeldModelsMod.isEnabled(item)) return 0;
    if (item.equals(ANGLER_BUCKET)) return anglerLight(bucketData(stack));
    if (item.equals(CopperBucketHeldRendering.ITEM))
      return CopperBucketHeldRendering.luminance(stack);
    return 0;
  }

  public static int anglerLight(CompoundTag data) {
    // Spawn restores stored health without restoring its live air supply.
    boolean alive = !data.contains("Health", Tag.TAG_ANY_NUMERIC) || data.getFloat("Health") > 0;
    return alive ? 4 : 0;
  }

  @Override
  public @Nullable EntityType<?> type(ItemStack stack) {
    ResourceLocation item = id(stack);
    if (item.equals(OCTOPUS_VESSEL)) {
      return BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("spawn:octopus"));
    }
    if (item.equals(SLIME_VESSEL)) return EntityType.SLIME;
    if (!(stack.getItem() instanceof MobBucketItem)
        && loaded("teallib")
        && stack.getItem() instanceof CatchableMobBucketItem bucket) {
      var saved = bucketData(stack);
      if (saved.contains("id")) {
        var stored = EntityType.byString(saved.getString("id"));
        if (stored.isPresent()) return stored.get();
      }
      return bucket.entityTypeSupplier.get();
    }
    return null;
  }

  @Override
  public CompoundTag data(ItemStack stack, CompoundTag vanilla) {
    if (!id(stack).equals(SLIME_VESSEL)) return vanilla;
    var value = quarkComponent(stack, "slime_nbt");
    return value instanceof CustomData data ? data.copyTag() : new CompoundTag();
  }

  @Override
  public boolean restore(Entity entity, ItemStack stack, CompoundTag data) {
    if (id(stack).equals(SLIME_VESSEL)) {
      entity.load(data);
      return true;
    }
    if (!(entity instanceof Bucketable)
        && loaded("teallib")
        && entity instanceof Mob mob
        && entity instanceof Catchable catchable) {
      catchable.loadDataFromTag(mob, data);
      catchable.setHasBeenCaught(true);
      return true;
    }
    return false;
  }

  @Override
  public void prepare(Entity entity) {
    if (loaded("teallib")
        && entity instanceof Catchable
        && entity instanceof CustomInventoryRendering inventory)
      inventory.setRenderedInTooltip(true);
  }

  @Override
  public boolean keepsPose(Entity entity) {
    return loaded("teallib")
        && entity instanceof CustomInventoryRendering inventory
        && inventory.renderedInTooltip();
  }

  @Override
  public boolean excited(ItemStack stack) {
    return id(stack).equals(SLIME_VESSEL) && Boolean.TRUE.equals(quarkComponent(stack, "excited"));
  }

  @Override
  public CreaturePose pose(ResourceLocation type) {
    return creaturePose(type);
  }

  public static CreaturePose creaturePose(ResourceLocation type) {
    return POSES.getOrDefault(type.toString(), CreaturePose.DEFAULT);
  }

  private static ResourceLocation id(ItemStack stack) {
    return BuiltInRegistries.ITEM.getKey(stack.getItem());
  }

  private static ItemStack captureContainer(ItemStack stack, RegistryAccess registries) {
    return ItemStack.parseOptional(registries, bucketData(stack).getCompound("Item"));
  }

  private static CompoundTag bucketData(ItemStack stack) {
    return stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
  }

  private static Object quarkComponent(ItemStack stack, String name) {
    var type =
        BuiltInRegistries.DATA_COMPONENT_TYPE.get(
            ResourceLocation.fromNamespaceAndPath("quark", name));
    return type == null ? null : stack.get(type);
  }
}
