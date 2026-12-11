package dev.aeroscapes.atmosphere;

import at.petrak.hexcasting.common.items.ItemStaff;
import dev.aeroscapes.equipment.held.HeldEquipmentGrip;
import dev.aeroscapes.equipment.held.PackBucketAdapters;
import io.github.alittlemorecraft.held_models.HeldModelsConfig.Category;
import io.github.alittlemorecraft.held_models.HeldModelsMod;
import io.github.alittlemorecraft.held_models.ItemModelResources;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import org.jetbrains.annotations.Nullable;

final class PackHeldItems {
  static final String MODELS = "file/aeroscapes-reimagine-refined-compat";
  private static final String ATMOSPHERE = "file/aeroscapes-reimagine-atmosphere";
  private static final List<String> ROOTS = List.of("models/item", "modefite_items_override");
  private static Map<ResourceLocation, ResourceLocation> modelOwners = Map.of();

  private PackHeldItems() {}

  static Map<ResourceLocation, Category> discover(List<PackResources> packs) {
    var supported = new HashMap<>(PackBucketAdapters.supportedItems());
    for (String id :
        List.of(
            "create:sand_paper",
            "create:red_sand_paper",
            "createdieselgenerators:hammer",
            "createdieselgenerators:wire_cutters",
            "createdieselgenerators:lighter"))
      add(supported, ResourceLocation.parse(id), Category.TOOLS);
    for (String id : List.of("supplementaries:altimeter", "nutritionalbalance:lunchbox"))
      add(supported, ResourceLocation.parse(id), Category.INSTRUMENTS_AND_OTHER_ITEMS);
    add(
        supported,
        ResourceLocation.parse("irons_spellbooks:pyrium_staff"),
        Category.WEAPONS_AND_AMMUNITION);
    for (String material : List.of("copper", "iron", "gold", "diamond", "netherite"))
      add(supported, ResourceLocation.parse("yo_hooks:" + material + "_hook_head"), Category.TOOLS);

    var owners = new HashMap<ResourceLocation, ResourceLocation>();
    for (var pack : packs) {
      if (!pack.packId().equals(MODELS) && !pack.packId().equals(ATMOSPHERE)) continue;
      for (var namespace : pack.getNamespaces(PackType.CLIENT_RESOURCES)) {
        for (String root : ROOTS) {
          pack.listResources(
              PackType.CLIENT_RESOURCES,
              namespace,
              root,
              (path, stream) -> {
                var owner = modelOwner(path, BuiltInRegistries.ITEM::containsKey);
                if (owner == null) return;
                supported.computeIfAbsent(owner, PackHeldItems::category);
                owners.put(path, owner);
              });
        }
      }
    }
    modelOwners = Map.copyOf(owners);
    return Map.copyOf(supported);
  }

  private static void add(
      Map<ResourceLocation, Category> supported, ResourceLocation id, Category category) {
    if (BuiltInRegistries.ITEM.containsKey(id)) supported.putIfAbsent(id, category);
  }

  private static Category category(ResourceLocation id) {
    var item = BuiltInRegistries.ITEM.get(id);
    String path = id.getPath();
    if (item instanceof BucketItem) return Category.BUCKETS;
    if (item instanceof ProjectileWeaponItem
        || item instanceof SwordItem
        || id.getNamespace().equals("hexcasting") && item instanceof ItemStaff
        || path.endsWith("_dagger")
        || path.equals("poison_dart")) return Category.WEAPONS_AND_AMMUNITION;
    if (item instanceof DiggerItem
        || path.endsWith("_fishing_rod")
        || path.endsWith("_brush")
        || path.endsWith("_grappling_hook")) return Category.TOOLS;
    return Category.INSTRUMENTS_AND_OTHER_ITEMS;
  }

  static List<PackResources> select(List<PackResources> packs) {
    boolean hasLeaves =
        packs.stream().anyMatch(pack -> NetherLeafSprites.BETTER_LEAVES.equals(pack.packId()));
    return packs.stream()
        .map(
            pack ->
                switch (pack.packId()) {
                  case MODELS -> ItemModelResources.hideResources(pack, PackHeldItems::hiddenModel);
                  case ATMOSPHERE ->
                      ItemModelResources.hideResources(
                          pack,
                          id ->
                              hiddenModel(id)
                                  || !hasLeaves && NetherLeafSprites.isSupportedBlockstate(id));
                  default -> pack;
                })
        .toList();
  }

  private static boolean hiddenModel(ResourceLocation resource) {
    var item = modelOwners.get(resource);
    return item != null && !HeldModelsMod.isEnabled(item);
  }

  static @Nullable ResourceLocation modelOwner(
      ResourceLocation resource, Predicate<ResourceLocation> registered) {
    var model = modelName(resource);
    if (model == null || model.getPath().startsWith("equipment/")) return null;
    if (registered.test(model)) return model;
    var hexItem = HeldEquipmentGrip.hexStackId(model);
    if (!model.equals(hexItem) && registered.test(hexItem)) return hexItem;

    String path = model.getPath();
    String alias = nativeStateOwner(model.getNamespace(), path);
    if (alias != null) {
      var owner = model.withPath(alias);
      if (registered.test(owner)) return owner;
    }
    int boundary = Math.max(path.lastIndexOf('_'), path.lastIndexOf('/'));
    while (boundary > 0) {
      path = path.substring(0, boundary);
      var owner = model.withPath(path);
      if (registered.test(owner)) return owner;
      boundary = Math.max(path.lastIndexOf('_'), path.lastIndexOf('/'));
    }
    return null;
  }

  // Native item predicates can point to state model names unrelated to the item ID.
  private static @Nullable String nativeStateOwner(String namespace, String path) {
    return switch (namespace) {
      case "hexcasting" ->
          switch (path) {
            case "scroll_pristine_large", "scroll_ancient_large" -> "scroll";
            case "scroll_pristine_medium", "scroll_ancient_medium" -> "scroll_medium";
            case "scroll_pristine_small", "scroll_ancient_small" -> "scroll_small";
            default -> null;
          };
      case "horseman" -> path.equals("tooting_copper_horn") ? "copper_horn" : null;
      case "irons_spellbooks" ->
          path.startsWith("compass/wayward_compass_") ? "wayward_compass" : null;
      case "xercapaint" -> path.matches("item_palette[0-9]+") ? "item_palette" : null;
      default -> null;
    };
  }

  private static @Nullable ResourceLocation modelName(ResourceLocation id) {
    String path = id.getPath();
    if (!path.endsWith(".json")) return null;
    for (String root : ROOTS) {
      if (path.startsWith(root + "/")) {
        return id.withPath(path.substring(root.length() + 1, path.length() - 5));
      }
    }
    return null;
  }
}
