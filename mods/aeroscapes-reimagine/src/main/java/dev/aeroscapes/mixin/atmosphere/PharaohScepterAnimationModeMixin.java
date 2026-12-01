package dev.aeroscapes.mixin.atmosphere;

import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.atmosphere.PharaohScepterPresentation;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import io.redspace.ironsspellbooks.render.animation.AnimationHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = AnimationHelper.class, remap = false)
abstract class PharaohScepterAnimationModeMixin {
  @ModifyArg(
      method = "animatePlayerStart",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lio/redspace/ironsspellbooks/render/animation/AnimationHelper$2;setFirstPersonMode(Ldev/kosmx/playerAnim/api/firstPerson/FirstPersonMode;)Ldev/kosmx/playerAnim/api/layered/KeyframeAnimationPlayer;",
              ordinal = 0))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static FirstPersonMode aeroscapes$keepPunchyHands(
      FirstPersonMode original,
      @Local(argsOnly = true) Player player,
      @Local(argsOnly = true) ResourceLocation animation) {
    return PharaohScepterPresentation.punchyOwnsFirstPerson(player, animation)
        ? FirstPersonMode.DISABLED
        : original;
  }
}
