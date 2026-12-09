package dev.aeroscapes.clientregression;

import com.mojang.blaze3d.platform.NativeImage;
import dev.aeroscapes.interfaceart.InterfaceArt;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

final class BrandedStartupCase {
  static final String NAME = "branded-startup";
  private static final String LOADING_FRAME = "branded-loading.png";
  private static final String MENU_FRAME = "branded-menu.png";
  private static final String INTERFACE_PACK = "file/aeroscapes-reimagine-interface";

  private BrandedStartupCase() {}

  static void watchLoadingFrame(Path directory) {
    Path frame = directory.resolve(LOADING_FRAME);
    try {
      Files.deleteIfExists(frame);
    } catch (IOException error) {
      throw new UncheckedIOException(error);
    }
    NeoForge.EVENT_BUS.addListener(
        RenderFrameEvent.Post.class,
        new Consumer<RenderFrameEvent.Post>() {
          private long nextSample;

          @Override
          public void accept(RenderFrameEvent.Post event) {
            var game = Minecraft.getInstance();
            long now = System.nanoTime();
            if (!(game.getOverlay() instanceof LoadingOverlay) || now < nextSample) return;
            nextSample = now + TimeUnit.SECONDS.toNanos(1);
            try (var image = Screenshot.takeScreenshot(game.getMainRenderTarget())) {
              Path fallback = frame.resolveSibling("loading-observed.png");
              if (!hasArtwork(image)) {
                if (Files.notExists(fallback)) image.writeToFile(fallback);
                return;
              }
              image.writeToFile(frame);
              Files.deleteIfExists(fallback);
              NeoForge.EVENT_BUS.unregister(this);
            } catch (IOException error) {
              throw new UncheckedIOException(error);
            }
          }
        });
  }

  static void add(ClientTest test) {
    test.check(
        "Wayland AWT can render without X11",
        () ->
            !"true".equals(test.optionalFixtureValue("startup.expectHeadlessAwt"))
                || GraphicsEnvironment.isHeadless());
    test.check(
        "Loading frame contains the blue background and gold wordmark",
        () -> Files.isRegularFile(test.game.gameDirectory.toPath().resolve(LOADING_FRAME)));
    test.check(
        "The selected interface pack survives startup",
        () ->
            test.game.getResourcePackRepository().getSelectedIds().contains(INTERFACE_PACK)
                && test.game.getResourceManager().getResource(InterfaceArt.SPLASH).isPresent());
    test.check(
        "The title menu has a Singleplayer button",
        () ->
            test.screen(TitleScreen.class)
                && test.game.getOverlay() == null
                && test.hasButton("menu.singleplayer"));
    var captured = new AtomicBoolean();
    test.step(
        "Schedule the visible title menu capture",
        () ->
            NeoForge.EVENT_BUS.addListener(
                RenderFrameEvent.Post.class,
                new Consumer<RenderFrameEvent.Post>() {
                  private long titleVisibleSince;

                  @Override
                  public void accept(RenderFrameEvent.Post event) {
                    long now = System.nanoTime();
                    if (!test.screen(TitleScreen.class) || test.game.getOverlay() != null) return;
                    if (titleVisibleSince == 0) titleVisibleSince = now;
                    if (now - titleVisibleSince < TimeUnit.MILLISECONDS.toNanos(1200)) return;
                    NeoForge.EVENT_BUS.unregister(this);
                    try (var image = Screenshot.takeScreenshot(test.game.getMainRenderTarget())) {
                      image.writeToFile(test.game.gameDirectory.toPath().resolve(MENU_FRAME));
                    } catch (IOException error) {
                      throw new UncheckedIOException(error);
                    }
                    captured.set(true);
                  }
                }));
    test.await("Draw the visible title menu", captured::get);
    test.step("Open Singleplayer from the title menu", () -> test.click("menu.singleplayer"));
    test.await(
        "Singleplayer opens a world screen",
        () -> test.screen(SelectWorldScreen.class) || test.screen(CreateWorldScreen.class));
  }

  private static boolean hasArtwork(NativeImage image) {
    int width = image.getWidth();
    int height = image.getHeight();
    int corner = image.getPixelRGBA(width / 8, height / 8);
    int background = InterfaceArt.LOADING_BACKGROUND;
    if (Math.abs((corner & 255) - (background >> 16 & 255)) > 2
        || Math.abs((corner >> 8 & 255) - (background >> 8 & 255)) > 2
        || Math.abs((corner >> 16 & 255) - (background & 255)) > 2) return false;

    int goldPixels = 0;
    for (int y = height * 3 / 8; y < height * 5 / 8; y += 3) {
      for (int x = width / 4; x < width * 3 / 4; x += 3) {
        int color = image.getPixelRGBA(x, y);
        int red = color & 255;
        int green = color >> 8 & 255;
        int blue = color >> 16 & 255;
        if (red > 170 && red > green + 8 && green > blue + 18) goldPixels++;
      }
    }
    return goldPixels > 10;
  }
}
