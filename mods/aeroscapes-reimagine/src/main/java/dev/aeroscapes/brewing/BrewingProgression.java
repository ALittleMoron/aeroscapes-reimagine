package dev.aeroscapes.brewing;

import dev.aeroscapes.equipment.combat.Poisoner;
import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.ClassProgression;
import dev.aeroscapes.races.ProfessionProgression;
import dev.aeroscapes.races.RaceTraits;
import harmonised.pmmo.api.APIUtils;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.fml.ModList;

public final class BrewingProgression {
  public static final ProfessionDiscipline DISCIPLINE = ProfessionDiscipline.BREWING;
  private static final int PRACTICE_PER_BATCH = 120;

  private BrewingProgression() {}

  public static boolean canBrew(@Nullable ServerPlayer actor, int requiredMastery) {
    return requiredMastery == 0
        || actor != null
            && (actor.hasInfiniteMaterials()
                || ProfessionProgression.hasTalent(
                    actor, DISCIPLINE, "brewing_mastery_" + requiredMastery));
  }

  public static boolean canBrew(@Nullable ServerPlayer actor, ItemStack output) {
    return Poisoner.isLongSplash(
            output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY))
        ? Poisoner.canBrewLongSplash(actor)
        : canBrew(actor, BrewingRecipes.mastery(output));
  }

  public static Component requirement(ItemStack output) {
    if (Poisoner.isLongSplash(
        output.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY))) {
      return Component.translatable("aeroscapes_reimagine.poisoner.splash_required");
    }
    return Component.translatable(
        "aeroscapes_reimagine.brewing.mastery_required", BrewingRecipes.mastery(output));
  }

  public static void award(ServerPlayer actor) {
    if (!PracticeActions.personal(actor) || !ModList.get().isLoaded("pmmo")) return;
    int learnedAffinities =
        ProfessionProgression.hasTalent(actor, DISCIPLINE, "brewing_manual_practice") ? 1 : 0;
    if (ClassProgression.hasTalent(actor, "poisoner_brewing_affinity")) learnedAffinities++;
    RaceTraits.withBrewingPractice(
        actor,
        learnedAffinities,
        () -> APIUtils.addXp(DISCIPLINE.skill(), actor, PRACTICE_PER_BATCH));
  }
}
