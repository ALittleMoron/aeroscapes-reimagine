package io.github.alittlemorecraft.held_models;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class HeldModelMixinPlugin implements IMixinConfigPlugin {
  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    var mods = FMLLoader.getLoadingModList();
    return shouldApplyForVersions(
        mixinClassName,
        id -> {
          var file = mods.getModFileById(id);
          if (file == null) return null;
          return file.getMods().stream()
              .filter(mod -> mod.getModId().equals(id))
              .map(mod -> mod.getVersion().toString())
              .findFirst()
              .orElseThrow();
        });
  }

  public static boolean shouldApplyForVersions(
      String mixinClassName, Function<String, String> versionLookup) {
    Map<String, String> versions;
    if (mixinClassName.endsWith("LunchboxHeldModelMixin")) {
      versions = Map.of("nutritionalbalance", "1.21.1-7.0.3", "neoforge", "21.1.248");
    } else if (mixinClassName.endsWith("AltimeterHeldModelMixin")) {
      versions = Map.of("supplementaries", "1.21.1-3.6.8", "neoforge", "21.1.248");
    } else if (mixinClassName.endsWith("SandpaperHeldModelMixin")) {
      versions = Map.of("create", "6.0.10", "neoforge", "21.1.248");
    } else if (mixinClassName.endsWith("DieselHeldModelMixin")) {
      versions =
          Map.of(
              "createdieselgenerators",
              "1.21.1-1.3.15",
              "create",
              "6.0.10",
              "neoforge",
              "21.1.248");
    } else if (mixinClassName.endsWith("CopperBucketHeldModelMixin")) {
      versions = Map.of("fluidlogistics", "1.3.2", "neoforge", "21.1.248");
    } else if (mixinClassName.endsWith("BucketContentLightMixin")) {
      versions =
          Map.of(
              "lambdynlights_runtime",
              "4.8.11+1.21.1",
              "fluidlogistics",
              "1.3.2",
              "neoforge",
              "21.1.248");
    } else if (mixinClassName.endsWith("BucketArmGripMixin")) {
      versions = Map.of("punchy", "3.0", "neoforge", "21.1.248");
    } else if (mixinClassName.endsWith("BucketHeldModelMixin")
        || mixinClassName.endsWith("MobBucketTypeAccess")
        || mixinClassName.endsWith("BucketPreviewEntityAccess")) {
      versions = Map.of("neoforge", "21.1.248");
    } else if (mixinClassName.endsWith("HeldEquipmentGripMixin")) {
      versions = Map.of("punchy", "3.0");
    } else {
      versions = Map.of("neoforge", "21.1.248");
    }
    if (versions.keySet().stream().anyMatch(id -> versionLookup.apply(id) == null)) return false;
    for (var entry : versions.entrySet()) {
      String actual = versionLookup.apply(entry.getKey());
      if (!entry.getValue().equals(actual)) {
        throw new IllegalStateException(
            "Review held-model adapter for "
                + entry.getKey()
                + " "
                + actual
                + "; expected "
                + entry.getValue());
      }
    }
    return true;
  }

  @Override
  public void onLoad(String mixinPackage) {}

  @Override
  public String getRefMapperConfig() {
    return null;
  }

  @Override
  public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

  @Override
  public List<String> getMixins() {
    return null;
  }

  @Override
  public void preApply(
      String targetClassName, ClassNode targetClass, String mixinName, IMixinInfo info) {}

  @Override
  public void postApply(
      String targetClassName, ClassNode targetClass, String mixinName, IMixinInfo info) {}
}
