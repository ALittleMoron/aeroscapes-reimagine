package dev.aeroscapes.sky;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class WhaleSaveMigration {
  private static final List<String> BLOCKS =
      List.of("whale_bone_block", "cracked_whale_bone_block", "whale_meat_block");

  private WhaleSaveMigration() {}

  @SubscribeEvent
  public static void registerAliases(RegisterEvent event) {
    if (ModList.get().isLoaded("skywhales")) return;
    var blocks = event.getRegistry(Registries.BLOCK);
    if (blocks != null) BLOCKS.forEach(name -> alias(blocks, name));
    var items = event.getRegistry(Registries.ITEM);
    if (items != null) {
      BLOCKS.forEach(name -> alias(items, name));
      for (String name : List.of("raw_whale_meat", "cooked_whale_meat", "whale_bone_dust"))
        alias(items, name);
    }
    var entities = event.getRegistry(Registries.ENTITY_TYPE);
    if (entities != null) alias(entities, "sky_whale");
  }

  private static void alias(Registry<?> registry, String name) {
    registry.addAlias(
        ResourceLocation.fromNamespaceAndPath("skywhales", name),
        ResourceLocation.fromNamespaceAndPath("sky_fauna", name));
  }
}
