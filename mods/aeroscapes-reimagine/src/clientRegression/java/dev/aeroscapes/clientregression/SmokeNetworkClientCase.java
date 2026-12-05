package dev.aeroscapes.clientregression;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceLocation;

/** Plays the two fixed roles against the same disposable loopback server. */
final class SmokeNetworkClientCase {
  private static final ResourceLocation SMOKE_SCREEN =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "smoke_screen");

  private final ClientTest test;
  private final boolean archer;
  private final Path exchange;
  private final AtomicInteger particles = new AtomicInteger();
  private final AtomicBoolean screenshot = new AtomicBoolean();
  private long began;
  private long frameAt;

  private SmokeNetworkClientCase(ClientTest test) {
    this.test = test;
    var username = test.game.getUser().getName();
    archer = username.equals("AeroscapesProbe");
    ClientTest.require(archer || username.equals("AeroRetreat"), "Unexpected smoke peer");
    var name = test.fixtureValue("smoke.exchange");
    ClientTest.require(name.matches("smoke-[a-z0-9-]{1,50}"), "Invalid smoke exchange directory");
    exchange = test.game.gameDirectory.toPath().toAbsolutePath().getParent().resolve(name);
  }

  static void add(ClientTest test) {
    new SmokeNetworkClientCase(test).schedule();
  }

  private void schedule() {
    if (!archer) {
      test.await("Wait for the archer to finish joining", 300, () -> stageExists("archer"));
    }
    test.step(
        "Connect to the loopback dedicated server",
        () -> {
          int port = Integer.parseInt(test.fixtureValue("smoke.port"));
          ClientTest.require(port >= 1024 && port < 65536, "Invalid dedicated smoke fixture port");
          var address = new ServerAddress("127.0.0.1", port);
          ConnectScreen.startConnecting(
              test.game.screen,
              test.game,
              address,
              new ServerData("Smoke fixture", address.toString(), ServerData.Type.OTHER),
              false,
              null);
        });
    test.await(
        "Join as a real survival client",
        300,
        () ->
            test.game.level != null
                && test.game.player != null
                && test.game.getSingleplayerServer() == null
                && test.game.screen == null);
    test.step("Observe actual smoke particle packets", this::observeParticles);
    test.step("Report that this client is ready", () -> write(archer ? "archer" : "retreat"));
    test.await(
        "The server observes the active pursuit", archer ? 300 : 90, () -> stageExists("pursuit"));
    if (archer) {
      test.step(
          "Draw the real bow with the ordinary Use control",
          () -> {
            began = test.game.level.getGameTime();
            test.game.options.keyUse.setDown(true);
            test.use();
          });
      test.await(
          "Hold a complete draw and release",
          20,
          () -> {
            if (!test.game.player.isUsingItem() || test.game.level.getGameTime() - began < 20)
              return false;
            test.game.options.keyUse.setDown(false);
            return true;
          });
    }
    test.await("See the server's smoke batch on this client", 25, () -> particles.get() > 0);
    test.step(
        "Allow packet particles to reach the renderer",
        () -> frameAt = test.game.level.getGameTime() + 3);
    test.await(
        "Render smoke during the active screen",
        10,
        () -> test.game.level.getGameTime() >= frameAt);
    test.step(
        "Capture the screen from this role",
        () ->
            Screenshot.grab(
                test.game.gameDirectory,
                archer ? "smoke-archer.png" : "smoke-retreat.png",
                test.game.getMainRenderTarget(),
                message -> {
                  ClientRegression.LOG.info("{}", message.getString());
                  screenshot.set(
                      Files.isRegularFile(
                          test.game
                              .gameDirectory
                              .toPath()
                              .resolve("screenshots")
                              .resolve(archer ? "smoke-archer.png" : "smoke-retreat.png")));
                }));
    if (!archer) {
      test.await(
          "Begin the retreat through the open side after the in-flight arrow crosses",
          20,
          () -> stageExists("retreat-now"));
      test.step(
          "Walk away using the ordinary movement key",
          () -> test.game.options.keyLeft.setDown(true));
      test.await(
          "The server observes the clear side of the screen",
          20,
          () -> {
            if (!stageExists("clear-route")) return false;
            test.game.options.keyLeft.setDown(false);
            return true;
          });
    }
    test.await(
        "Retain the rendered frame and the server verdict",
        35,
        () -> screenshot.get() && stageExists("passed"));
  }

  private void observeParticles() {
    test.game
        .getConnection()
        .getConnection()
        .channel()
        .pipeline()
        .addBefore(
            "packet_handler",
            "aeroscapes_smoke_probe",
            new ChannelInboundHandlerAdapter() {
              @Override
              public void channelRead(ChannelHandlerContext context, Object message) {
                if (message instanceof ClientboundLevelParticlesPacket packet
                    && SMOKE_SCREEN.equals(
                        BuiltInRegistries.PARTICLE_TYPE.getKey(packet.getParticle().getType()))) {
                  particles.incrementAndGet();
                  ClientRegression.LOG.info(
                      "Smoke fixture particle batch {} at {}, {}, {}",
                      packet.getCount(),
                      packet.getX(),
                      packet.getY(),
                      packet.getZ());
                }
                context.fireChannelRead(message);
              }
            });
  }

  private boolean stageExists(String name) {
    return Files.isRegularFile(exchange.resolve(name));
  }

  private void write(String name) {
    try {
      Files.writeString(exchange.resolve(name), test.game.getUser().getName());
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }
}
