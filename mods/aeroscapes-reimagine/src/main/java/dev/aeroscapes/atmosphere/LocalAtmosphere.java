package dev.aeroscapes.atmosphere;

import com.teamtea.eclipticseasons.api.EclipticSeasonsApi;
import dev.aeroscapes.season.SeasonRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class LocalAtmosphere {
  private static final ResourceLocation MUSHROOM_SPORE =
      ResourceLocation.fromNamespaceAndPath("subtle_effects", "mushroom_spore");
  private static final ResourceLocation PARTICLE_ATLAS =
      ResourceLocation.withDefaultNamespace("textures/atlas/particles.png");
  private static final ResourceLocation MIST_SPRITE =
      ResourceLocation.withDefaultNamespace("generic_4");
  private static final DustParticleOptions GROUND_DUST =
      new DustParticleOptions(new Vector3f(.72F, .63F, .49F), .68F);
  @Nullable private static ClientLevel lastLevel;
  @Nullable private static Eddy eddy;

  private LocalAtmosphere() {}

  @SubscribeEvent
  public static void tick(ClientTickEvent.Post event) {
    var game = Minecraft.getInstance();
    var level = game.level;
    if (level != lastLevel) {
      lastLevel = level;
      eddy = null;
    }
    var camera = game.gameRenderer.getMainCamera();
    var particles = game.options.particles().get();
    if (level == null
        || level.dimension() != Level.OVERWORLD
        || game.isPaused()
        || particles == ParticleStatus.MINIMAL
        || !camera.isInitialized()
        || camera.getFluidInCamera() != FogType.NONE) {
      eddy = null;
      return;
    }

    var eye = camera.getBlockPosition();
    var random = level.getRandom();
    var time = level.getGameTime();
    if (time % 6 == 0) {
      mushroomSpores(level, eye, random);
      float sun = level.getTimeOfDay(1);
      if (sun >= .758F && sun <= .831F) {
        mist(game, level, eye, random);
        if (particles == ParticleStatus.ALL) mist(game, level, eye, random);
      }
    }
    if (time % 4 == 0) {
      if (eddy == null && time % 20 == 0 && random.nextInt(4) == 0) {
        var origin = surface(level, eye, random, 7);
        if (origin != null && dustyGround(level, origin)) eddy = new Eddy(origin, time);
      }
      var current = eddy;
      if (current != null && (!current.visibleFrom(eye, time) || !current.emit(level, time))) {
        eddy = null;
      }
    }
  }

  private static void mushroomSpores(ClientLevel level, BlockPos eye, RandomSource random) {
    if (level.getBiome(eye).is(Biomes.MUSHROOM_FIELDS)
        || !(BuiltInRegistries.PARTICLE_TYPE.get(MUSHROOM_SPORE)
            instanceof SimpleParticleType spore)) return;

    for (int sample = 0; sample < 12; sample++) {
      var pos = eye.offset(random.nextInt(11) - 5, random.nextInt(7) - 4, random.nextInt(11) - 5);
      if (!loaded(level, pos)
          || level.getBiome(pos).is(Biomes.MUSHROOM_FIELDS)
          || !level.isEmptyBlock(pos.above())) continue;
      var block = level.getBlockState(pos).getBlock();
      if (!(block instanceof MushroomBlock)
          && (!(block instanceof HugeMushroomBlock) || block == Blocks.MUSHROOM_STEM)) continue;
      level.addParticle(spore, pos.getX() + .5, pos.getY() + 1.05, pos.getZ() + .5, 0, 0, 0);
      return;
    }
  }

  @Nullable
  private static BlockPos surface(
      ClientLevel level, BlockPos eye, RandomSource random, int radius) {
    var horizontal =
        eye.offset(
            random.nextInt(radius * 2 + 1) - radius, 0, random.nextInt(radius * 2 + 1) - radius);
    if (!loaded(level, horizontal)) return null;
    var top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, horizontal);
    return Math.abs(eye.getY() - top.getY()) <= 9 && level.isEmptyBlock(top) ? top : null;
  }

  private static boolean loaded(ClientLevel level, BlockPos pos) {
    return level
        .getChunkSource()
        .hasChunk(
            SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
  }

  private static boolean precipitation(ClientLevel level, BlockPos pos) {
    if (SeasonRules.available()) {
      var weather = EclipticSeasonsApi.getInstance();
      if (weather.hasLocalWeather(level)) return weather.isRainOrSnowAt(level, pos);
    }
    return level.isRainingAt(pos);
  }

  private static void mist(Minecraft game, ClientLevel level, BlockPos eye, RandomSource random) {
    var origin = surface(level, eye, random, 12);
    if (origin == null
        || !level.getFluidState(origin.below()).is(FluidTags.WATER)
        || !level.canSeeSky(origin)
        || precipitation(level, origin)) return;
    if (game.getTextureManager().getTexture(PARTICLE_ATLAS) instanceof TextureAtlas atlas) {
      game.particleEngine.add(
          new MistParticle(level, origin, atlas.getSprite(MIST_SPRITE), random));
    }
  }

  private static boolean dustyGround(ClientLevel level, BlockPos pos) {
    var ground = level.getBlockState(pos.below());
    return (ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND))
        && ground.isFaceSturdy(level, pos.below(), Direction.UP)
        && level.canSeeSky(pos)
        && !precipitation(level, pos);
  }

  private record Eddy(BlockPos origin, long start) {
    private boolean visibleFrom(BlockPos eye, long time) {
      return time - start < 36 && origin.distSqr(eye) <= 144;
    }

    private boolean emit(ClientLevel level, long time) {
      if (!loaded(level, origin) || !dustyGround(level, origin)) return false;
      float progress = (time - start) / 36F;
      float angle = progress * Mth.TWO_PI * 1.6F;
      double radius = .22 + progress * .54;
      double x = origin.getX() + .5 + Mth.cos(angle) * radius;
      double y = origin.getY() + .07 + progress * .68;
      double z = origin.getZ() + .5 + Mth.sin(angle) * radius;
      if (level.isEmptyBlock(BlockPos.containing(x, y, z))) {
        level.addParticle(
            GROUND_DUST, x, y, z, -.025 * Mth.sin(angle), .012, .025 * Mth.cos(angle));
      }
      return true;
    }
  }

  private static final class MistParticle extends TextureSheetParticle {
    private MistParticle(
        ClientLevel level, BlockPos origin, TextureAtlasSprite sprite, RandomSource random) {
      super(
          level,
          origin.getX() + random.nextDouble(),
          origin.getY() + .2,
          origin.getZ() + random.nextDouble());
      setSprite(sprite);
      setColor(.86F, .89F, .91F);
      setAlpha(0);
      quadSize = .85F + random.nextFloat() * .65F;
      xd = .012;
      zd = .008;
      hasPhysics = false;
      lifetime = 72;
    }

    @Override
    public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
      super.tick();
      float elapsed = (float) age / lifetime;
      setAlpha(.19F * Math.min(1, Math.max(0, Math.min(elapsed, 1 - elapsed) * 4)));
    }
  }
}
