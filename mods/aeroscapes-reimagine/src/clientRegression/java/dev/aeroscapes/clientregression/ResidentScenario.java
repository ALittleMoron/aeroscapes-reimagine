package dev.aeroscapes.clientregression;

import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Recent;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.client.QuestJournalScreen;
import dev.otectus.mcaquests.client.ClientQuestData;
import dev.otectus.mcaquests.client.QuestMenuScreen;
import dev.otectus.mcaquests.network.QuestCard;
import dev.otectus.mcaquests.network.QuestMenuDataS2CPacket;
import dev.otectus.mcaquests.quest.QuestLogEntry;
import dev.otectus.mcaquests.quest.QuestMenuStatus;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

final class ResidentScenario {
  private static final ResourceLocation FISH =
      ResourceLocation.parse("aeroscapes_reimagine:fisherman_raw_fish");
  private static final String TITLE = "aeroscapes_reimagine.resident.fisherman_raw_fish.title";
  private static final String PREFIX = "aeroscapes_reimagine.journal.";
  private static final String QUESTS = "gui.button.mcaquests.quests";
  private static final String ACCEPT = "mcaquests.button.accept";
  private static final String DECLINE = "mcaquests.button.decline";
  private static final String COMPLETE = "mcaquests.button.complete";
  private static final String BACK = "gui.back";
  private static final String INTERACT_SCREEN = "net.conczin.mca.client.gui.InteractScreen";
  private static final Field MENU = field(QuestMenuScreen.class, "data");
  private static final Field SHOWN = field(QuestJournalScreen.class, "shown");
  private static final Field HISTORY = field(QuestJournalScreen.class, "shownHistory");

  private ResidentScenario() {}

  static void add(ClientTest test) {
    test.fixture("residents");
    var state = new State();
    test.step(
        "load the fixture village and supply two raw cod plus one cooked cod",
        () -> {
          state.issuer = UUID.fromString(test.fixtureValue("residentUuid"));
          var coordinates = test.fixtureValue("residentStand").split(" +");
          state.stand =
              new Vec3(
                  Double.parseDouble(coordinates[0]),
                  Double.parseDouble(coordinates[1]),
                  Double.parseDouble(coordinates[2]));
          test.command("gamemode survival");
          test.command("clear @s minecraft:cod");
          test.command("clear @s minecraft:cooked_cod");
          test.command("clear @s minecraft:emerald");
          test.command("give @s minecraft:cod 2");
          test.command("give @s minecraft:cooked_cod 1");
          test.command("item replace entity @s hotbar.8 with minecraft:air");
          test.key(GLFW.GLFW_KEY_9);
          test.command("tp @s " + test.fixtureValue("playerStand"));
        });
    test.await(
        "wait for the genuine MCA resident and survival inventory",
        300,
        () ->
            entity(test, state.issuer) != null
                && count(test, Items.COD) == 2
                && count(test, Items.COOKED_COD) == 1);
    test.step(
        "hold the fixture resident at the reachable spot inside the village",
        () -> {
          test.command("fill " + test.fixtureValue("residentApproach") + " minecraft:air");
          test.command(
              "attribute " + state.issuer + " minecraft:generic.movement_speed base set 0");
          test.command("tp " + state.issuer + " " + test.fixtureValue("residentStand"));
        });
    test.await("native resident comes in reach", 45, () -> aimAtResident(test, state));
    openNativeMenu(test, state);
    test.await(
        "the native menu draws the actual raw cod offer", 180, () -> findFishOffer(test, state));
    test.check(
        "the native offer identifies raw cod as the objective",
        () -> {
          var card = fishCard(test);
          return card != null
              && card.objectives().size() == 1
              && card.objectives().getFirst().required() == 3
              && card.objectives().getFirst().icon().is(Items.COD);
        });
    test.await(
        "scroll the raw cod offer's Accept button into view",
        120,
        () -> revealCardButton(test, QuestMenuStatus.OFFER, ACCEPT));
    test.step(
        "accept the raw cod errand through its native UI button",
        () -> clickCardButton(test, QuestMenuStatus.OFFER, ACCEPT));
    test.await(
        "native response shows two raw cod out of three and cannot turn in",
        140,
        () -> {
          var card = fishCard(test);
          return correctCard(test, state.issuer, QuestMenuStatus.IN_PROGRESS)
              && card.objectives().getFirst().current() == 2
              && card.objectives().getFirst().required() == 3
              && nativeQuest() != null;
        });
    test.step("close the accepted native quest menu", () -> test.key(GLFW.GLFW_KEY_ESCAPE));
    test.await("close the resident menu", () -> test.game.screen == null);
    test.openJournal();
    test.step("filter the character journal to Residents", () -> test.click(PREFIX + "residents"));
    test.await(
        "the Residents journal draws the accepted quest at two out of three",
        140,
        () -> {
          var row = journalRow(test);
          return row != null
              && row.key().source() == Source.RESIDENTS
              && row.current() == 2
              && row.required() == 3;
        });
    test.step("select the fish errand in the journal", () -> test.click(TITLE));
    test.step("close the journal with Back", () -> test.click(BACK));
    test.await(
        "journal Back returns to the character sheet", () -> characterSheet(test.game.screen));
    test.await("close the character sheet and inventory", 90, () -> closeToWorld(test));
    test.step(
        "add the third raw cod to the connected survival player",
        () -> test.command("give @s minecraft:cod 1"));
    test.await(
        "the inventory and resident are ready for native turn-in",
        120,
        () -> count(test, Items.COD) == 3 && aimAtResident(test, state));
    openNativeMenu(test, state);
    test.await(
        "native quest card becomes ready at 3/3",
        140,
        () -> {
          var card = fishCard(test);
          return correctCard(test, state.issuer, QuestMenuStatus.READY)
              && card.objectives().getFirst().current() == 3;
        });
    test.await(
        "scroll the fish card's native Complete button into view",
        120,
        () -> revealCardButton(test, QuestMenuStatus.READY, COMPLETE));
    test.step(
        "turn in the raw cod through the native quest card",
        () -> clickCardButton(test, QuestMenuStatus.READY, COMPLETE));
    test.await(
        "the correct items and single payout arrive from the server",
        140,
        () ->
            count(test, Items.COD) == 0
                && count(test, Items.COOKED_COD) == 1
                && count(test, Items.EMERALD) == 1
                && nativeQuest() == null
                && !correctCard(test, state.issuer, QuestMenuStatus.READY));
    test.await("close the completed resident menu", 90, () -> closeToWorld(test));
    test.openJournal();
    test.step(
        "open recent history under Residents",
        () -> {
          test.click(PREFIX + "residents");
          test.click(PREFIX + "recent");
        });
    test.await(
        "the client displays a completed Residents history entry",
        140,
        () ->
            historyRows(test).stream()
                .anyMatch(
                    entry ->
                        entry.source() == Source.RESIDENTS
                            && translated(entry.title(), TITLE)
                            && entry.completed()));
  }

  private static void openNativeMenu(ClientTest test, State state) {
    test.step(
        "interact with the live MCA resident",
        () -> {
          ClientTest.require(
              aimAtResident(test, state), "The resident left the crosshair before use");
          test.use();
        });
    test.await(
        "native MCA interaction retains Interact, Talk and Quests",
        35,
        () ->
            test.screen(INTERACT_SCREEN)
                && test.hasButton("gui.button.interact")
                && test.hasButton("gui.button.talk")
                && test.hasButton(QUESTS));
    test.step("open the resident's MCA Quests menu", () -> test.click(QUESTS));
    test.await(
        "server response opens the native QuestMenuScreen",
        140,
        () -> test.screen(QuestMenuScreen.class));
  }

  private static boolean aimAtResident(ClientTest test, State state) {
    Entity target = entity(test, state.issuer);
    if (target == null
        || test.game.player.distanceToSqr(target) > 8
        || target.position().distanceTo(state.stand) > 0.2
        || !test.game.player.hasLineOfSight(target)) return false;
    if (test.game.hitResult instanceof EntityHitResult hit
        && hit.getEntity().getUUID().equals(state.issuer)) return true;
    test.game.player.lookAt(
        EntityAnchorArgument.Anchor.EYES,
        new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.72, target.getZ()));
    return false;
  }

  private static Entity entity(ClientTest test, UUID id) {
    if (test.game.level == null || test.game.player == null) return null;
    return test
        .game
        .level
        .getEntities(
            test.game.player,
            test.game.player.getBoundingBox().inflate(16),
            entity -> entity.getUUID().equals(id))
        .stream()
        .findFirst()
        .orElse(null);
  }

  private static boolean closeToWorld(ClientTest test) {
    if (test.game.screen == null) return true;
    if (characterSheet(test.game.screen)
        || test.game.screen instanceof InventoryScreen
        || test.game.screen instanceof QuestMenuScreen
        || test.screen(INTERACT_SCREEN)) {
      test.key(GLFW.GLFW_KEY_ESCAPE);
    }
    return false;
  }

  private static boolean characterSheet(Screen screen) {
    return screen != null
        && screen.getClass().getName().equals("dev.aeroscapes.races.client.RaceScreen");
  }

  private static int count(ClientTest test, net.minecraft.world.item.Item item) {
    return test.game.player == null ? 0 : test.game.player.getInventory().countItem(item);
  }

  private static QuestLogEntry nativeQuest() {
    return ClientQuestData.active().stream()
        .filter(entry -> entry.questId().equals(FISH))
        .findFirst()
        .orElse(null);
  }

  private static QuestMenuDataS2CPacket menu(ClientTest test) {
    return test.game.screen instanceof QuestMenuScreen screen
        ? (QuestMenuDataS2CPacket) read(MENU, screen)
        : null;
  }

  private static QuestCard fishCard(ClientTest test) {
    var data = menu(test);
    return data == null
        ? null
        : data.cards().stream()
            .filter(card -> card.questId().equals(FISH))
            .findFirst()
            .orElse(null);
  }

  private static boolean correctCard(ClientTest test, UUID issuer, QuestMenuStatus state) {
    var data = menu(test);
    var card = fishCard(test);
    return data != null
        && data.villagerUuid().equals(issuer)
        && card != null
        && card.state() == state;
  }

  private static boolean findFishOffer(ClientTest test, State state) {
    if (correctCard(test, state.issuer, QuestMenuStatus.OFFER)) return true;
    var menu = menu(test);
    if (menu == null || menu == state.lastDecline || !menu.villagerUuid().equals(state.issuer))
      return false;
    for (var card : menu.cards()) {
      if (card.state() != QuestMenuStatus.OFFER || state.declined.contains(card.questId()))
        continue;
      var button = cardButton(test, card.questId(), QuestMenuStatus.OFFER, DECLINE);
      if (!revealButton(test, button)) return false;
      clickButton(test, button, DECLINE);
      state.declined.add(card.questId());
      state.lastDecline = menu;
      return false;
    }
    return false;
  }

  private static AbstractWidget cardButton(
      ClientTest test, ResourceLocation questId, QuestMenuStatus state, String key) {
    var menu = menu(test);
    if (menu == null) return null;
    int occurrence = 0;
    for (QuestCard card : menu.cards()) {
      if (card.state() != state) continue;
      if (card.questId().equals(questId)) {
        return test.game.screen.children().stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(widget -> translated(widget.getMessage(), key))
            .skip(occurrence)
            .findFirst()
            .orElse(null);
      }
      occurrence++;
    }
    return null;
  }

  private static boolean revealCardButton(ClientTest test, QuestMenuStatus state, String key) {
    return revealButton(test, cardButton(test, FISH, state, key));
  }

  private static boolean revealButton(ClientTest test, AbstractWidget button) {
    if (button == null || !button.active) return false;
    if (button.visible) return true;
    Screen screen = test.game.screen;
    screen.mouseScrolled(
        screen.width / 2.0, screen.height / 2.0, 0, button.getY() < screen.height / 2 ? 1 : -1);
    return false;
  }

  private static void clickCardButton(ClientTest test, QuestMenuStatus state, String key) {
    clickButton(test, cardButton(test, FISH, state, key), key);
  }

  private static void clickButton(ClientTest test, AbstractWidget button, String key) {
    if (button == null || !button.active || !button.visible) {
      throw new AssertionError("Unavailable native fish quest control " + key);
    }
    Screen screen = test.game.screen;
    double x = button.getX() + button.getWidth() / 2.0;
    double y = button.getY() + button.getHeight() / 2.0;
    if (!screen.mouseClicked(x, y, 0))
      throw new AssertionError("Native fish control did not consume click");
    screen.mouseReleased(x, y, 0);
  }

  private static Active journalRow(ClientTest test) {
    if (!(test.game.screen instanceof QuestJournalScreen journal)) return null;
    return ((List<?>) read(SHOWN, journal))
        .stream()
            .map(Active.class::cast)
            .filter(row -> translated(row.title(), TITLE))
            .findFirst()
            .orElse(null);
  }

  private static List<Recent> historyRows(ClientTest test) {
    if (!(test.game.screen instanceof QuestJournalScreen journal)) return List.of();
    return ((List<?>) read(HISTORY, journal)).stream().map(Recent.class::cast).toList();
  }

  private static boolean translated(Component component, String key) {
    return component.getContents() instanceof TranslatableContents string
        && string.getKey().equals(key);
  }

  private static Field field(Class<?> owner, String name) {
    try {
      var field = owner.getDeclaredField(name);
      if (!field.trySetAccessible())
        throw new AssertionError("Cannot open client observation field " + field);
      return field;
    } catch (NoSuchFieldException failure) {
      throw new AssertionError(failure);
    }
  }

  private static Object read(Field field, Object target) {
    try {
      return field.get(target);
    } catch (IllegalAccessException failure) {
      throw new AssertionError(failure);
    }
  }

  private static final class State {
    final Set<ResourceLocation> declined = new HashSet<>();
    QuestMenuDataS2CPacket lastDecline;
    UUID issuer;
    Vec3 stand;
  }
}
