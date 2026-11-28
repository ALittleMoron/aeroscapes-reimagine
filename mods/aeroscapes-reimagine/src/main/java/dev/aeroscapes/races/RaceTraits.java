package dev.aeroscapes.races;

import dev.aeroscapes.magic.MagicTalents;
import dev.aeroscapes.magic.SpellKnowledge;
import dev.aeroscapes.progression.ProgressionBridge;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import virtuoel.pehkui.api.ScaleTypes;

public final class RaceTraits {
  private static final int PRACTICE_DIVISOR = 10;
  public static final int PRACTICE_AFFINITY_PERCENT = 20;

  private static final ThreadLocal<ClassPractice> CLASS_PRACTICE = new ThreadLocal<>();

  private RaceTraits() {}

  public static void withClassPractice(
      ServerPlayer player, String skill, boolean archery, boolean subclass, Runnable award) {
    withPractice(player, skill, archery, subclass ? 1 : 0, award);
  }

  public static void withBrewingPractice(
      ServerPlayer player, int learnedAffinities, Runnable award) {
    withPractice(player, "brewing", false, learnedAffinities, award);
  }

  private static void withPractice(
      ServerPlayer player, String skill, boolean archery, int learnedAffinities, Runnable award) {
    var prior = CLASS_PRACTICE.get();
    CLASS_PRACTICE.set(new ClassPractice(player, skill, archery, learnedAffinities));
    try {
      award.run();
    } finally {
      if (prior == null) CLASS_PRACTICE.remove();
      else CLASS_PRACTICE.set(prior);
    }
  }

  public static float width(Race race) {
    return switch (race) {
      case HUMAN -> 1.0F;
      case DWARF -> 1.08F;
      case GOBLIN -> 0.83F;
      case ELF -> 0.94F;
    };
  }

  public static float height(Race race) {
    return switch (race) {
      case HUMAN -> 1.0F;
      case DWARF -> 0.83F;
      case GOBLIN -> 0.65F;
      case ELF -> 1.06F;
    };
  }

  static void applyBody(ServerPlayer player, Race race) {
    // Width and height propagate to the model, eyes and hitbox without scaling reach or jump.
    ScaleTypes.WIDTH.getScaleData(player).setScale(width(race));
    ScaleTypes.HEIGHT.getScaleData(player).setScale(height(race));
    player.refreshDimensions();
  }

  public static int practiceBonusPercent(
      @Nullable Race race,
      @Nullable CharacterClass characterClass,
      @Nullable Profession profession,
      String skill) {
    return racePracticeModifier(race, skill)
        + classPracticeModifier(characterClass, skill)
        + professionPracticeModifier(profession, skill);
  }

  public static int racePracticeModifier(@Nullable Race race, String skill) {
    if (race == null) return 0;
    return switch (race) {
      case HUMAN -> 0;
      case DWARF -> "farming".equals(skill) ? -10 : 0;
      case GOBLIN -> "enchanting".equals(skill) ? -10 : 0;
      case ELF ->
          switch (skill) {
            case "archery", "magic" -> PRACTICE_AFFINITY_PERCENT;
            case "smithing" -> -10;
            default -> 0;
          };
    };
  }

  public static int classPracticeModifier(@Nullable CharacterClass characterClass, String skill) {
    if (characterClass == null) return 0;
    return switch (characterClass) {
      case WARRIOR ->
          switch (skill) {
            case ProgressionBridge.WARRIOR_PRACTICE -> PRACTICE_AFFINITY_PERCENT;
            case "magic" -> -20;
            case "archery" -> -10;
            default -> 0;
          };
      case RANGER ->
          switch (skill) {
            case "archery", ProgressionBridge.RANGER_PRACTICE -> PRACTICE_AFFINITY_PERCENT;
            case "magic" -> -20;
            case ProgressionBridge.WARRIOR_PRACTICE -> -10;
            default -> 0;
          };
      case MAGE ->
          switch (skill) {
            case "magic" -> PRACTICE_AFFINITY_PERCENT;
            case "archery", ProgressionBridge.WARRIOR_PRACTICE -> -20;
            default -> 0;
          };
    };
  }

  public static int professionPracticeModifier(@Nullable Profession profession, String skill) {
    return profession != null && profession.practiceSkill().equals(skill)
        ? PRACTICE_AFFINITY_PERCENT
        : 0;
  }

  public static long practiceAward(ServerPlayer player, String skill, long amount) {
    if (amount <= 0) return amount;
    var race = RaceIdentity.race(player);
    int percent =
        100
            + practiceBonusPercent(
                race, RaceIdentity.characterClass(player), RaceIdentity.profession(player), skill);
    var context = CLASS_PRACTICE.get();
    if (context != null && context.player() == player && context.skill().equals(skill)) {
      CLASS_PRACTICE.remove();
      if (context.archery() && race == Race.ELF) percent += PRACTICE_AFFINITY_PERCENT;
      percent += context.learnedAffinities() * PRACTICE_AFFINITY_PERCENT;
    }
    if (percent == 100) return amount;
    int tenths = percent / PRACTICE_DIVISOR;
    var data = RaceIdentity.data(player);
    String key = skill + "_tenths";
    String legacyKey = skill + "_fifths";
    int carry = data.contains(key) ? data.getInt(key) : data.getInt(legacyKey) * 2;
    long remainder = amount % PRACTICE_DIVISOR * tenths + carry;
    data.putInt(key, (int) (remainder % PRACTICE_DIVISOR));
    data.remove(legacyKey);
    long whole = amount / PRACTICE_DIVISOR;
    long extra = remainder / PRACTICE_DIVISOR;
    return whole > (Long.MAX_VALUE - extra) / tenths ? Long.MAX_VALUE : whole * tenths + extra;
  }

  public static boolean qualifiesMagicPractice(ServerPlayer player, String spellId) {
    var subclass = RaceIdentity.subclass(player);
    if (subclass != CharacterSubclass.ELEMENTALIST && subclass != CharacterSubclass.NECROMANCER
        || !ModList.get().isLoaded("irons_spellbooks")) return false;
    var route = MagicTalents.spell(spellId);
    if (route == null) return false;
    var spell = SpellKnowledge.spell(spellId);
    if (spell == SpellRegistry.none()) return false;
    String school = spell.getSchoolType().getId().getPath();
    return switch (subclass) {
      case ELEMENTALIST ->
          route.direction().equals("destruction")
              && (school.equals("fire") || school.equals("ice") || school.equals("lightning"));
      case NECROMANCER ->
          school.equals("blood")
              || route.id().startsWith("irons_spellbooks:summon_")
              || route.id().equals("irons_spellbooks:raise_dead");
      default -> false;
    };
  }

  private record ClassPractice(
      ServerPlayer player, String skill, boolean archery, int learnedAffinities) {}
}
