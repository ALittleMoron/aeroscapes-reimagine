package dev.aeroscapes.movement;

import com.mojang.serialization.DynamicOps;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class HookSaveMigration {
  private static final String OLD = "yo_hooks:";
  private static final String NEW = "endurance:";
  private static final List<String> MATERIALS =
      List.of("copper", "iron", "gold", "diamond", "netherite");
  private static final List<String> ENCHANTMENTS = List.of("agility", "gentle_touch", "long_reach");

  private HookSaveMigration() {}

  @SubscribeEvent
  public static void registerItemAliases(RegisterEvent event) {
    var registry = event.getRegistry(Registries.ITEM);
    if (registry == null) return;
    for (String material : MATERIALS) {
      for (String item : List.of(material + "_grappling_hook", material + "_hook_head")) {
        registry.addAlias(ResourceLocation.parse(OLD + item), ResourceLocation.parse(NEW + item));
      }
    }
  }

  public static <T> T migrate(DynamicOps<T> ops, T stack) {
    var components = ops.get(stack, "components").result().orElse(null);
    if (components == null) return stack;
    T migrated = components;
    for (String component : List.of("minecraft:enchantments", "minecraft:stored_enchantments")) {
      var serialized = ops.get(migrated, component).result().orElse(null);
      if (serialized == null) continue;
      var levels = ops.get(serialized, "levels").result();
      var old = levels.orElse(serialized);
      var updated = migrateLevels(ops, old);
      if (updated != old) {
        var replacement = levels.isPresent() ? ops.set(serialized, "levels", updated) : updated;
        migrated = ops.set(migrated, component, replacement);
      }
    }
    for (String component : List.of(OLD + "hook_active", OLD + "hook_id")) {
      if (ops.get(migrated, component).result().isPresent())
        migrated = ops.remove(migrated, component);
      if (ops.get(migrated, "!" + component).result().isPresent())
        migrated = ops.remove(migrated, "!" + component);
    }
    return migrated != components ? ops.set(stack, "components", migrated) : stack;
  }

  private static <T> T migrateLevels(DynamicOps<T> ops, T levels) {
    for (String path : ENCHANTMENTS) {
      var legacy = ops.get(levels, OLD + path).result().orElse(null);
      if (legacy == null) continue;
      var current = ops.get(levels, NEW + path).result().orElse(null);
      if (current == null || level(ops, legacy) > level(ops, current))
        levels = ops.set(levels, NEW + path, legacy);
      levels = ops.remove(levels, OLD + path);
    }
    return levels;
  }

  private static <T> int level(DynamicOps<T> ops, T encoded) {
    return ops.getNumberValue(encoded).result().map(Number::intValue).orElse(0);
  }
}
