package dev.aeroscapes.quests.freight;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class FreightMixinPlugin implements IMixinConfigPlugin {
  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    String id = "aeronautics_delivery_quests";
    var file = FMLLoader.getLoadingModList().getModFileById(id);
    if (file == null) return false;
    String version =
        file.getMods().stream()
            .filter(mod -> id.equals(mod.getModId()))
            .findFirst()
            .orElseThrow()
            .getVersion()
            .toString();
    if (!"1.1.1".equals(version))
      throw new IllegalStateException(
          "Review freight integration for Aeronautics Delivery Quests " + version);
    return true;
  }

  @Override
  public void onLoad(String mixinPackage) {}

  @Override
  public String getRefMapperConfig() {
    return null;
  }

  @Override
  public void acceptTargets(Set<String> mine, Set<String> others) {}

  @Override
  public List<String> getMixins() {
    return null;
  }

  @Override
  public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}

  @Override
  public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
