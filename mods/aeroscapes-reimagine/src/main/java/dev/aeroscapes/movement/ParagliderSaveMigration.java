package dev.aeroscapes.movement;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModMismatchEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class ParagliderSaveMigration {
  private static final String OLD_PREFIX = "paraglider:";
  private static final String OWNED_PREFIX = "aeroscapes_reimagine:";
  private static final String LEGACY_POSE = "paraglider:paragliding";
  private static final String LEGACY_VESSELS = "paraglider:vessel_container";
  private static final String LEGACY_RESERVE = "paraglider:botw_stamina";
  private static final String RESERVE = "aeroscapes_reimagine:stamina_reserve";
  private static final String LEGACY_HEALTH = "paraglider:heart_container";
  private static final String LEGACY_CAPACITY = "paraglider:stamina_vessel";
  private static final String MAX_HEALTH = "minecraft:generic.max_health";
  private static final String MAX_STAMINA = "paraglider:max_stamina";
  private static final String CONVERTED_VESSELS = "aeroscapes_reimagine_converted_vessels";
  private static final int DEFAULT_STAMINA = 1000;
  private static final Set<String> STATUES =
      Set.of(
          "goddess_statue",
          "kakariko_goddess_statue",
          "goron_goddess_statue",
          "rito_goddess_statue",
          "horned_statue");
  private static final Set<String> STATUE_STRUCTURES =
      Set.of("tarrey_town_goddess_statue", "underground_horned_statue", "nether_horned_statue");
  private static final Set<String> RETIRED_ITEMS =
      Set.of("heart_container", "stamina_vessel", "spirit_orb", "anti_vessel", "essence");
  private static final Map<String, String> ITEM_REPLACEMENTS =
      Map.of(
          "paraglider", "woven_glider",
          "deku_leaf", "woven_glider",
          "energizing_elixir_1", "energizing_elixir_1",
          "energizing_elixir_2", "energizing_elixir_2",
          "energizing_elixir_3", "energizing_elixir_3",
          "enduring_elixir_1", "enduring_elixir_1",
          "enduring_elixir_2", "enduring_elixir_2",
          "enduring_elixir_3", "enduring_elixir_3",
          "energizing_mixture", "energizing_mixture",
          "enduring_mixture", "enduring_mixture");
  private static final List<String> STAMINA_ATTRIBUTES =
      List.of(
          "max_stamina",
          "stamina_efficiency",
          "stamina_recovery",
          "paragliding_stamina_efficiency",
          "running_stamina_efficiency",
          "swimming_stamina_efficiency");

  private ParagliderSaveMigration() {}

  @SubscribeEvent
  public static void registerAliases(RegisterEvent event) {
    if (ModList.get().isLoaded("paraglider")) return;
    var key = event.getRegistryKey();
    var registry = event.getRegistry();
    if (registry == null) return;
    if (key.equals(Registries.ITEM)) {
      ITEM_REPLACEMENTS.forEach((from, to) -> registry.addAlias(legacyId(from), ownedId(to)));
    } else if (key.equals(Registries.BLOCK)) {
      STATUES.forEach(
          from -> registry.addAlias(legacyId(from), ResourceLocation.withDefaultNamespace("air")));
    } else if (key.equals(Registries.ATTRIBUTE)) {
      STAMINA_ATTRIBUTES.forEach(path -> registry.addAlias(legacyId(path), ownedId(path)));
    } else if (key.equals(Registries.MOB_EFFECT)) {
      registry.addAlias(legacyId("stamina_efficiency"), ownedId("stamina_efficiency"));
    }
  }

  @SubscribeEvent
  public static void acknowledgeMigratedMod(ModMismatchEvent event) {
    var previous = event.getPreviousVersion("paraglider");
    if (previous != null
        && previous.toString().equals("21.1.5")
        && event.getCurrentVersion("paraglider") == null) {
      event.markResolved("paraglider");
    }
  }

  public static Codec<ItemStack> migrateItems(Codec<ItemStack> vanilla) {
    return Codec.of(vanilla, new LegacyStackDecoder(vanilla));
  }

  private record LegacyStackDecoder(Codec<ItemStack> vanilla) implements Decoder<ItemStack> {
    @Override
    public <T> DataResult<Pair<ItemStack, T>> decode(DynamicOps<T> ops, T input) {
      String id = ops.get(input, "id").flatMap(ops::getStringValue).result().orElse("");
      if (ModList.get().isLoaded("paraglider")) return vanilla.decode(ops, input);
      if (!id.startsWith(OLD_PREFIX)) {
        return vanilla
            .decode(ops, input)
            .map(pair -> pair.mapFirst(LegacyStackDecoder::compactBundle));
      }
      String path = id.substring(OLD_PREFIX.length());
      // The vanilla stack codec rejects an alias to air, invalidating nested container lists.
      if (RETIRED_ITEMS.contains(path) || STATUES.contains(path)) {
        return DataResult.success(Pair.of(ItemStack.EMPTY, input));
      }
      String replacement = ITEM_REPLACEMENTS.get(path);
      if (replacement == null) return vanilla.decode(ops, input);
      T migrated = ops.set(input, "id", ops.createString(OWNED_PREFIX + replacement));
      var components = ops.get(migrated, "components").result();
      if (components.isPresent()) {
        T openFlagRemoved =
            ops.remove(ops.remove(components.get(), LEGACY_POSE), "!" + LEGACY_POSE);
        migrated = ops.set(migrated, "components", openFlagRemoved);
      }
      return vanilla
          .decode(ops, migrated)
          .map(pair -> pair.mapFirst(LegacyStackDecoder::compactBundle));
    }

    private static ItemStack compactBundle(ItemStack stack) {
      var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
      if (bundle == null || bundle.isEmpty()) return stack;
      // Retired items leave holes in numbered slots, but a bundle encodes a dense list.
      var kept = bundle.itemCopyStream().filter(item -> !item.isEmpty()).toList();
      if (kept.size() != bundle.size())
        stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(kept));
      return stack;
    }
  }

  public static void migratePlayer(CompoundTag player) {
    if (ModList.get().isLoaded("paraglider")) return;
    var attachments = player.getCompound("neoforge:attachments");
    var vessels = attachments.getCompound(LEGACY_VESSELS);
    if (attachments.contains(LEGACY_RESERVE, Tag.TAG_COMPOUND)
        && !attachments.contains(RESERVE, Tag.TAG_COMPOUND)) {
      attachments.put(RESERVE, attachments.getCompound(LEGACY_RESERVE));
    }
    attachments.remove(LEGACY_RESERVE);
    attachments.remove(LEGACY_VESSELS);
    attachments.remove("paraglider:movement_state");
    attachments.remove("paraglider:movement_init");

    boolean credited = player.getCompound("NeoForgeData").getBoolean(CONVERTED_VESSELS);
    int healthGain = credited ? 0 : 2 * Math.clamp(vessels.getInt("heartContainers"), 0, 20);
    int staminaGain = credited ? 0 : 200 * Math.clamp(vessels.getInt("staminaVessels"), 0, 10);
    var attributes = player.getList("attributes", Tag.TAG_COMPOUND);
    migrateHealth(attributes, healthGain, credited && vessels.getInt("heartContainers") == 0);
    migrateCapacity(attributes, staminaGain, credited && vessels.getInt("staminaVessels") == 0);
    if (!attributes.isEmpty()) player.put("attributes", attributes);
  }

  private static void migrateHealth(ListTag attributes, int fallbackGain, boolean credited) {
    var health = findAttribute(attributes, MAX_HEALTH);
    if (health == null) {
      if (fallbackGain > 0) attributes.add(attribute(MAX_HEALTH, 20 + fallbackGain));
      return;
    }
    var inherited = removeNativeModifier(health, LEGACY_HEALTH);
    if (!credited && (inherited != null || fallbackGain > 0)) {
      // Vanilla copies base values on respawn. It drops permanent modifiers during that copy.
      double gain = inherited != null ? inherited : fallbackGain;
      health.putDouble("base", health.getDouble("base") + gain);
    }
  }

  private static void migrateCapacity(ListTag attributes, int fallbackGain, boolean credited) {
    var nativeAttribute = findAttribute(attributes, MAX_STAMINA);
    String owned = OWNED_PREFIX + "max_stamina";
    if (findAttribute(attributes, owned) != null) {
      if (nativeAttribute != null) attributes.remove(nativeAttribute);
    } else if (nativeAttribute != null) {
      var inherited = removeNativeModifier(nativeAttribute, LEGACY_CAPACITY);
      double nativeBase =
          inherited != null && !credited ? inherited : DEFAULT_STAMINA + fallbackGain;
      nativeAttribute.putDouble("base", nativeAttribute.getDouble("base") + nativeBase);
      nativeAttribute.putString("id", owned);
    } else if (fallbackGain > 0) {
      attributes.add(attribute(owned, DEFAULT_STAMINA + fallbackGain));
    }
  }

  private static CompoundTag findAttribute(ListTag attributes, String id) {
    for (int index = 0; index < attributes.size(); index++) {
      var attribute = attributes.getCompound(index);
      if (attribute.getString("id").equals(id)) return attribute;
    }
    return null;
  }

  private static CompoundTag attribute(String id, double base) {
    var result = new CompoundTag();
    result.putString("id", id);
    result.putDouble("base", base);
    return result;
  }

  private static Double removeNativeModifier(CompoundTag attribute, String id) {
    var modifiers = attribute.getList("modifiers", Tag.TAG_COMPOUND);
    for (int index = 0; index < modifiers.size(); index++) {
      var modifier = modifiers.getCompound(index);
      if (modifier.getString("id").equals(id)) {
        modifiers.remove(index);
        if (modifiers.isEmpty()) attribute.remove("modifiers");
        return modifier.getDouble("amount");
      }
    }
    return null;
  }

  public static void migrateChunk(CompoundTag chunk) {
    if (ModList.get().isLoaded("paraglider")) return;
    var structures = chunk.getCompound("structures");
    boolean changed = removeStructureEntries(structures.getCompound("starts"));
    changed |= removeStructureEntries(structures.getCompound("References"));
    var sections = chunk.getList(ChunkSerializer.SECTIONS_TAG, Tag.TAG_COMPOUND);
    boolean removedStatue = false;
    for (int index = 0; index < sections.size(); index++) {
      var palette =
          sections
              .getCompound(index)
              .getCompound("block_states")
              .getList("palette", Tag.TAG_COMPOUND);
      for (int entry = 0; entry < palette.size(); entry++) {
        var state = palette.getCompound(entry);
        String name = state.getString("Name");
        if (name.startsWith(OLD_PREFIX) && STATUES.contains(name.substring(OLD_PREFIX.length()))) {
          boolean waterlogged =
              state.getCompound("Properties").getString("waterlogged").equals("true");
          state.putString("Name", waterlogged ? "minecraft:water" : "minecraft:air");
          state.remove("Properties");
          removedStatue = true;
        }
      }
    }
    if (removedStatue) {
      for (int index = 0; index < sections.size(); index++) {
        var section = sections.getCompound(index);
        section.remove(ChunkSerializer.BLOCK_LIGHT_TAG);
        section.remove(ChunkSerializer.SKY_LIGHT_TAG);
      }
      chunk.putBoolean(ChunkSerializer.IS_LIGHT_ON_TAG, false);
      chunk.remove(ChunkSerializer.HEIGHTMAPS_TAG);
    }
    if (changed || removedStatue) chunk.putBoolean("shouldSave", true);
  }

  private static boolean removeStructureEntries(CompoundTag structures) {
    boolean changed = false;
    for (String path : STATUE_STRUCTURES) {
      String id = OLD_PREFIX + path;
      if (structures.contains(id)) {
        structures.remove(id);
        changed = true;
      }
    }
    return changed;
  }

  private static ResourceLocation legacyId(String path) {
    return ResourceLocation.fromNamespaceAndPath("paraglider", path);
  }

  private static ResourceLocation ownedId(String path) {
    return ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", path);
  }
}
