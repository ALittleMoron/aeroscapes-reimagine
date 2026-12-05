package dev.aeroscapes.season;

import com.agricraft.agricraft.api.crop.AgriCrop;
import com.agricraft.agricraft.common.item.MagnifyingGlassItem;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.ProfessionProgression;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class AgriCraftSeasonIntegration {
  private static final String COMPARISON = "crop_comparison";
  private static final int COMPARISON_RANGE = 6;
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

  @SubscribeEvent
  public static void compareCrops(PlayerInteractEvent.RightClickBlock event) {
    if (!(event.getEntity() instanceof ServerPlayer player)
        || event.getHand() != InteractionHand.MAIN_HAND
        || !(event.getItemStack().getItem() instanceof MagnifyingGlassItem)
        || !player.isShiftKeyDown()
        || !ProfessionProgression.hasTalent(player, ProfessionDiscipline.FARMING, COMPARISON))
      return;
    ServerLevel level = player.serverLevel();
    BlockPos origin = event.getPos();
    if (!(level.getBlockEntity(origin) instanceof AgriCrop reference) || !reference.hasPlant())
      return;

    int referenceGrowth = reference.getGenome().getGrowth();
    int matches = 0;
    for (BlockPos pos :
        BlockPos.betweenClosed(
            origin.offset(-COMPARISON_RANGE, -2, -COMPARISON_RANGE),
            origin.offset(COMPARISON_RANGE, 2, COMPARISON_RANGE))) {
      if (level
              .getChunkSource()
              .hasChunk(
                  SectionPos.blockToSectionCoord(pos.getX()),
                  SectionPos.blockToSectionCoord(pos.getZ()))
          && level.getBlockEntity(pos) instanceof AgriCrop candidate
          && candidate.hasPlant()
          && candidate.getPlantId().equals(reference.getPlantId())
          && candidate.getGenome().getGrowth() > referenceGrowth) {
        matches++;
        level.sendParticles(
            player,
            ParticleTypes.HAPPY_VILLAGER,
            false,
            pos.getX() + 0.5,
            pos.getY() + 0.95,
            pos.getZ() + 0.5,
            8,
            0.10,
            0.11,
            0.10,
            0.025);
      }
    }
    player.displayClientMessage(
        Component.translatable(
            "aeroscapes_reimagine.farming.crop_comparison", referenceGrowth, matches),
        true);
  }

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
