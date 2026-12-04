package dev.aeroscapes.mixin.engineering.electricity;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.negodya1.vintageimprovements.VintageImprovements", remap = false)
public abstract class VintageLaserPowerMixin {
  @WrapOperation(
      method = "<init>()V",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/neoforged/fml/ModList;isLoaded(Ljava/lang/String;)Z",
              ordinal = 0))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Invoked once by the Vintage constructor.
  private boolean aeroscapes$keepShaftLaser(
      ModList mods, String provider, Operation<Boolean> original) {
    return !provider.equals("createaddition") && original.call(mods, provider);
  }
}
