package io.github.alittlemorecraft.held_models;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Select native resources before model/state loaders run, including Modefite's separate item graph.
 */
public final class ItemModelResources {
  private static BooleanSupplier requested = () -> true;
  private static Packs externalPacks;

  /** Resource packs owned by a modpack, identified by their active Minecraft pack IDs. */
  public record Packs(
      String refinedTools,
      String modelOverride,
      String mixedAssets,
      UnaryOperator<List<PackResources>> otherFilters) {}

  /** Called during client mod construction, before the resource pack repository is created. */
  public static void useExternalPacks(BooleanSupplier use3d, Packs packs) {
    requested = Objects.requireNonNull(use3d);
    externalPacks = Objects.requireNonNull(packs);
  }

  static boolean usesExternalPacks() {
    return externalPacks != null;
  }

  private static volatile boolean enabled = true;
  private static volatile Set<ResourceLocation> separateHandModels = Set.of();

  private ItemModelResources() {}

  public static boolean enabled() {
    return enabled;
  }

  static boolean refinedModelsLoaded(ResourceLocation item) {
    return separateHandModels.contains(item);
  }

  static void modelsBaked(ResourceManager manager) {
    if (externalPacks == null) return;
    String modelOverride = externalPacks.modelOverride();
    // Polytone also creates temporary one-pack managers. Only inspect the completed bake.
    String directory = "models/item/equipment/held/";
    var active = new HashSet<ResourceLocation>();
    var replaced = new HashSet<ResourceLocation>();
    var leaves =
        manager.listResources(
            "models/item/equipment/held",
            id ->
                id.getPath().endsWith(".json")
                    && (id.getNamespace().equals("hexcasting")
                        || id.getNamespace().equals("hybrid_aquatic")
                        || id.getNamespace().equals("mca")));
    leaves.forEach(
        (id, mesh) -> {
          String name = id.getPath().substring(directory.length(), id.getPath().length() - 5);
          var stack = HeldEquipmentGrip.heldDisplayStack(id.withPath(name));
          if (!HeldEquipmentGrip.separateRefinedDisplay(stack)) return;
          var wrapper = id.withPath("models/item/" + name + ".json");
          if (modelOverride.equals(mesh.sourcePackId())
              && manager
                  .getResource(wrapper)
                  .filter(resource -> modelOverride.equals(resource.sourcePackId()))
                  .isPresent()) active.add(stack);
          else replaced.add(stack);
        });
    active.removeAll(replaced);
    // Selector-only roots, such as battery, come from Hex itself unless another pack overrides
    // them.
    active.removeIf(
        stack -> {
          var selectors =
              manager.getResourceStack(stack.withPath("models/item/" + stack.getPath() + ".json"));
          return selectors.size() > 1 && !modelOverride.equals(selectors.getLast().sourcePackId());
        });
    separateHandModels = Set.copyOf(active);
  }

  public static boolean requested() {
    return requested.getAsBoolean();
  }

  public static List<PackResources> prepare(PackType type, List<PackResources> packs) {
    if (type != PackType.CLIENT_RESOURCES) return packs;
    // Config screens update values before Save; render seams follow the resources actually loaded.
    enabled = requested();
    return select(type, packs, enabled);
  }

  static List<PackResources> select(PackType type, List<PackResources> packs, boolean use3d) {
    var external = externalPacks;
    if (type != PackType.CLIENT_RESOURCES || external == null) return packs;
    var filtered =
        packs.stream()
            .map(
                pack -> {
                  String id = pack.packId();
                  if (id.equals(external.refinedTools()))
                    return new ItemResources(pack, use3d ? Mode.REPAIR_REFINED : Mode.HIDE, null);
                  if (!use3d && id.equals(external.modelOverride()))
                    return new ItemResources(pack, Mode.HIDE, null);
                  if (!use3d && id.equals(external.mixedAssets()))
                    return hideResources(
                        pack, location -> location.getPath().startsWith("models/item/"));
                  return pack;
                })
            .toList();
    return external.otherFilters().apply(filtered);
  }

  /** Filters only client assets while retaining resource-pack metadata and close ownership. */
  public static PackResources hideResources(
      PackResources pack, Predicate<ResourceLocation> filter) {
    return new ItemResources(pack, Mode.FILTER, Objects.requireNonNull(filter));
  }

  private enum Mode {
    REPAIR_REFINED,
    HIDE,
    FILTER
  }

  private record ItemResources(
      PackResources original, Mode mode, Predicate<ResourceLocation> filter)
      implements PackResources {
    private boolean hidden(PackType type, ResourceLocation location) {
      return type == PackType.CLIENT_RESOURCES
          && (mode == Mode.HIDE || mode == Mode.FILTER && filter.test(location));
    }

    private IoSupplier<InputStream> adapt(
        PackType type, ResourceLocation location, IoSupplier<InputStream> supplier) {
      return type == PackType.CLIENT_RESOURCES && mode == Mode.REPAIR_REFINED
          ? FlintAndSteelModelRepair.adapt(location, supplier)
          : supplier;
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

    @Override
    public Set<String> getNamespaces(PackType type) {
      return type == PackType.CLIENT_RESOURCES && mode == Mode.HIDE
          ? Set.of()
          : original.getNamespaces(type);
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
