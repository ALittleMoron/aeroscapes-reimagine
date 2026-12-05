package dev.aeroscapes.mixin.progression;

import dev.aeroscapes.progression.ProgressionBridge;
import harmonised.pmmo.client.utils.ClientUtils;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientUtils.class, remap = false)
abstract class ProjectMmoSkillNoticeMixin {
  @Inject(method = "sendLevelUpUnlocks", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$replacePracticeChat(
      String skill, long before, long after, CallbackInfo ci) {
    if (ModList.get().isLoaded("puffish_skills") && ProgressionBridge.hasPracticeNotice(skill))
      ci.cancel();
  }
}
