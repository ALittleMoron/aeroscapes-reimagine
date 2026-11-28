package dev.aeroscapes.progression;

import dev.aeroscapes.equipment.combat.MartialTechnique;
import dev.aeroscapes.magic.AbilityNetwork;
import dev.aeroscapes.magic.client.AbilityCatalogue;
import dev.aeroscapes.races.AnimalLure;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

final class RpgMenuNavigationTest {
  private RpgMenuNavigationTest() {}

  static void verify() {
    var ranger = ResourceLocation.parse(ProgressionBridge.RANGER_CATEGORY);
    var warrior = ResourceLocation.parse(ProgressionBridge.COMBAT_CATEGORY);
    var farming = ProfessionDiscipline.FARMING.category();
    var triple = MartialTechnique.TRIPLE_SHOT;
    var available =
        new AbilityNetwork.Entry(
            triple.id(), MartialTechnique.GROUP, 1, 1, 1, false, "cooldown", 8, 0);
    var unavailable =
        new AbilityNetwork.Entry(
            triple.id(), MartialTechnique.GROUP, 0, 1, 1, false, "technique_unlearned", 0, 0);
    var lure =
        new AbilityNetwork.Entry(
            AnimalLure.ID, AnimalLure.GROUP, 0, 0, 0, false, AnimalLure.FOLLOWING, 0, 0);
    var catalogue = Map.of(triple.id(), available, AnimalLure.ID, lure);
    require(
        triple
            .id()
            .equals(AbilityCatalogue.assignableTalent(ranger, "triple_shot", true, catalogue::get)),
        "The learned Ranger technique can be prepared during a cooldown");
    require(
        AbilityCatalogue.assignableTalent(ranger, "triple_shot", false, catalogue::get) == null,
        "An unlearned talent does not open assignment");
    require(
        AbilityCatalogue.assignableTalent(ranger, "triple_shot", true, id -> unavailable) == null,
        "The editor respects the server catalogue when a talent becomes unavailable");
    require(
        AbilityCatalogue.assignableTalent(warrior, "triple_shot", true, catalogue::get) == null,
        "A similarly named node in another bank does not expose the Ranger technique");
    require(
        AbilityCatalogue.assignableTalent(ranger, "steady_aim", true, catalogue::get) == null,
        "A learned passive has no prepared action");
    require(
        AnimalLure.ID.equals(
            AbilityCatalogue.assignableTalent(farming, "animal_lure", true, catalogue::get)),
        "The learned Farming activation can also be prepared");
  }

  private static void require(boolean condition, String reason) {
    if (!condition) throw new AssertionError(reason);
  }
}
