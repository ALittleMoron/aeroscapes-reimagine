package dev.aeroscapes.magic.client;

import dev.aeroscapes.equipment.combat.MartialTechnique;
import dev.aeroscapes.magic.AbilityNetwork;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.AnimalLure;
import dev.aeroscapes.races.ClassProgression;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Catalogue visibility and preparation eligibility are independent of current casting resources.
 */
public final class AbilityCatalogue {
  private AbilityCatalogue() {}

  public static List<AbilityNetwork.Entry> matching(
      List<AbilityNetwork.Entry> entries,
      boolean learnedOnly,
      String school,
      String query,
      Function<String, String> name) {
    String normalized = query.toLowerCase(Locale.ROOT).trim();
    return entries.stream()
        .filter(entry -> !learnedOnly || entry.known())
        .filter(entry -> school.isEmpty() || entry.school().equals(school))
        .filter(
            entry ->
                name.apply(entry.id()).toLowerCase(Locale.ROOT).contains(normalized)
                    || entry.id().toLowerCase(Locale.ROOT).contains(normalized))
        .sorted(Comparator.comparing(entry -> name.apply(entry.id())))
        .toList();
  }

  @Nullable
  public static String assignableTalent(
      ResourceLocation category,
      String node,
      boolean learned,
      Function<String, AbilityNetwork.Entry> entries) {
    if (!learned) return null;
    String id = "aeroscapes_reimagine:" + node;
    boolean martial =
        MartialTechnique.byId(id) != null
            && category.equals(ClassProgression.categoryForTalent(node));
    boolean farming =
        AnimalLure.ID.equals(id) && category.equals(ProfessionDiscipline.FARMING.category());
    if (!martial && !farming) return null;
    return assignmentReason(entries.apply(id)).isEmpty() ? id : null;
  }

  public static String assignmentReason(AbilityNetwork.Entry entry) {
    if (entry == null) return "waiting";
    if (entry.technique()) return entry.known() ? "" : "technique_unlearned";
    if (entry.farming()) return entry.known() ? "" : AnimalLure.UNLEARNED;
    if (entry.reason().equals("race")) return "race";
    if (entry.reason().equals("disabled")) return "disabled";
    if (entry.reason().equals("hex_missing")) return "hex_missing";
    if (entry.granted()) return "";
    if (entry.level() < 1) return "unlearned";
    if (entry.level() > entry.cap()) return "mastery";
    return entry.reason().equals("discovery") ? "discovery" : "";
  }
}
