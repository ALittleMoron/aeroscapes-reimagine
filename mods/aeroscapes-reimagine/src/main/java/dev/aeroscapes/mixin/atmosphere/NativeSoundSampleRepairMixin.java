package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.Map;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net.minecraft.client.sounds.SoundManager$Preparations")
abstract class NativeSoundSampleRepairMixin {
  @Shadow private Map<ResourceLocation, Resource> soundCache;

  @ModifyVariable(
      method = "handleRegistration",
      at = @At(value = "STORE", ordinal = 0),
      ordinal = 0)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private Sound aeroscapes$repairMissingSample(
      Sound original, @Local(argsOnly = true) ResourceLocation event) {
    if (original.getType() != Sound.Type.FILE) return original;
    var target = aeroscapes$sampleReplacement(event, original.getLocation());
    if (target == null
        || soundCache.containsKey(original.getPath())
        || !soundCache.containsKey(Sound.SOUND_LISTER.idToFile(target))) {
      return original;
    }
    return new Sound(
        target,
        original.getVolume(),
        original.getPitch(),
        original.getWeight(),
        original.getType(),
        original.shouldStream(),
        original.shouldPreload(),
        original.getAttenuationDistance());
  }

  @Unique
  private static ResourceLocation aeroscapes$sampleReplacement(
      ResourceLocation event, ResourceLocation sample) {
    return switch (event.getNamespace()) {
      case "dndecor" -> aeroscapes$chainSample(event.getPath(), sample);
      case "galosphere" ->
          switch (event.getPath()) {
            case "entity.pink_salt_pillar.emerge" -> aeroscapes$saltPillarSample(sample);
            case "music.biome.crystal_canyons",
                "music.biome.lichen_caves",
                "music.biome.pink_salt_caves" ->
                aeroscapes$musicSample(sample, false);
            default -> null;
          };
      case "spawn" ->
          event.getPath().equals("music.island") ? aeroscapes$musicSample(sample, true) : null;
      default -> null;
    };
  }

  @Unique
  private static ResourceLocation aeroscapes$chainSample(String event, ResourceLocation sample) {
    if (!sample.getNamespace().equals("design_decor")) return null;
    String path = sample.getPath();
    return switch (event) {
      case "large_chain_break", "large_chain_place" ->
          path.matches("large_chain/break[1-4]")
              ? ResourceLocation.withDefaultNamespace(
                  "block/chain/" + path.substring("large_chain/".length()))
              : null;
      case "large_chain_step", "large_chain_hit", "large_chain_fall" ->
          path.matches("large_chain/place[1-6]")
              ? ResourceLocation.withDefaultNamespace(
                  "block/chain/step" + path.charAt(path.length() - 1))
              : null;
      default -> null;
    };
  }

  @Unique
  private static ResourceLocation aeroscapes$saltPillarSample(ResourceLocation sample) {
    if (!sample.getNamespace().equals("galosphere")) return null;
    return switch (sample.getPath()) {
      case "block/pink_salt_pillar/emerge2" -> sample.withPath("entity/pink_salt_pillar/emerge2");
      case "block/pink_salt_pillar/emerge3" -> sample.withPath("entity/pink_salt_pillar/emerge3");
      default -> null;
    };
  }

  @Unique
  private static ResourceLocation aeroscapes$musicSample(ResourceLocation sample, boolean island) {
    if (!sample.getNamespace().equals("minecraft")) return null;
    // These path pairs refer to identical objects in the Mojang asset indexes 5 and 17.
    String path =
        island
            ? switch (sample.getPath()) {
              case "music/game/hal2" -> "music/game/living_mice";
              case "music/game/hal3" -> "music/game/haggstrom";
              case "music/game/piano3" -> "music/game/mice_on_venus";
              default -> null;
            }
            : switch (sample.getPath()) {
              case "music/game/hal1" -> "music/game/subwoofer_lullaby";
              case "music/game/hal4" -> "music/game/danny";
              case "music/game/nuance1" -> "music/game/key";
              case "music/game/nuance2" -> "music/game/oxygene";
              default -> null;
            };
    return path == null ? null : sample.withPath(path);
  }
}
