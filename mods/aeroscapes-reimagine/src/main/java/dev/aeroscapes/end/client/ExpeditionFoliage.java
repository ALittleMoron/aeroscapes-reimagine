package dev.aeroscapes.end.client;

import com.github.razorplay01.sway.api.SwayAPI;
import com.github.razorplay01.sway.api.behavior.BehaviorKey;
import com.github.razorplay01.sway.client.behavior.BuiltinBehaviors;
import com.github.razorplay01.sway.client.behavior.multiblock.GrowingVineMultiblockBehavior;
import com.github.razorplay01.sway.client.behavior.multiblock.HangingVineMultiblockBehavior;
import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class ExpeditionFoliage {
  private static final Logger LOGGER = LogUtils.getLogger();

  private ExpeditionFoliage() {}

  @SubscribeEvent
  public static void onClientSetup(FMLClientSetupEvent event) {
    if (ModList.get().isLoaded("sway") && ModList.get().isLoaded("mc2_interactivefoliage")) {
      event.enqueueWork(Registrations::registerExpeditionBlocks);
    }
  }

  // The event subscriber must be discoverable without the optional SWAY classes.
  private static final class Registrations {
    private static void registerExpeditionBlocks() {
      try {
        Consumer<Block> grass = block -> SwayAPI.register(block, 1.0F);
        var hanging =
            vineRegistration(
                HangingVineMultiblockBehavior::addBlock,
                BuiltinBehaviors.HANGING_VINE_MULTIBLOCK_KEY,
                BuiltinBehaviors.HANGING_VINE_DEFORMATION_KEY);
        var growing =
            vineRegistration(
                GrowingVineMultiblockBehavior::addBlock,
                BuiltinBehaviors.GROWING_VINE_MULTIBLOCK_KEY,
                BuiltinBehaviors.GROWING_VINE_DEFORMATION_KEY);
        registerAquaticPair("minecraft", "kelp_plant", "kelp");
        registerAquaticPair("hybrid_aquatic", "bull_kelp_plant", "bull_kelp");
        registerAquaticPair("hybrid_aquatic", "delesseria_plant", "delesseria");
        registerAquaticPair("hybrid_aquatic", "sargassum_plant", "sargassum");
        registerAquaticPair("natures_spirit", "lotus_stem", "lotus_flower");
        register(
            "spawn",
            grass,
            "broad_grass",
            "fall_dragon_reeds",
            "red_algae",
            "short_windswept_grass",
            "spring_dragon_reeds",
            "summer_dragon_reeds",
            "tall_windswept_grass",
            "trimmed_seagrass",
            "winter_dragon_reeds");
        register(
            "hybrid_aquatic",
            grass,
            "cattail",
            "dunegrass",
            "red_algae",
            "sea_lettuce",
            "short_red_algae",
            "tall_dunegrass",
            "tall_red_algae",
            "tall_sea_lettuce");
        register(
            "natures_spirit",
            grass,
            "anemone",
            "beach_grass",
            "begonia",
            "black_iris",
            "bleeding_heart",
            "blue_bulbs",
            "blue_iris",
            "bluebell",
            "carnation",
            "cattail",
            "dwarf_blossoms",
            "flaxen_fern",
            "foxglove",
            "frigid_grass",
            "gardenia",
            "green_bearberries",
            "green_bitter_sprouts",
            "hibiscus",
            "large_flaxen_fern",
            "large_lush_fern",
            "lavender",
            "lush_fern",
            "marigold",
            "melic_grass",
            "oat_grass",
            "purple_bearberries",
            "purple_bitter_sprouts",
            "purple_heather",
            "purple_wildflower",
            "red_bearberries",
            "red_bitter_sprouts",
            "red_heather",
            "ruby_blossoms",
            "scorched_grass",
            "sedge_grass",
            "silverbush",
            "snapdragon",
            "tall_beach_grass",
            "tall_frigid_grass",
            "tall_melic_grass",
            "tall_oat_grass",
            "tall_scorched_grass",
            "tall_sedge_grass",
            "tiger_lily",
            "white_heather",
            "yellow_wildflower");
        register(
            "natures_spirit",
            hanging,
            "blue_wisteria_vines",
            "blue_wisteria_vines_plant",
            "pink_wisteria_vines",
            "pink_wisteria_vines_plant",
            "purple_wisteria_vines",
            "purple_wisteria_vines_plant",
            "white_wisteria_vines",
            "white_wisteria_vines_plant",
            "willow_vines",
            "willow_vines_plant");
        register("wetland_whimsy", grass, "cordgrass");
        register(
            "betternether",
            grass,
            "black_bush",
            "bone_grass",
            "feather_fern",
            "gloomgrass",
            "ink_bush",
            "jungle_plant",
            "magma_flower",
            "nether_grass",
            "pale_gloomgrass",
            "sepia_bone_grass",
            "soul_grass",
            "swamp_grass");
        register(
            "betternether",
            hanging,
            "anchor_tree_vine",
            "black_vine",
            "blooming_vine",
            "eye_vine",
            "gloomsculk_vine",
            "gloomwisp_vine",
            "golden_lumabus_vine",
            "golden_vine",
            "lumabus_vine",
            "whispering_gourd_vine");
        register("betternether", growing, "nether_reed_stem");
        register(
            "luminous_nether",
            grass,
            "ash_grass",
            "golden_fungi",
            "golden_mushroom",
            "golden_sprouts",
            "tall_ash_grass",
            "tall_golden_mushrooms");
        register("luminous_nether", hanging, "ash_vines", "driprot_vine");
        register(
            "betterend",
            grass,
            "aeridium",
            "amber_grass",
            "blooming_cooksonia",
            "bushy_grass",
            "cave_grass",
            "charnia_cyan",
            "charnia_green",
            "charnia_light_blue",
            "charnia_orange",
            "charnia_purple",
            "charnia_red",
            "chorus_grass",
            "clawfern",
            "creeping_moss",
            "crystal_grass",
            "end_lotus_flower",
            "fracturn",
            "globulagus",
            "inflexia",
            "jungle_grass",
            "lamellarium",
            "lutebus",
            "needlegrass",
            "orango",
            "salteago",
            "shadow_plant",
            "twisted_umbrella_moss",
            "umbrella_moss",
            "vaiolush_fern");
        register(
            "betterend",
            SwayPlantPairs::registerTallMoss,
            "twisted_umbrella_moss_tall",
            "umbrella_moss_tall");
        register("betterend", SwayPlantPairs::registerEndLily, "end_lily");
        register(
            "betterend",
            hanging,
            "blue_vine",
            "bulb_vine",
            "dense_vine",
            "filalux",
            "ivis_vine",
            "jungle_vine",
            "magnula",
            "rubinea",
            "tenanea_flowers");
        register("betterend", growing, "twisted_vine");
      } catch (LinkageError exception) {
        LOGGER.error("Could not register Aeroscapes expedition plants with SWAY", exception);
      }
    }

    private static Consumer<Block> vineRegistration(
        Consumer<Block> addBlock, BehaviorKey multiblock, BehaviorKey deformation) {
      var keys =
          List.of(
              BuiltinBehaviors.ENTITY_COLLISION_KEY,
              BuiltinBehaviors.PROXIMITY_FORCE_KEY,
              multiblock,
              deformation,
              BuiltinBehaviors.VINE_CLIMB_TENSION_KEY,
              BuiltinBehaviors.multiplierKey(1.0F));
      return block -> {
        addBlock.accept(block);
        SwayAPI.setBlockPipeline(block, keys);
      };
    }

    private static void registerAquaticPair(String namespace, String stem, String tip) {
      if (!ModList.get().isLoaded(namespace)) return;
      var stemBlock = findBlock(namespace, stem);
      var tipBlock = findBlock(namespace, tip);
      if (stemBlock != null && tipBlock != null) {
        SwayPlantPairs.registerAquaticPair(stemBlock, tipBlock);
      }
    }

    private static void register(String namespace, Consumer<Block> registration, String... plants) {
      if (!ModList.get().isLoaded(namespace)) return;
      for (String plant : plants) {
        var block = findBlock(namespace, plant);
        if (block != null && !SwayAPI.isInteractive(block)) {
          registration.accept(block);
        }
      }
    }

    private static Block findBlock(String namespace, String path) {
      var id = ResourceLocation.fromNamespaceAndPath(namespace, path);
      var block = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
      if (block == null) LOGGER.warn("Unknown expedition foliage block {}", id);
      return block;
    }
  }
}
