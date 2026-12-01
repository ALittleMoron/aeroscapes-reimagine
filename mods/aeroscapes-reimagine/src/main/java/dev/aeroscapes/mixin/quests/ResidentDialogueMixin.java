package dev.aeroscapes.mixin.quests;

import dev.aeroscapes.quests.errands.ResidentQuests;
import dev.otectus.mcaquests.compat.mca.McaHandles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.conczin.mca.entity.interaction.EntityCommandHandler", remap = false)
public abstract class ResidentDialogueMixin {
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  @Inject(
      method =
          "interactAt(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;"
              + "Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
      at = @At("RETURN"),
      remap = false)
  private void aeroscapes$residentDialogue(
      Player player,
      Vec3 position,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResult> cir) {
    if (player instanceof ServerPlayer residentPlayer
        && hand == InteractionHand.MAIN_HAND
        && cir.getReturnValue().consumesAction()
        && ModList.get().isLoaded("mcaquests")) {
      var villager = McaHandles.commandHandlerEntity(this);
      if (villager != null) ResidentQuests.conversed(residentPlayer, villager);
    }
  }

  @Pseudo
  @Mixin(
      targets = "net.conczin.mca.entity.interaction.VillagerCommandHandler",
      priority = 1100,
      remap = false)
  public abstract static class Gift {
    @SuppressWarnings("PMD.UnusedPrivateMethod")
    @Inject(method = "handle", at = @At("HEAD"), remap = false)
    private void aeroscapes$readGift(
        ServerPlayer player, String command, CallbackInfoReturnable<Boolean> cir) {
      if ("gift".equals(command)
          && ModList.get().isLoaded("mcaquests")
          && McaHandles.commandHandlerInteractingPlayer(this) == player) {
        ResidentQuests.inspectRemedy(player, McaHandles.commandHandlerEntity(this));
      }
    }

    @SuppressWarnings("PMD.UnusedPrivateMethod")
    @Inject(method = "handle", at = @At("RETURN"), remap = false)
    private void aeroscapes$confirmGift(
        ServerPlayer player, String command, CallbackInfoReturnable<Boolean> cir) {
      if ("gift".equals(command) && ModList.get().isLoaded("mcaquests")) {
        ResidentQuests.confirmRemedy(player);
      }
    }
  }

  @Pseudo
  @Mixin(
      targets = "com.aetherianartificer.townstead.compat.farmersdelight.CookWorkTask",
      remap = false)
  public abstract static class Cook {
    @SuppressWarnings("PMD.UnusedPrivateMethod")
    @Inject(method = "awardProductionXp", at = @At("RETURN"), remap = false)
    private void aeroscapes$observeProduction(
        ServerLevel level, @Coerce Object resident, long time, CallbackInfo ci) {
      if (resident instanceof Entity worker && ModList.get().isLoaded("mcaquests")) {
        ResidentQuests.kitchenWorked(level, worker);
      }
    }
  }
}
