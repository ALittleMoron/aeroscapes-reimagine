package dev.aeroscapes.mixin.atmosphere;

import java.io.InputStream;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.FilePackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FilePackResources.class)
abstract class AnimalHusbandryDetailsMixin {
  @Unique private static final String DETAILS = "file/FA+Details-v2.4.1.zip";

  @Unique
  private static final Pattern LIVESTOCK =
      Pattern.compile(
          "optifine/cem/(?:chicken|cow|pig|sheep)(?:[0-9_][^/]*)?\\.(?:jem|jpm|properties)"
              + "|textures/entity/(?:chicken|pig|sheep)(?:/.*|\\.png)"
              + "|(?:optifine/random/|textures/)entity/cow/(?![^/]*mooshroom)[^/]+"
              + "|optifine/random/entity/(?:chicken|pig|sheep)(?:/.*|\\.properties)");

  @Inject(
      method =
          "getResource(Lnet/minecraft/server/packs/PackType;Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/server/packs/resources/IoSupplier;",
      at = @At("HEAD"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$useCompatibleLivestock(
      PackType type,
      ResourceLocation location,
      CallbackInfoReturnable<IoSupplier<InputStream>> callback) {
    if (aeroscapes$hasLivestockConflict(type) && aeroscapes$isLivestockResource(location)) {
      callback.setReturnValue(null);
    }
  }

  @ModifyVariable(method = "listResources", at = @At("HEAD"), argsOnly = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private PackResources.ResourceOutput aeroscapes$listCompatibleLivestock(
      PackResources.ResourceOutput output, PackType type, String namespace) {
    if (!"minecraft".equals(namespace) || !aeroscapes$hasLivestockConflict(type)) return output;
    return (location, resource) -> {
      if (!aeroscapes$isLivestockResource(location)) output.accept(location, resource);
    };
  }

  @Unique
  private boolean aeroscapes$hasLivestockConflict(PackType type) {
    return type == PackType.CLIENT_RESOURCES
        && DETAILS.equals(((PackResources) this).packId())
        && ModList.get().isLoaded("animalhusbandry");
  }

  @Unique
  private static boolean aeroscapes$isLivestockResource(ResourceLocation location) {
    // The Details geometry and textures form pairs. Keep both sides of the base FA
    // pairs when Animal Husbandry supplies the older UV layout for variant coats.
    return "minecraft".equals(location.getNamespace())
        && LIVESTOCK.matcher(location.getPath()).matches();
  }
}
