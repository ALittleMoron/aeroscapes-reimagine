package dev.aeroscapes.regression;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;

public final class StatueGenerationRegression {
  private StatueGenerationRegression() {}

  public static void run(MinecraftServer server) {
    var registries = server.registryAccess();
    var structures = registries.registryOrThrow(Registries.STRUCTURE);
    var placements = registries.registryOrThrow(Registries.STRUCTURE_SET);
    for (String path :
        List.of(
            "tarrey_town_goddess_statue", "underground_horned_statue", "nether_horned_statue")) {
      var id = ResourceLocation.fromNamespaceAndPath("paraglider", path);
      require(
          !structures.containsKey(id) && !placements.containsKey(id),
          "Retired statue still has a generation entry: " + id);
    }
    var spiritOrb = ResourceLocation.fromNamespaceAndPath("paraglider", "spirit_orb");
    require(!BuiltInRegistries.ITEM.containsKey(spiritOrb), "Spirit Orbs still registered");
    for (String path :
        List.of(
            "goddess_statue",
            "kakariko_goddess_statue",
            "goron_goddess_statue",
            "rito_goddess_statue",
            "horned_statue")) {
      var id = ResourceLocation.fromNamespaceAndPath("paraglider", path);
      require(
          !BuiltInRegistries.BLOCK.containsKey(id) && BuiltInRegistries.BLOCK.get(id) == Blocks.AIR,
          "Retired statue is only an alias to air: " + id);
    }
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
