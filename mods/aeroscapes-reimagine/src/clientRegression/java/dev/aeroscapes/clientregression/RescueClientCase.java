package dev.aeroscapes.clientregression;

import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Recent;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.client.QuestJournalScreen;
import dev.aeroscapes.quests.rescue.RescueCamps;
import dev.aeroscapes.quests.rescue.RescueResident;
import dev.aeroscapes.quests.rescue.client.RescueDialogueScreen;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

final class RescueClientCase {
  private static final String JOURNAL = "aeroscapes_reimagine.journal.";
  private static final String RESCUE = "aeroscapes_reimagine.rescue.";

  private RescueClientCase() {}

  static void add(ClientTest test) {
    test.fixture("rescue");
    test.openJournal();
    test.await(
        "Empty rescue journal before accepting",
        () ->
            entries(test, "shown").stream().noneMatch(RescueClientCase::rescueEntry)
                && Boolean.TRUE.equals(journalValue(test, "loaded")));
    test.step("Open recent history", () -> test.click(JOURNAL + "recent"));
    var state = new Witness();
    test.step(
        "Remember existing abandoned rescues", () -> state.abandoned = history(test, "abandoned"));
    leaveJournal(test);

    offer(test);
    accept(test);
    test.step("Close the active rescue conversation", () -> test.key(GLFW.GLFW_KEY_ESCAPE));
    test.openJournal();
    test.await(
        "Accepted rescue appears on All",
        () -> entries(test, "shown").stream().anyMatch(RescueClientCase::rescueEntry));
    test.step("Open Rescues filter", () -> test.click(JOURNAL + "rescues"));
    test.check(
        "Rescues filter shows correct objective and supplies",
        () ->
            entries(test, "shown").stream()
                .anyMatch(
                    entry ->
                        entry instanceof Active row
                            && row.key().source() == Source.RESCUES
                            && row.required() == RescueCamps.WATER_COUNT + RescueCamps.FOOD_COUNT
                            && row.location().isPresent()));
    test.step("Open abandonment confirmation", () -> test.click(JOURNAL + "abandon"));
    test.step("Keep quest", () -> test.click(JOURNAL + "keep"));
    test.check(
        "Keeping quest preserves acceptance",
        () -> entries(test, "shown").stream().anyMatch(RescueClientCase::rescueEntry));
    test.step("Open confirmation again", () -> test.click(JOURNAL + "abandon"));
    test.step("Confirm abandonment", () -> test.click(JOURNAL + "abandon"));
    test.await(
        "Server removed the active rescue",
        () -> entries(test, "shown").stream().noneMatch(RescueClientCase::rescueEntry));
    test.step("Open Rescues history", () -> test.click(JOURNAL + "recent"));
    test.await(
        "History gained exactly one abandoned rescue",
        () -> history(test, "abandoned") == state.abandoned + 1);
    leaveJournal(test);

    offer(test);
    accept(test);
    test.step(
        "Record inventory and close rescue conversation",
        () -> {
          state.emeralds = count(test, Items.EMERALD);
          state.bread = count(test, Items.BREAD);
          state.water = count(test, water());
          test.key(GLFW.GLFW_KEY_ESCAPE);
        });
    test.step(
        "Stage the required supplies",
        () -> {
          test.command(
              "give @s legendarysurvivaloverhaul:purified_water_bottle " + RescueCamps.WATER_COUNT);
          test.command("give @s minecraft:bread " + RescueCamps.FOOD_COUNT);
        });
    test.await(
        "Client received enough supplies",
        () ->
            count(test, water()) >= state.water + RescueCamps.WATER_COUNT
                && count(test, Items.BREAD) >= state.bread + RescueCamps.FOOD_COUNT);
    talk(test);
    test.await("Deliver supplies is available", () -> test.hasButton(RESCUE + "deliver"));
    test.step("Hand supplies to the resident", () -> test.click(RESCUE + "deliver"));
    test.await(
        "Completion gives three emeralds and consumes exact supplies",
        () ->
            count(test, Items.EMERALD) == state.emeralds + RescueCamps.REWARD_COUNT
                && count(test, Items.BREAD) == state.bread
                && count(test, water()) == state.water
                && test.hasButton("gui.done"));
    test.step("Close resolved conversation", () -> test.click("gui.done"));
    talk(test);
    test.await("A repeat visit shows resolved dialogue", () -> test.hasButton("gui.done"));
    test.check(
        "Repeat visit leaves the reward count unchanged",
        () -> count(test, Items.EMERALD) == state.emeralds + RescueCamps.REWARD_COUNT);
    test.step("Close the repeat conversation", () -> test.click("gui.done"));

    test.openJournal();
    test.await(
        "Journal data loaded after handing in supplies",
        () -> Boolean.TRUE.equals(journalValue(test, "loaded")));
    test.step("Open recent rescue history", () -> test.click(JOURNAL + "recent"));
    test.await(
        "Journal shows the completed and abandoned rescue results",
        () -> history(test, "completed") >= 1 && history(test, "abandoned") == state.abandoned + 1);
  }

  private static void offer(ClientTest test) {
    test.step(
        "Move to a natural rescue camp",
        () -> test.command("tp @s " + test.fixtureValue("rescue.stand")));
    talk(test);
    test.await(
        "Rescue offer is open",
        () -> test.screen(RescueDialogueScreen.class) && test.hasButton(RESCUE + "accept"));
  }

  private static void accept(ClientTest test) {
    test.step("Agree to help", () -> test.click(RESCUE + "accept"));
    test.await("Server acknowledged acceptance", () -> test.hasButton(RESCUE + "deliver"));
  }

  private static void talk(ClientTest test) {
    test.await(
        "Crosshair is on the stranded resident",
        () ->
            test.game.screen == null
                && test.game.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof RescueResident);
    test.step("Talk to the stranded resident", test::use);
  }

  private static void leaveJournal(ClientTest test) {
    test.step("Return to character sheet", () -> test.click("gui.back"));
    test.await(
        "Character sheet returns from the Journal", () -> test.hasButton(JOURNAL + "button"));
    test.step("Close character sheet", () -> test.key(GLFW.GLFW_KEY_ESCAPE));
    test.step("Close inventory", () -> test.key(GLFW.GLFW_KEY_ESCAPE));
    test.await("Back in the world", () -> test.game.screen == null);
  }

  static List<?> entries(ClientTest test, String field) {
    return (List<?>) journalValue(test, field);
  }

  private static Object journalValue(ClientTest test, String field) {
    ClientTest.require(test.screen(QuestJournalScreen.class), "Expected the Journal to be open");
    try {
      Field member = QuestJournalScreen.class.getDeclaredField(field);
      member.setAccessible(true);
      return member.get(test.game.screen);
    } catch (ReflectiveOperationException error) {
      throw new IllegalStateException("Cannot inspect the live Journal " + field, error);
    }
  }

  private static boolean rescueEntry(Object entry) {
    return entry instanceof Active row && row.key().source() == Source.RESCUES;
  }

  private static long history(ClientTest test, String result) {
    return entries(test, "shownHistory").stream()
        .filter(
            entry ->
                entry instanceof Recent row
                    && row.source() == Source.RESCUES
                    && ClientTest.translated(row.result(), JOURNAL + "result." + result))
        .count();
  }

  private static Item water() {
    return BuiltInRegistries.ITEM
        .getOptional(
            ResourceLocation.fromNamespaceAndPath(
                "legendarysurvivaloverhaul", "purified_water_bottle"))
        .orElseThrow();
  }

  private static int count(ClientTest test, Item item) {
    return test.game.player.getInventory().countItem(item);
  }

  private static final class Witness {
    long abandoned;
    int bread;
    int emeralds;
    int water;
  }
}
