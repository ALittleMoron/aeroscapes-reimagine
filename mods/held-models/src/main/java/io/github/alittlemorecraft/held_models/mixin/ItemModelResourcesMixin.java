package io.github.alittlemorecraft.held_models.mixin;

import io.github.alittlemorecraft.held_models.ItemModelResources;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ReloadableResourceManager.class)
public abstract class ItemModelResourcesMixin {
  @Shadow @Final private PackType type;

  @ModifyArg(
      method = "createReload",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/packs/resources/MultiPackResourceManager;<init>(Lnet/minecraft/server/packs/PackType;Ljava/util/List;)V"),
      index = 1)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private List<PackResources> held_models$nativeItems(List<PackResources> packs) {
    var client = Minecraft.getInstance();
    // Other mods open partial pack managers while inspecting their own resources.
    if (client == null || client.getResourceManager() != (Object) this) return packs;
    return ItemModelResources.prepare(type, packs);
  }
}
