package io.github.alittlemorecraft.held_models;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.IoSupplier;

/** Applies one stable model selection for each full client resource reload. */
public final class ItemModelResources {
  private static final String BUILT_IN = "mod/" + HeldModelsMod.MODEL_PACK;
  private static final String REFINED_TOOLS = "file/Refined Tools 3.0.zip";
  private static final ResourceLocation REFINED_TOOL =
      ResourceLocation.withDefaultNamespace("items/iron_pickaxe.json");
  private static final ResourceLocation REFINED_TOTEM =
      ResourceLocation.withDefaultNamespace("models/item/held_totem.json");
  private static UnaryOperator<List<PackResources>> clientFilter = UnaryOperator.identity();
  private static volatile Selection selection = new Selection(false, false, Set.of());

  private ItemModelResources() {}

  public static void useClientFilter(UnaryOperator<List<PackResources>> filter) {
    clientFilter = Objects.requireNonNull(filter);
  }

  public static boolean enabled() {
    return selection.master();
  }

  public static boolean requested() {
    return HeldModelsMod.masterEnabled();
  }

  public static boolean refinedToolsActive() {
    return selection.refinedTools();
  }

  public static boolean active(ResourceLocation item) {
    return selection.items().contains(item);
  }

  public static List<PackResources> prepare(PackType type, List<PackResources> packs) {
    if (type != PackType.CLIENT_RESOURCES) return packs;
    if (packs.stream().noneMatch(pack -> BUILT_IN.equals(pack.packId()))) return packs;
    HeldModelsMod.refreshCatalogue(packs);
    boolean refinedTools = packs.stream().anyMatch(ItemModelResources::isRefinedTools);
    boolean master = refinedTools && requested();
    var items =
        master
            ? HeldModelsConfig.supportedItems().keySet().stream()
                .filter(HeldModelsConfig::isItemEnabled)
                .collect(Collectors.toUnmodifiableSet())
            : Set.<ResourceLocation>of();
    selection = new Selection(refinedTools, master, items);
    var filtered = packs.stream().map(pack -> select(pack, master, items)).toList();
    return clientFilter.apply(filtered);
  }

  private static boolean isRefinedTools(PackResources pack) {
    return REFINED_TOOLS.equals(pack.packId())
        && pack.getResource(PackType.CLIENT_RESOURCES, REFINED_TOOL) != null
        && pack.getResource(PackType.CLIENT_RESOURCES, REFINED_TOTEM) != null;
  }

  private static PackResources select(
      PackResources pack, boolean master, Set<ResourceLocation> items) {
    if (BUILT_IN.equals(pack.packId())) {
      return hideResources(
          pack,
          resource -> {
            var item = VanillaHeldModels.builtInOwner(resource);
            return item != null && !items.contains(item);
          });
    }
    if (!isRefinedTools(pack)) return pack;
    return new FilteredPack(
        pack,
        resource -> {
          if (!master) return true;
          var item = VanillaHeldModels.refinedOwner(resource);
          return item != null && !items.contains(item);
        },
        true);
  }

  /** Filters client resources while retaining their pack identity and close ownership. */
  public static PackResources hideResources(
      PackResources pack, Predicate<ResourceLocation> filter) {
    return new FilteredPack(pack, Objects.requireNonNull(filter), false);
  }

  private record Selection(boolean refinedTools, boolean master, Set<ResourceLocation> items) {}

  private record FilteredPack(
      PackResources original, Predicate<ResourceLocation> filter, boolean refineModel)
      implements PackResources {
    private boolean hidden(PackType type, ResourceLocation location) {
      return type == PackType.CLIENT_RESOURCES && filter.test(location);
    }

    @Override
    public IoSupplier<InputStream> getRootResource(String... path) {
      return original.getRootResource(path);
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
      return hidden(type, location)
          ? null
          : adapt(type, location, original.getResource(type, location));
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
      original.listResources(
          type,
          namespace,
          path,
          (location, supplier) -> {
            if (!hidden(type, location)) output.accept(location, adapt(type, location, supplier));
          });
    }

    private IoSupplier<InputStream> adapt(
        PackType type, ResourceLocation location, IoSupplier<InputStream> supplier) {
      return refineModel && type == PackType.CLIENT_RESOURCES
          ? FlintAndSteelModelRepair.adapt(location, supplier)
          : supplier;
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
      return original.getNamespaces(type);
    }

    @Override
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) throws IOException {
      return original.getMetadataSection(serializer);
    }

    @Override
    public PackLocationInfo location() {
      return original.location();
    }

    @Override
    public boolean isHidden() {
      return original.isHidden();
    }

    @Override
    public void close() {
      original.close();
    }
  }
}
