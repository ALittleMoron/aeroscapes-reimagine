package dev.aeroscapes.season;

import com.agricraft.agricraft.api.crop.AgriCrop;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

public final class AgriCraftSeasonIntegration {
  private static final Map<String, String> BLOCK_ALIASES =
      Map.of(
          "minecraft:carrot", "minecraft:carrots",
          "minecraft:potato", "minecraft:potatoes",
          "minecraft:beetroot", "minecraft:beetroots",
          "minecraft:melon", "minecraft:melon_stem",
          "minecraft:pumpkin", "minecraft:pumpkin_stem",
          "minecraft:sweet_berries", "minecraft:sweet_berry_bush",
          "farmersdelight:cabbage", "farmersdelight:cabbages",
          "farmersdelight:onion", "farmersdelight:onions",
          "farmersdelight:tomato", "farmersdelight:tomatoes");

  private AgriCraftSeasonIntegration() {}

  public static boolean canGrow(AgriCrop crop, boolean fertilized) {
    if (!SeasonRules.available() || !(crop.getLevel() instanceof ServerLevel level)) return true;
    return cropBlock(crop.getPlantId())
        .map(
            block ->
                SeasonRules.canGrow(
                    level, crop.getBlockPos(), block.defaultBlockState(), fertilized))
        .orElse(true);
  }

  public static Optional<Block> cropBlock(String plant) {
    var id = ResourceLocation.tryParse(BLOCK_ALIASES.getOrDefault(plant, plant));
    return id == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(id);
  }
}
