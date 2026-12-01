package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.atmosphere.PharaohScepterPresentation;
import io.redspace.ironsspellbooks.player.ClientSpellCastHelper;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ClientSpellCastHelper.class, remap = false)
abstract class PharaohScepterPresentationMixin {
  @ModifyExpressionValue(
      method = "handleClientBoundOnCastStarted",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lio/redspace/ironsspellbooks/api/util/AnimationHolder;getForPlayer()Ljava/util/Optional;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Optional<ResourceLocation> aeroscapes$staffMotion(
      Optional<ResourceLocation> original,
      @Local(argsOnly = true) String spell,
      @Local(argsOnly = true) int rank,
      @Local Player player) {
    var animation = PharaohScepterPresentation.started(player, spell, rank);
    return animation == null ? original : Optional.of(animation);
  }
}
