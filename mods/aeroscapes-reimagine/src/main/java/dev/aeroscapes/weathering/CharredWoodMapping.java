package dev.aeroscapes.weathering;

import com.ordana.immersive_weathering.blocks.charred.Charred;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.mehvahdjukaar.moonlight.api.set.wood.WoodType;
import net.mehvahdjukaar.moonlight.api.set.wood.WoodTypeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class CharredWoodMapping {
  private static final String GENERIC = "generic";
  // Store stable species names in chunk palettes. The provider's registry iteration order can vary.
  private static final Map<String, ResourceLocation> MATERIALS = materials();
  private static final List<ResourceLocation> LOOKUP_ORDER =
      MATERIALS.values().stream()
          .sorted(
              Comparator.comparingInt((ResourceLocation id) -> id.getPath().length()).reversed())
          .toList();
  public static final Property<String> MATERIAL = new MaterialProperty();

  private CharredWoodMapping() {}

  private static Map<String, ResourceLocation> materials() {
    var materials = new LinkedHashMap<String, ResourceLocation>();
    add(
        materials,
        "minecraft",
        "acacia bamboo birch cherry crimson dark_oak jungle mangrove oak spruce warped");
    add(materials, "betterarcheology", "rotten");
    add(
        materials,
        "betterend",
        "dragon_tree end_lotus helix_tree jellyshroom lacugrove lucernia mossy_glowshroom"
            + " pythadendron tenanea umbrella_tree");
    add(
        materials,
        "betternether",
        "anchor_tree common gloomwood mushroom_fir nether_mushroom nether_reed nether_sakura rubeus"
            + " stalagnate wart willow");
    add(materials, "hexcasting", "edified");
    add(materials, "hybrid_aquatic", "driftwood");
    add(materials, "irons_spellbooks", "wisewood");
    add(materials, "luminous_nether", "mushroom withered");
    add(
        materials,
        "natures_spirit",
        "aspen cedar coconut cypress fir ghaf joshua larch mahogany maple olive palo_verde redwood"
            + " saxaul sugi willow wisteria");
    add(materials, "quark", "ancient azalea blossom");
    add(materials, "ribbits", "mossy_oak");
    add(materials, "spawn", "date rotten");
    add(materials, "wetland_whimsy", "bald_cypress");
    return Map.copyOf(materials);
  }

  private static void add(Map<String, ResourceLocation> materials, String namespace, String paths) {
    for (String path : paths.split(" ")) {
      var name = ResourceLocation.fromNamespaceAndPath(namespace, path);
      materials.put(key(name), name);
    }
  }

  private static String key(ResourceLocation name) {
    return name.getNamespace() + "_" + name.getPath();
  }

  public static BlockState preserve(BlockState source, BlockState charred) {
    if (charred == null || !charred.hasProperty(MATERIAL)) return charred;
    if (source.hasProperty(MATERIAL)) return charred.setValue(MATERIAL, source.getValue(MATERIAL));
    var wood = WoodTypeRegistry.INSTANCE.getBlockTypeOf(source.getBlock());
    var id = wood == null ? null : WoodTypeRegistry.INSTANCE.getKey(wood);
    if (id != null && MATERIALS.containsKey(key(id))) return charred.setValue(MATERIAL, key(id));

    var sourceId = BuiltInRegistries.BLOCK.getKey(source.getBlock());
    String path = "_" + sourceId.getPath() + "_";
    for (var material : LOOKUP_ORDER) {
      boolean sameFamily =
          material.getNamespace().equals(sourceId.getNamespace())
              || (sourceId.getNamespace().equals("chipped")
                  && material.getNamespace().equals("minecraft"));
      if (sameFamily && path.contains("_" + material.getPath() + "_")) {
        return charred.setValue(MATERIAL, key(material));
      }
    }
    return charred;
  }

  public static Block[] blocks() {
    return BuiltInRegistries.BLOCK.stream()
        .filter(
            block -> block instanceof Charred && block.defaultBlockState().hasProperty(MATERIAL))
        .toArray(Block[]::new);
  }

  @Nullable
  static WoodType wood(@Nullable String name) {
    if (name == null || GENERIC.equals(name)) return null;
    var id = MATERIALS.get(name);
    return id == null ? null : WoodTypeRegistry.INSTANCE.get(id);
  }

  @SubscribeEvent
  public static void retainInDrops(BlockDropsEvent event) {
    var block = event.getState();
    if (!block.hasProperty(MATERIAL) || GENERIC.equals(block.getValue(MATERIAL))) return;
    for (var drop : event.getDrops()) {
      var stack = drop.getItem();
      if (stack.getItem() instanceof BlockItem item && item.getBlock() == block.getBlock()) {
        stack.update(
            DataComponents.BLOCK_STATE,
            BlockItemStateProperties.EMPTY,
            value -> value.with(MATERIAL, block));
      }
    }
  }

  @SubscribeEvent
  public static void describe(ItemTooltipEvent event) {
    var state = event.getItemStack().get(DataComponents.BLOCK_STATE);
    if (state == null) return;
    var wood = wood(state.get(MATERIAL));
    if (wood != null) {
      event
          .getToolTip()
          .add(Component.translatable(wood.getTranslationKey()).withStyle(ChatFormatting.GRAY));
    }
  }

  private static final class MaterialProperty extends Property<String> {
    private final List<String> names;

    private MaterialProperty() {
      super("original_wood", String.class);
      var allowed = new ArrayList<String>();
      allowed.add(GENERIC);
      allowed.addAll(MATERIALS.keySet().stream().sorted().toList());
      names = List.copyOf(allowed);
    }

    @Override
    public String getName(String name) {
      return name;
    }

    @Override
    public Collection<String> getPossibleValues() {
      return names;
    }

    @Override
    public Optional<String> getValue(String name) {
      return GENERIC.equals(name) || MATERIALS.containsKey(name)
          ? Optional.of(name)
          : Optional.empty();
    }
  }
}
