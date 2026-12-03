package dev.aeroscapes.clientregression;

import dev.aeroscapes.progression.client.TalentScreen;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

final class SurvivalTalentClientCase {
  private static final String TALENTS = "aeroscapes_reimagine.progression.";

  private SurvivalTalentClientCase() {}

  static void add(ClientTest test) {
    test.fixture("rescue");
    test.step("Use nonzero menu blur", () -> test.game.options.menuBackgroundBlurriness().set(5));
    test.step("Open inventory", () -> KeyMapping.click(test.game.options.keyInventory.getKey()));
    test.await("Inventory opened", () -> test.screen(InventoryScreen.class));
    test.await(
        "Character sheet button", () -> test.hasButton("aeroscapes_reimagine.race.rpg_menu"));
    test.step("Open character sheet", () -> test.click("aeroscapes_reimagine.race.rpg_menu"));
    test.await("Talents button", () -> test.hasButton(TALENTS + "talents_button"));
    test.step("Open Talents", () -> test.click(TALENTS + "talents_button"));
    test.await(
        "Survival tab ready",
        () -> test.screen(TalentScreen.class) && test.hasButton(TALENTS + "page.survival"));
    test.step("Open Survival", () -> test.click(TALENTS + "page.survival"));
    captureNextFrame(test, "survival-tree.png");
    test.step("Open All Points", () -> test.click(TALENTS + "all_points"));
    test.await(
        "All Points opened",
        () -> test.screen("dev.aeroscapes.progression.client.PointOverviewScreen"));
    captureNextFrame(test, "survival-points.png");
    test.check("Survival and All Points rendered different frames", () -> differentScreens(test));
  }

  private static void captureNextFrame(ClientTest test, String name) {
    var completed = new AtomicBoolean();
    test.step(
        "Schedule screenshot " + name,
        () -> {
          var screen = test.game.screen;
          NeoForge.EVENT_BUS.addListener(
              ScreenEvent.Render.Post.class,
              new Consumer<ScreenEvent.Render.Post>() {
                @Override
                public void accept(ScreenEvent.Render.Post event) {
                  if (screen != event.getScreen()) return;
                  NeoForge.EVENT_BUS.unregister(this);
                  Screenshot.grab(
                      test.game.gameDirectory,
                      name,
                      test.game.getMainRenderTarget(),
                      result -> {
                        ClientRegression.LOG.info("{}", result.getString());
                        completed.set(true);
                      });
                }
              });
        });
    test.await(
        "Rendered screenshot saved " + name,
        () -> completed.get() && Files.isRegularFile(screenshot(test, name)));
  }

  private static boolean differentScreens(ClientTest test) {
    try {
      return Files.mismatch(
              screenshot(test, "survival-tree.png"), screenshot(test, "survival-points.png"))
          >= 0;
    } catch (IOException error) {
      throw new UncheckedIOException(error);
    }
  }

  private static Path screenshot(ClientTest test, String name) {
    return test.game.gameDirectory.toPath().resolve("screenshots").resolve(name);
  }
}
