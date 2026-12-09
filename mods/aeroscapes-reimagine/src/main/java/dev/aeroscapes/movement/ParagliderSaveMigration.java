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
  private static final String PACK_PREFIX = "aeroscapes_reimagine:";
  private static final String ENDURANCE_PREFIX = "endurance:";
  private static final String LEGACY_POSE = "paraglider:paragliding";
  private static final String LEGACY_VESSELS = "paraglider:vessel_container";
  private static final String LEGACY_RESERVE = "paraglider:botw_stamina";
  private static final String PACK_RESERVE = PACK_PREFIX + "stamina_reserve";
  private static final String RESERVE = ENDURANCE_PREFIX + "stamina_reserve";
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
  private static final Set<String> GLIDER_ITEMS =
      Set.of(
          "basic_glider",
          "woven_glider",
          "reinforced_glider",
          "woven_glider_canopy",
          "reinforced_glider_canopy");
  private static final Set<String> ELIXIR_ITEMS =
      Set.of(
          "energizing_elixir_1",
          "energizing_elixir_2",
          "energizing_elixir_3",
          "enduring_elixir_1",
          "enduring_elixir_2",
          "enduring_elixir_3",
          "energizing_mixture",
          "enduring_mixture");
  private static final Map<String, String> LEGACY_GLIDERS =
      Map.of("paraglider", "woven_glider", "deku_leaf", "woven_glider");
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
    boolean legacy = !ModList.get().isLoaded("paraglider");
    var key = event.getRegistryKey();
    var registry = event.getRegistry();
    if (registry == null) return;
    if (key.equals(Registries.ITEM)) {
      GLIDER_ITEMS.forEach(path -> registry.addAlias(packId(path), enduranceId(path)));
      ELIXIR_ITEMS.forEach(path -> registry.addAlias(packId(path), enduranceId(path)));
      if (legacy) {
        LEGACY_GLIDERS.forEach((from, to) -> registry.addAlias(legacyId(from), enduranceId(to)));
        ELIXIR_ITEMS.forEach(path -> registry.addAlias(legacyId(path), enduranceId(path)));
      }
    } else if (legacy && key.equals(Registries.BLOCK)) {
      STATUES.forEach(
          from -> registry.addAlias(legacyId(from), ResourceLocation.withDefaultNamespace("air")));
    } else if (key.equals(Registries.ATTRIBUTE)) {
      STAMINA_ATTRIBUTES.forEach(path -> registry.addAlias(packId(path), enduranceId(path)));
      if (legacy) {
        STAMINA_ATTRIBUTES.forEach(path -> registry.addAlias(legacyId(path), enduranceId(path)));
      }
    } else if (key.equals(Registries.MOB_EFFECT)) {
      registry.addAlias(packId("stamina_efficiency"), enduranceId("stamina_efficiency"));
      if (legacy) {
        registry.addAlias(legacyId("stamina_efficiency"), enduranceId("stamina_efficiency"));
      }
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
      input = HookSaveMigration.migrate(ops, input);
      String id = ops.get(input, "id").flatMap(ops::getStringValue).result().orElse("");
      String replacement = null;
      if (id.startsWith(PACK_PREFIX)) {
        String path = id.substring(PACK_PREFIX.length());
        if (GLIDER_ITEMS.contains(path) || ELIXIR_ITEMS.contains(path)) replacement = path;
      } else if (id.startsWith(OLD_PREFIX) && !ModList.get().isLoaded("paraglider")) {
        String path = id.substring(OLD_PREFIX.length());
        // The stack codec rejects air as an item, including in nested containers.
        if (RETIRED_ITEMS.contains(path) || STATUES.contains(path)) {
          return DataResult.success(Pair.of(ItemStack.EMPTY, input));
        }
        replacement = ELIXIR_ITEMS.contains(path) ? path : LEGACY_GLIDERS.get(path);
      }
      T migrated = input;
      if (replacement != null) {
        migrated = ops.set(input, "id", ops.createString(ENDURANCE_PREFIX + replacement));
        var components = ops.get(migrated, "components").result();
        if (components.isPresent()) {
          T closed = ops.remove(ops.remove(components.get(), LEGACY_POSE), "!" + LEGACY_POSE);
          migrated = ops.set(migrated, "components", closed);
        }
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
    var attachments = player.getCompound("neoforge:attachments");
    var attributes = player.getList("attributes", Tag.TAG_COMPOUND);
    var effects = player.getList("active_effects", Tag.TAG_COMPOUND);
    moveReserve(attachments, PACK_RESERVE);
    for (String path : STAMINA_ATTRIBUTES) {
      migrateEntry(attributes, PACK_PREFIX + path, ENDURANCE_PREFIX + path);
    }
    migrateEntry(
        effects, PACK_PREFIX + "stamina_efficiency", ENDURANCE_PREFIX + "stamina_efficiency");
    if (!ModList.get().isLoaded("paraglider")) {
      migrateLegacyPlayer(player, attachments, attributes);
      for (String path : STAMINA_ATTRIBUTES) {
        migrateEntry(attributes, OLD_PREFIX + path, ENDURANCE_PREFIX + path);
      }
      migrateEntry(
          effects, OLD_PREFIX + "stamina_efficiency", ENDURANCE_PREFIX + "stamina_efficiency");
    }
    var efficiency = findEntry(attributes, ENDURANCE_PREFIX + "stamina_efficiency");
    if (efficiency != null) {
      // The saved effect removes its attribute modifier by this ID on expiry.
      migrateEntry(
          efficiency.getList("modifiers", Tag.TAG_COMPOUND),
          OLD_PREFIX + "stamina_efficiency",
          ENDURANCE_PREFIX + "stamina_efficiency");
    }
    if (!attributes.isEmpty()) player.put("attributes", attributes);
  }

  private static void moveReserve(CompoundTag attachments, String previous) {
    if (attachments.contains(previous, Tag.TAG_COMPOUND)
        && !attachments.contains(RESERVE, Tag.TAG_COMPOUND)) {
      attachments.put(RESERVE, attachments.getCompound(previous));
    }
    attachments.remove(previous);
  }

  private static void migrateLegacyPlayer(
      CompoundTag player, CompoundTag attachments, ListTag attributes) {
    var vessels = attachments.getCompound(LEGACY_VESSELS);
    moveReserve(attachments, LEGACY_RESERVE);
    attachments.remove(LEGACY_VESSELS);
    attachments.remove("paraglider:movement_state");
    attachments.remove("paraglider:movement_init");

    boolean credited = player.getCompound("NeoForgeData").getBoolean(CONVERTED_VESSELS);
    int healthGain = credited ? 0 : 2 * Math.clamp(vessels.getInt("heartContainers"), 0, 20);
    int staminaGain = credited ? 0 : 200 * Math.clamp(vessels.getInt("staminaVessels"), 0, 10);
    migrateHealth(attributes, healthGain, credited && vessels.getInt("heartContainers") == 0);
    migrateCapacity(attributes, staminaGain, credited && vessels.getInt("staminaVessels") == 0);
  }

  private static void migrateEntry(ListTag entries, String from, String to) {
    var previous = findEntry(entries, from);
    if (previous == null) return;
    if (findEntry(entries, to) == null) previous.putString("id", to);
    else entries.remove(previous);
  }

  private static void migrateHealth(ListTag attributes, int fallbackGain, boolean credited) {
    var health = findEntry(attributes, MAX_HEALTH);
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
    var nativeAttribute = findEntry(attributes, MAX_STAMINA);
    String owned = ENDURANCE_PREFIX + "max_stamina";
    if (findEntry(attributes, owned) != null) {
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

  private static CompoundTag findEntry(ListTag entries, String id) {
    for (int index = 0; index < entries.size(); index++) {
      var entry = entries.getCompound(index);
      if (entry.getString("id").equals(id)) return entry;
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

  private static ResourceLocation packId(String path) {
    return ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", path);
  }

  private static ResourceLocation enduranceId(String path) {
    return ResourceLocation.fromNamespaceAndPath("endurance", path);
  }
}
