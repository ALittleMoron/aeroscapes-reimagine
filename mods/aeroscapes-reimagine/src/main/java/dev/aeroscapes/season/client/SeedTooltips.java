package dev.aeroscapes.season.client;

import com.agricraft.agricraft.api.AgriApi;
import com.agricraft.agricraft.api.genetic.AgriGenomeProviderItem;
import com.teamtea.eclipticseasons.common.core.crop.CropGrowthHandler;
import com.teamtea.eclipticseasons.config.ClientConfig;
import dev.aeroscapes.season.AgriCraftSeasonIntegration;
import dev.aeroscapes.season.SeasonRules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class SeedTooltips {
  private SeedTooltips() {}

  @SubscribeEvent
  public static void describe(ItemTooltipEvent event) {
    if (!ModList.get().isLoaded("agricraft")) return;
    var level = event.getContext().level();
    if (level == null) return;
    var stack = event.getItemStack();
    if (stack.getItem() instanceof AgriGenomeProviderItem seed) {
      if (SeasonRules.available() && ClientConfig.GUI.agriculturalInformation.getAsBoolean()) {
        seed.getGenome(stack)
            .flatMap(
                genome -> AgriCraftSeasonIntegration.cropBlock(genome.getSpeciesGene().getTrait()))
            .ifPresent(
                block ->
                    event
                        .getToolTip()
                        .addAll(CropGrowthHandler.appendInfo(level, block.defaultBlockState())));
      }
    } else if (stack.getItem() instanceof BlockItem
        && AgriApi.getPlantRegistry(level.registryAccess()).stream()
            .flatMap(registry -> registry.stream())
            .anyMatch(plant -> plant.isSeedItem(stack))) {
      event
          .getToolTip()
          .add(
              Component.translatable("aeroscapes_reimagine.agriculture.seed_analyzer")
                  .withStyle(ChatFormatting.GRAY));
    }
  }
}
