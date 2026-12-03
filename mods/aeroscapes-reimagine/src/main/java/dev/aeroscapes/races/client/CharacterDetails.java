package dev.aeroscapes.races.client;

import static dev.aeroscapes.races.client.RaceVisuals.text;

import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.progression.ProgressionBridge;
import dev.aeroscapes.races.CharacterClass;
import dev.aeroscapes.races.CharacterSubclass;
import dev.aeroscapes.races.ClassProgression;
import dev.aeroscapes.races.ClassTraits;
import dev.aeroscapes.races.Profession;
import dev.aeroscapes.races.Race;
import dev.aeroscapes.races.RaceTraits;
import harmonised.pmmo.setup.datagen.LangProvider;
import java.text.NumberFormat;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class CharacterDetails {
  private CharacterDetails() {}

  static MutableComponent className(CharacterClass characterClass) {
    return text("class." + characterClass.id() + ".name");
  }

  static MutableComponent classBenefits(CharacterClass characterClass) {
    return text("class." + characterClass.id() + ".benefits");
  }

  static MutableComponent subclassName(CharacterSubclass subclass) {
    return RaceVisuals.text("subclass." + subclass.id() + ".name");
  }

  static MutableComponent subclassProfile(CharacterSubclass subclass) {
    var details = subclassName(subclass).append("\n").append(subclassSummary(subclass));
    if (!subclass.isSpellStarter())
      details
          .append("\n")
          .append(
              Component.translatable(
                  "aeroscapes_reimagine.technique." + subclass.starter() + ".description"));
    return details;
  }

  static MutableComponent subclassSummary(CharacterSubclass subclass) {
    boolean spell = subclass.isSpellStarter();
    var starter =
        Component.translatable(
            spell
                ? "spell." + subclass.starter().replace(':', '.')
                : "aeroscapes_reimagine.technique." + subclass.starter() + ".name");
    String key = "subclass." + subclass.id() + ".";
    return text(spell ? "subclass_spell" : "subclass_starter", starter)
        .append("\n")
        .append(text(key + "conditions"))
        .append("\n")
        .append(text(key + "practice"));
  }

  static MutableComponent professionName(Profession profession) {
    return text("profession." + profession.id() + ".name");
  }

  static MutableComponent identity(
      Race race, CharacterClass characterClass, Profession profession) {
    return text(
        "sheet", text(race.id() + ".name"), className(characterClass), professionName(profession));
  }

  static MutableComponent professionTalent(String starter, String field) {
    String tree = ProfessionDiscipline.byLegacyNode(starter).orElseThrow().skill();
    return Component.translatable(
        "puffish_skills.aeroscapes_reimagine." + tree + "." + starter + "." + field);
  }

  static MutableComponent talent(String starter, String field) {
    if (CharacterClass.MAGE.starters().contains(starter))
      return Component.translatable(
          "puffish_skills.aeroscapes_reimagine.magic.magic_mastery_1." + field);
    return (field.equals("title")
            ? ClassProgression.talentTitle(starter)
            : ClassProgression.talentDescription(starter))
        .copy();
  }

  static MutableComponent race(Race race, int style, boolean expanded) {
    String key = race.id() + ".";
    var details = text("identity", text(key + "name"), text(key + "style." + style));
    section(details, text("racial_benefits"), ChatFormatting.GREEN, text(key + "benefits"));
    section(details, text("racial_drawbacks"), ChatFormatting.GOLD, text(key + "drawbacks"));
    if (expanded) {
      section(details, text("body"), ChatFormatting.AQUA, text(key + "body"));
      details.append("\n").append(text("racial_limits"));
    }
    return details;
  }

  record RacialAttributes(int hearts, int stamina, int walkPercent) {
    static RacialAttributes of(Race race) {
      return switch (race) {
        case HUMAN -> new RacialAttributes(10, 1000, 100);
        case DWARF -> new RacialAttributes(12, 1100, 95);
        case GOBLIN -> new RacialAttributes(8, 850, 100);
        case ELF -> new RacialAttributes(9, 900, 106);
      };
    }
  }

  static MutableComponent racePreview(
      Race race, int style, boolean expanded, NumberFormat numbers) {
    var stats = RacialAttributes.of(race);
    return Component.empty()
        .append(text("racial_stats").withStyle(ChatFormatting.AQUA))
        .append("\n")
        .append(
            text(
                "racial_values",
                stats.hearts(),
                numbers.format(stats.stamina()),
                stats.walkPercent()))
        .append("\n\n")
        .append(race(race, style, expanded));
  }

  static MutableComponent source(String kind, Component name) {
    return text("review_source_name", text("review_source." + kind), name);
  }

  record StartingAttributes(
      int hearts, int stamina, int walkPercent, int armor, int mana, double blockReach) {
    static StartingAttributes of(
        Race race, CharacterClass characterClass, String professionStarter) {
      int armor = characterClass == CharacterClass.WARRIOR ? ClassTraits.WARRIOR_ARMOR : 0;
      int mana = 100 + (characterClass == CharacterClass.MAGE ? ClassTraits.MAGE_MANA : 0);
      double reach = 4.5 + (professionStarter.equals("long_reach") ? 1 : 0);
      var racial = RacialAttributes.of(race);
      return new StartingAttributes(
          racial.hearts(), racial.stamina(), racial.walkPercent(), armor, mana, reach);
    }
  }

  static MutableComponent attributes(
      Race race,
      CharacterClass characterClass,
      String professionStarter,
      boolean expanded,
      NumberFormat numbers) {
    var stats = StartingAttributes.of(race, characterClass, professionStarter);
    var result = text("starting_stats").withStyle(ChatFormatting.AQUA);
    var paragraph =
        Component.empty()
            .append(result)
            .append("\n")
            .append(text("reserves", stats.hearts(), stats.stamina(), stats.mana()))
            .append("\n")
            .append(
                text(
                    "movement",
                    stats.armor(),
                    stats.walkPercent(),
                    numbers.format(stats.blockReach())));
    if (expanded) paragraph.append("\n").append(text("stat_sources"));
    return paragraph;
  }

  static MutableComponent classProfile(
      CharacterClass characterClass, String starter, boolean expanded) {
    String key = "class." + characterClass.id() + ".";
    var details = className(characterClass).append("\n").append(text(key + "description"));
    section(
        details,
        text("class_benefits"),
        ChatFormatting.GREEN,
        classBenefits(characterClass).append("\n").append(classRates(characterClass, true)));
    section(
        details, text("class_drawbacks"), ChatFormatting.GOLD, classRates(characterClass, false));
    section(
        details,
        text("starter", talent(starter, "title")),
        ChatFormatting.AQUA,
        classStarterDescription(characterClass, starter));
    if (expanded) {
      if (characterClass == CharacterClass.RANGER)
        details.append("\n").append(text("light_weapons"));
      details.append("\n").append(text("talent_access"));
    }
    return details;
  }

  static Component classStarterDescription(CharacterClass characterClass, String starter) {
    return characterClass == CharacterClass.MAGE
        ? text("mage_start")
        : talent(starter, "description");
  }

  private static Component classRates(CharacterClass characterClass, boolean benefits) {
    var details = Component.empty();
    for (String skill :
        List.of(
            ProgressionBridge.WARRIOR_PRACTICE,
            ProgressionBridge.RANGER_PRACTICE,
            "archery",
            "magic")) {
      int modifier = RaceTraits.classPracticeModifier(characterClass, skill);
      if (modifier == 0 || (modifier > 0) != benefits) continue;
      if (!details.getSiblings().isEmpty()) details.append(" · ");
      details.append(
          text("rate_source", LangProvider.skill(skill), benefits ? "+" + modifier : modifier));
    }
    return details;
  }

  static MutableComponent professionProfile(
      Profession profession, String starter, boolean expanded) {
    var details =
        professionName(profession)
            .append("\n")
            .append(text("profession." + profession.id() + ".description"));
    details
        .append("\n")
        .append(
            text(
                "profession_practice",
                Component.translatable("pmmo." + profession.practiceSkill()),
                RaceTraits.PRACTICE_AFFINITY_PERCENT));
    section(
        details,
        text("profession_starter", professionTalent(starter, "title")),
        ChatFormatting.AQUA,
        professionTalent(starter, "description"));
    var kit = Component.empty();
    for (var stack : profession.kit()) {
      if (!kit.getSiblings().isEmpty()) kit.append(", ");
      kit.append(text("kit_stack", stack.getHoverName(), stack.getCount()));
    }
    section(details, text("profession_kit"), ChatFormatting.GREEN, kit);
    details.append("\n").append(text("profession_drawbacks"));
    if (expanded) details.append("\n").append(text("profession_access"));
    return details;
  }

  static MutableComponent practice(
      Race race, CharacterClass characterClass, Profession profession, boolean expanded) {
    var values =
        text(
            "practice_values",
            100 + RaceTraits.practiceBonusPercent(race, characterClass, profession, "combat"),
            100 + RaceTraits.practiceBonusPercent(race, characterClass, profession, "archery"),
            100 + RaceTraits.practiceBonusPercent(race, characterClass, profession, "magic"));
    var result = text("combined_practice").withStyle(ChatFormatting.AQUA);
    var paragraph =
        Component.empty()
            .append(result)
            .append("\n")
            .append(values)
            .append("\n")
            .append(
                text(
                    "trade_practice",
                    Component.translatable("pmmo." + profession.practiceSkill()),
                    100
                        + RaceTraits.practiceBonusPercent(
                            race, characterClass, profession, profession.practiceSkill())));
    if (expanded) paragraph.append("\n").append(text("practice_help"));
    return paragraph;
  }

  private static void section(
      MutableComponent doc, MutableComponent title, ChatFormatting color, Component body) {
    doc.append("\n\n").append(title.withStyle(color)).append("\n").append(body);
  }
}
