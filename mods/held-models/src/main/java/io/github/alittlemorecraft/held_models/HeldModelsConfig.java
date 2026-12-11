package io.github.alittlemorecraft.held_models;

import com.electronwill.nightconfig.core.io.WritingException;
import com.mojang.logging.LogUtils;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

public final class HeldModelsConfig {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final ModConfigSpec SPEC;
  private static final Map<Category, CategoryValues> VALUES;

  private static volatile Preferences preferences = Preferences.defaults();
  private static volatile Map<ResourceLocation, Category> supportedItems = Map.of();

  static {
    var builder = new ModConfigSpec.Builder();
    var values = new EnumMap<Category, CategoryValues>(Category.class);
    for (var category : Category.values()) {
      builder.push(category.key());
      values.put(
          category,
          new CategoryValues(
              builder.define("enabled", true),
              builder.defineListAllowEmpty(
                  "items_on", List.<String>of(), null, HeldModelsConfig::validItemId),
              builder.defineListAllowEmpty(
                  "items_off", List.<String>of(), null, HeldModelsConfig::validItemId)));
      builder.pop();
    }
    VALUES = Map.copyOf(values);
    SPEC = builder.build();
  }

  private HeldModelsConfig() {}

  public static void register(ModContainer container) {
    var bus = container.getEventBus();
    bus.addListener(ModConfigEvent.Loading.class, HeldModelsConfig::readConfig);
    bus.addListener(ModConfigEvent.Reloading.class, HeldModelsConfig::readConfig);
    bus.addListener(
        ModConfigEvent.Unloading.class,
        event -> {
          if (event.getConfig().getSpec() == SPEC) preferences = Preferences.defaults();
        });
    container.registerConfig(ModConfig.Type.CLIENT, SPEC);
  }

  /**
   * Publishes the complete supported catalogue, including items currently disabled by preferences.
   */
  public static void setSupportedItems(Map<ResourceLocation, Category> items) {
    supportedItems = Map.copyOf(items);
  }

  public static Map<ResourceLocation, Category> supportedItems() {
    return supportedItems;
  }

  /** Returns an item's saved preference. The caller applies any external master setting. */
  public static boolean isItemEnabled(ResourceLocation id) {
    Category category = supportedItems.get(id);
    return category != null && preferences.enabled(id, category);
  }

  public static Preferences preferences() {
    return preferences.withSupportedCategories(supportedItems);
  }

  public static SaveResult save(Preferences original, Preferences draft) {
    Map<ResourceLocation, Category> catalogue = supportedItems;
    Preferences current = preferences.withSupportedCategories(catalogue);
    if (!current.equals(original)) return SaveResult.CHANGED_ON_DISK;
    if (current.equals(draft)) return SaveResult.UNCHANGED_MODELS;
    if (!SPEC.isLoaded()) return SaveResult.WRITE_FAILED;

    Preferences beforeWrite = preferences;
    writeValues(draft);
    try {
      SPEC.save();
    } catch (WritingException exception) {
      writeValues(beforeWrite);
      LOGGER.error("Could not save Held Models preferences", exception);
      return SaveResult.WRITE_FAILED;
    }
    return current.selectionDiffers(draft, catalogue)
        ? SaveResult.CHANGED_MODELS
        : SaveResult.UNCHANGED_MODELS;
  }

  private static void readConfig(ModConfigEvent event) {
    if (event.getConfig().getSpec() != SPEC || !SPEC.isLoaded()) return;

    var disabled = EnumSet.noneOf(Category.class);
    var overrides = new HashMap<ResourceLocation, ItemOverride>();
    for (var category : Category.values()) {
      var values = VALUES.get(category);
      if (!values.enabled().get()) disabled.add(category);
      values
          .on()
          .get()
          .forEach(
              id -> overrides.put(ResourceLocation.parse(id), new ItemOverride(category, true)));
      values
          .off()
          .get()
          .forEach(
              id -> overrides.put(ResourceLocation.parse(id), new ItemOverride(category, false)));
    }
    preferences = new Preferences(disabled, overrides);
  }

  private static void writeValues(Preferences state) {
    VALUES.forEach(
        (category, values) -> {
          values.enabled().set(state.categoryEnabled(category));
          values.on().set(state.itemIds(category, true));
          values.off().set(state.itemIds(category, false));
        });
  }

  private static boolean validItemId(Object value) {
    if (!(value instanceof String id)) return false;
    ResourceLocation location = ResourceLocation.tryParse(id);
    return location != null && !location.getPath().isEmpty();
  }

  private record CategoryValues(
      ModConfigSpec.BooleanValue enabled,
      ModConfigSpec.ConfigValue<List<? extends String>> on,
      ModConfigSpec.ConfigValue<List<? extends String>> off) {}

  public enum Category {
    TOOLS("tools"),
    WEAPONS_AND_AMMUNITION("weapons_and_ammunition"),
    BUCKETS("buckets"),
    INSTRUMENTS_AND_OTHER_ITEMS("instruments_and_other_items");

    private final String key;

    Category(String key) {
      this.key = key;
    }

    public String key() {
      return key;
    }
  }

  public enum Choice {
    USE_CATEGORY,
    ON,
    OFF
  }

  public enum SaveResult {
    UNCHANGED_MODELS,
    CHANGED_MODELS,
    CHANGED_ON_DISK,
    WRITE_FAILED
  }

  public record ItemOverride(Category category, boolean enabled) {}

  public record Preferences(
      Set<Category> disabledCategories, Map<ResourceLocation, ItemOverride> itemOverrides) {
    public Preferences {
      disabledCategories = Set.copyOf(disabledCategories);
      itemOverrides = Map.copyOf(itemOverrides);
    }

    public static Preferences defaults() {
      return new Preferences(Set.of(), Map.of());
    }

    public boolean categoryEnabled(Category category) {
      return !disabledCategories.contains(category);
    }

    public boolean enabled(ResourceLocation item, Category category) {
      ItemOverride override = itemOverrides.get(item);
      return override == null ? categoryEnabled(category) : override.enabled();
    }

    public Choice choice(ResourceLocation item) {
      ItemOverride override = itemOverrides.get(item);
      if (override == null) return Choice.USE_CATEGORY;
      return override.enabled() ? Choice.ON : Choice.OFF;
    }

    public long exceptionCount(Category category) {
      return itemOverrides.values().stream()
          .filter(override -> override.category() == category)
          .count();
    }

    public Preferences withItem(ResourceLocation id, Category category, Choice choice) {
      var overrides = new HashMap<>(itemOverrides);
      if (choice == Choice.USE_CATEGORY) {
        overrides.remove(id);
      } else {
        overrides.put(id, new ItemOverride(category, choice == Choice.ON));
      }
      return new Preferences(disabledCategories, overrides);
    }

    public Preferences withAll(Category category, boolean enabled) {
      return changeCategory(category, enabled, Map.of());
    }

    public Preferences restoreCategory(Category category, Preferences previous) {
      return changeCategory(category, previous.categoryEnabled(category), previous.itemOverrides);
    }

    public boolean selectionDiffers(Preferences other, Map<ResourceLocation, Category> catalogue) {
      return catalogue.entrySet().stream()
          .anyMatch(
              item ->
                  enabled(item.getKey(), item.getValue())
                      != other.enabled(item.getKey(), item.getValue()));
    }

    private Preferences changeCategory(
        Category category, boolean enabled, Map<ResourceLocation, ItemOverride> replacement) {
      var disabled = EnumSet.noneOf(Category.class);
      disabled.addAll(disabledCategories);
      if (enabled) {
        disabled.remove(category);
      } else {
        disabled.add(category);
      }

      var overrides = new HashMap<>(itemOverrides);
      overrides.values().removeIf(override -> override.category() == category);
      replacement.forEach(
          (id, override) -> {
            if (override.category() == category) overrides.put(id, override);
          });
      return new Preferences(disabled, overrides);
    }

    private Preferences withSupportedCategories(Map<ResourceLocation, Category> catalogue) {
      var overrides = new HashMap<>(itemOverrides);
      overrides.replaceAll(
          (id, value) ->
              new ItemOverride(catalogue.getOrDefault(id, value.category()), value.enabled()));
      return new Preferences(disabledCategories, overrides);
    }

    private List<String> itemIds(Category category, boolean enabled) {
      return itemOverrides.entrySet().stream()
          .filter(
              item ->
                  item.getValue().category() == category && item.getValue().enabled() == enabled)
          .map(item -> item.getKey().toString())
          .sorted()
          .toList();
    }
  }
}
