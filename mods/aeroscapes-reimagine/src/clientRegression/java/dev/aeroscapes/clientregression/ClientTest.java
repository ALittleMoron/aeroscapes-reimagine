package dev.aeroscapes.clientregression;

import dev.aeroscapes.quests.client.QuestJournalScreen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.lwjgl.glfw.GLFW;

final class ClientTest {
  private static final int DEFAULT_WAIT_SECONDS = 15;
  final Minecraft game;
  private final Properties fixtures;
  private final ArrayDeque<Step> waiting = new ArrayDeque<>();
  private final List<Measurement> measurements = new ArrayList<>();
  private String failure;
  private long started;

  ClientTest(Minecraft game, Properties fixtures) {
    this.game = game;
    this.fixtures = fixtures;
  }

  void schedule(Consumer<ClientTest> scenario) {
    try {
      scenario.accept(this);
    } catch (RuntimeException | LinkageError | AssertionError error) {
      ClientRegression.LOG.error("Could not schedule client integration case", error);
      failure = "Schedule scenario: " + error;
      waiting.clear();
    }
  }

  void step(String name, Runnable action) {
    await(
        name,
        () -> {
          action.run();
          return true;
        });
  }

  void check(String name, BooleanSupplier assertion) {
    step(name, () -> require(assertion.getAsBoolean(), name));
  }

  void await(String name, BooleanSupplier condition) {
    await(name, DEFAULT_WAIT_SECONDS, condition);
  }

  void await(String name, int seconds, BooleanSupplier condition) {
    waiting.add(new Step(name, TimeUnit.SECONDS.toNanos(seconds), condition));
  }

  boolean tick() {
    var next = waiting.peek();
    if (next == null) return true;
    long now = System.nanoTime();
    if (started == 0) {
      started = now;
      ClientRegression.LOG.info("Client integration step: {}", next.name());
    }
    try {
      if (next.condition().getAsBoolean()) {
        measurements.add(new Measurement(next.name(), elapsed(started)));
        waiting.remove();
        started = 0;
      } else if (now - started >= next.timeoutNanos()) {
        fail(next, "timed out, screen=" + currentScreen());
      }
    } catch (RuntimeException | AssertionError error) {
      ClientRegression.LOG.error("Client test step failed: {}", next.name(), error);
      fail(next, error.toString());
    }
    return waiting.isEmpty();
  }

  private void fail(Step step, String reason) {
    measurements.add(new Measurement(step.name(), elapsed(started)));
    failure = step.name() + ": " + reason;
    waiting.clear();
  }

  String failure() {
    return failure;
  }

  List<Measurement> measurements() {
    return List.copyOf(measurements);
  }

  void fixture(String name) {
    step(
        "Close previous test world",
        () -> {
          if (game.level != null) {
            // Follow Save and Quit: closing the level tells the integrated server to stop.
            game.level.disconnect();
            game.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
            game.setScreen(new TitleScreen());
          }
        });
    await(
        "Client ready for world load", 180, () -> game.getOverlay() == null && game.level == null);
    step(
        "Open " + name,
        () -> {
          String folder = fixtureValue(name + ".world");
          require(
              folder.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,99}"), "Invalid fixture world folder");
          require(game.getLevelSource().levelExists(folder), "Fixture world is absent: " + folder);
          game.createWorldOpenFlows().openWorld(folder, () -> game.setScreen(new TitleScreen()));
        });
    await(
        "Join " + name,
        180,
        () ->
            game.player != null
                && game.level != null
                && game.getSingleplayerServer() != null
                && game.screen == null
                && game.getOverlay() == null);
  }

  String fixtureValue(String key) {
    var value = optionalFixtureValue(key);
    require(value != null && !value.isBlank(), "Missing fixture property: " + key);
    return value;
  }

  String optionalFixtureValue(String key) {
    return fixtures.getProperty(key);
  }

  boolean screen(Class<?> type) {
    return type.isInstance(game.screen);
  }

  boolean screen(String type) {
    return game.screen != null && game.screen.getClass().getName().equals(type);
  }

  boolean hasButton(String translationKey) {
    return game.screen != null && matchingButtons(translationKey).size() == 1;
  }

  void click(String translationKey) {
    var matches = matchingButtons(translationKey);
    require(
        matches.size() == 1,
        "Expected one button for " + translationKey + ", found " + matches.size());
    click(matches.getFirst());
  }

  void click(AbstractWidget widget) {
    require(
        widget.isActive() && widget.visible,
        "Button is disabled: " + widget.getMessage().getString());
    // MCA's interaction screen forwards button clicks before returning false.
    game.screen.mouseClicked(
        widget.getX() + widget.getWidth() / 2.0,
        widget.getY() + widget.getHeight() / 2.0,
        GLFW.GLFW_MOUSE_BUTTON_LEFT);
  }

  private List<AbstractWidget> matchingButtons(String translationKey) {
    require(game.screen != null, "There is no open screen");
    return game.screen.children().stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(widget -> widget.visible)
        .filter(widget -> translated(widget.getMessage(), translationKey))
        .toList();
  }

  static boolean translated(Component component, String translationKey) {
    return component.getContents() instanceof TranslatableContents text
        && text.getKey().equals(translationKey);
  }

  void openJournal() {
    step("Open inventory", () -> KeyMapping.click(game.options.keyInventory.getKey()));
    await("Survival inventory opened", () -> screen(InventoryScreen.class));
    await("Character entry ready", () -> hasButton("aeroscapes_reimagine.race.rpg_menu"));
    step("Open character sheet", () -> click("aeroscapes_reimagine.race.rpg_menu"));
    await(
        "Character sheet offered Journal", () -> hasButton("aeroscapes_reimagine.journal.button"));
    step("Open Journal from character sheet", () -> click("aeroscapes_reimagine.journal.button"));
    await("Journal opened", () -> screen(QuestJournalScreen.class));
  }

  void use() {
    require(
        game.screen == null && game.player != null, "Use requires an active player in the world");
    KeyMapping.click(game.options.keyUse.getKey());
  }

  void command(String command) {
    require(
        game.getSingleplayerServer() != null && game.getConnection() != null,
        "Fixture commands require a disposable local world");
    game.getConnection().sendCommand(command.startsWith("/") ? command.substring(1) : command);
  }

  void key(int key) {
    long window = game.getWindow().getWindow();
    game.keyboardHandler.keyPress(window, key, 0, GLFW.GLFW_PRESS, 0);
    game.keyboardHandler.keyPress(window, key, 0, GLFW.GLFW_RELEASE, 0);
  }

  private String currentScreen() {
    return game.screen == null ? "world" : game.screen.getClass().getName();
  }

  static void require(boolean condition, String reason) {
    if (!condition) throw new AssertionError(reason);
  }

  static long elapsed(long from) {
    return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - from);
  }

  record Measurement(String step, long elapsedMillis) {}

  private record Step(String name, long timeoutNanos, BooleanSupplier condition) {}
}
