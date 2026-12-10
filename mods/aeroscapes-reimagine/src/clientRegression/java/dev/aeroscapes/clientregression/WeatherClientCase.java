package dev.aeroscapes.clientregression;

import com.teamtea.eclipticseasons.api.EclipticSeasonsApi;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import pigcart.particlerain.config.ParticleData.SpawnPos;
import pigcart.particlerain.particle.CustomParticle;

final class WeatherClientCase {
  private final ClientTest test;
  private final Field particleLayers;

  private WeatherClientCase(ClientTest test) {
    this.test = test;
    try {
      particleLayers = ParticleEngine.class.getDeclaredField("particles");
      particleLayers.setAccessible(true);
    } catch (NoSuchFieldException failure) {
      throw new IllegalStateException("Could not observe the client particle queues", failure);
    }
  }

  static void add(ClientTest test) {
    new WeatherClientCase(test).schedule();
  }

  private void schedule() {
    BlockPos upper = fixturePoint("upper");
    BlockPos open = fixturePoint("open");
    BlockPos snow = fixturePoint("snow");
    test.fixture("weather");
    test.step(
        "Set the fixture to stable daytime weather",
        () -> {
          test.game.options.setCameraType(CameraType.FIRST_PERSON);
          test.game.options.hideGui = true;
          test.command("gamemode spectator");
          test.command("gamerule doDaylightCycle false");
          test.command("time set 5000");
          test.command("weather rain 600");
        });

    exposed("weather-upper", upper, Biome.Precipitation.RAIN);
    exposed("weather-between-islands", open, Biome.Precipitation.RAIN);

    BlockPos roof = open.above(5);
    test.step(
        "Place a wide solid roof near the same camera",
        () ->
            test.command(
                "fill "
                    + position(roof.offset(-19, 0, -19))
                    + " "
                    + position(roof.offset(19, 0, 19))
                    + " minecraft:stone"));
    test.await(
        "Weather remains active while the roof covers the camera",
        () ->
            test.game.level.getBlockState(roof).is(Blocks.STONE)
                && test.game.level.getRainLevel(1) > 0.2F
                && !test.game.level.canSeeSky(open));
    dry("weather-solid-roof", open);

    test.step(
        "Open the center of the roof",
        () ->
            test.command(
                "fill "
                    + position(roof.offset(-5, 0, -5))
                    + " "
                    + position(roof.offset(5, 0, 5))
                    + " minecraft:air"));
    test.await(
        "Rain returns through the opening",
        60,
        () -> test.game.level.canSeeSky(open) && nearby(open, Biome.Precipitation.RAIN) > 0);
    capture("weather-roof-opening");

    if (test.optionalFixtureValue("weather.cabin") != null) {
      BlockPos cabin = fixturePoint("cabin");
      travel(cabin, "Sable cabin");
      dry("weather-sable-cabin", cabin);
    }
    exposed("weather-snow", snow, Biome.Precipitation.SNOW);
  }

  private void exposed(String name, BlockPos point, Biome.Precipitation precipitation) {
    travel(point, name);
    if (precipitation == Biome.Precipitation.SNOW) {
      test.step(
          "Set the snow control to midwinter",
          () -> {
            test.command("ecliptic solar setTerm winter_solstice false");
            test.command("weather rain 600");
          });
    }
    test.await(
        "Confirm open air, active weather and " + precipitation + " at " + name,
        60,
        () ->
            test.game.level.canSeeSky(point)
                && test.game.level.getRainLevel(1) > 0.2F
                && seasonalWeather(point)
                && test.game.level.getBiome(point).value().getPrecipitationAt(point)
                    == precipitation);
    test.await(
        "Observe live " + precipitation + " particles around the camera at " + name,
        60,
        () -> nearby(point, precipitation) >= 3);
    capture(name);
  }

  private void dry(String name, BlockPos point) {
    int[] measureFrom = new int[1];
    test.step(
        "Let earlier drops clear from " + name,
        () -> measureFrom[0] = test.game.player.tickCount + 100);
    test.await(
        "Covered air stays dry through repeated particle ticks at " + name,
        60,
        () -> {
          int tick = test.game.player.tickCount;
          if (tick < measureFrom[0]) return false;
          ClientTest.require(
              test.game.level.getRainLevel(1) > 0.2F, "Weather cleared during the cover check");
          ClientTest.require(nearby(point, Biome.Precipitation.RAIN) == 0, "Rain entered " + name);
          return tick >= measureFrom[0] + 40;
        });
    capture(name);
  }

  private boolean seasonalWeather(BlockPos point) {
    var seasons = EclipticSeasonsApi.getInstance();
    return !seasons.hasLocalWeather(test.game.level)
        || seasons.isRainingOrSnowing(test.game.level, point);
  }

  private int nearby(BlockPos point, Biome.Precipitation precipitation) {
    AABB sample = AABB.ofSize(Vec3.atCenterOf(point.above()), 8, 4, 8);
    int count = 0;
    try {
      if (!(particleLayers.get(test.game.particleEngine) instanceof Map<?, ?> layers)) {
        throw new IllegalStateException("Unexpected particle queue representation");
      }
      for (Object layer : layers.values()) {
        if (!(layer instanceof Iterable<?> particles)) continue;
        for (Object entry : particles) {
          if (entry instanceof CustomParticle particle
              && particle.isAlive()
              && particle.data.precipitation.contains(precipitation)
              && particle.data.spawnPos == SpawnPos.SKY
              && particle.getBoundingBox().intersects(sample)) count++;
        }
      }
    } catch (IllegalAccessException failure) {
      throw new IllegalStateException("Could not inspect active precipitation", failure);
    }
    return count;
  }

  private void travel(BlockPos point, String name) {
    test.step("Move to " + name, () -> test.command("tp @s " + position(point) + " 0 -5"));
    test.await(
        "Load " + name,
        90,
        () -> test.game.player.blockPosition().equals(point) && test.game.level.isLoaded(point));
  }

  private void capture(String name) {
    var captured = new AtomicBoolean();
    test.step(
        "Schedule " + name + " screenshot",
        () ->
            NeoForge.EVENT_BUS.addListener(
                RenderFrameEvent.Post.class,
                new Consumer<RenderFrameEvent.Post>() {
                  @Override
                  public void accept(RenderFrameEvent.Post event) {
                    if (test.game.screen != null) return;
                    NeoForge.EVENT_BUS.unregister(this);
                    Screenshot.grab(
                        test.game.gameDirectory,
                        name + ".png",
                        test.game.getMainRenderTarget(),
                        message -> ClientRegression.LOG.info("{}", message.getString()));
                    captured.set(true);
                  }
                }));
    test.await("Render " + name + " screenshot", captured::get);
  }

  private BlockPos fixturePoint(String name) {
    String[] coordinates = test.fixtureValue("weather." + name).strip().split("\\s+");
    ClientTest.require(coordinates.length == 3, "Expected x y z for weather." + name);
    return new BlockPos(
        Integer.parseInt(coordinates[0]),
        Integer.parseInt(coordinates[1]),
        Integer.parseInt(coordinates[2]));
  }

  private static String position(BlockPos point) {
    return point.getX() + " " + point.getY() + " " + point.getZ();
  }
}
