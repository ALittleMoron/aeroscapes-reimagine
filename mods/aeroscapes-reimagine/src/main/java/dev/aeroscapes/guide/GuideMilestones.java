package dev.aeroscapes.guide;

import static java.util.Map.entry;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** The action that finishes an article is distinct from the action that opens it. */
public final class GuideMilestones {
  private static final String CHECKPOINT = "aeroscapes_reimagine:guide/checkpoints/";
  private static final Map<String, List<ResourceLocation>> COMPLETION =
      Map.ofEntries(
          entry("island/rock", checkpoints("rock")),
          entry("island/knap", checkpoints("knap")),
          entry("island/stone_pick", checkpoints("stone_pick")),
          entry("island/stone_axe", checkpoints("stone_axe", "stone_shovel", "stone_hoe")),
          entry("island/survival_talents", checkpoints("survival_talent")),
          entry("island/clean_water", checkpoints("clean_water")),
          entry("workshop/copper_ingots", checkpoints("copper_ingots")),
          entry("workshop/stone_anvil", checkpoints("stone_anvil")),
          entry("workshop/forge_copper", checkpoints("forge_copper")),
          entry("workshop/copper_pick", checkpoints("copper_pick")),
          entry("workshop/iron_ingots", checkpoints("iron_ingots")),
          entry("workshop/iron_talent", checkpoints("iron_talent")),
          entry("workshop/blast_furnace", checkpoints("heat_iron")),
          entry("workshop/forge_iron", checkpoints("forge_iron")),
          entry("workshop/iron_pick", checkpoints("iron_pick")),
          entry("workshop/bucket", checkpoints("bucket")),
          entry("workshop/wheel", checkpoints("wheel")),
          entry("workshop/press", checkpoints("press")),
          entry("workshop/saw", checkpoints("saw")),
          entry("workshop/mixer", checkpoints("mixer")),
          entry("workshop/portal", checkpoints("portal")),
          entry("workshop/blaze", checkpoints("blaze")),
          entry("workshop/brass_casing", checkpoints("brass_casing")),
          entry("workshop/alloy_furnace", checkpoints("alloy_furnace")),
          entry("workshop/refine_steel", checkpoints("refine_steel")),
          entry("workshop/steel_talent", checkpoints("steel_talent")),
          entry("workshop/steel_pick", checkpoints("steel_pick")),
          entry("workshop/diamond_template", checkpoints("diamond_template")),
          entry("workshop/diamond_pick", checkpoints("diamond_pick")),
          entry("workshop/enchant_library", checkpoints("enchant_library")),
          entry("flight/engine", checkpoints("engine")),
          entry("flight/throttle", checkpoints("throttle")),
          entry("flight/sails", checkpoints("sails")),
          entry("flight/helm", checkpoints("helm")),
          entry("flight/assembler", checkpoints("assembler")),
          entry("flight/throttle_place", checkpoints("throttle_place")),
          entry(
              "flight/propeller_run",
              List.of(ResourceLocation.parse("aeronautics:in_thrust_we_trust"))),
          entry("flight/helm_run", List.of(ResourceLocation.parse("simulated:unpowered_steering"))),
          entry("flight/release_hull", checkpoints("aboard")),
          entry("flight/wreck_search", checkpoints("wreck_found")),
          entry("flight/salvage_parts", checkpoints("salvage_parts")),
          entry("flight/refit", checkpoints("restored_hull")),
          entry("flight/preflight", checkpoints("preflight")),
          entry("flight/first_flight", checkpoints("first_flight")));

  private GuideMilestones() {}

  public static List<ResourceLocation> completionSignals(ResourceLocation article) {
    return COMPLETION.getOrDefault(article.getPath(), List.of());
  }

  private static List<ResourceLocation> checkpoints(String... names) {
    return java.util.Arrays.stream(names)
        .map(name -> ResourceLocation.parse(CHECKPOINT + name))
        .toList();
  }
}
