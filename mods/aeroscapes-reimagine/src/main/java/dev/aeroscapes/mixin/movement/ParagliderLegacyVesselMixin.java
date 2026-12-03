package dev.aeroscapes.mixin.movement;

import dev.aeroscapes.progression.SurvivalStatues;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tictim.paraglider.contents.item.AntiVesselItem;
import tictim.paraglider.contents.item.VesselItem;

@Mixin(
    value = {VesselItem.class, AntiVesselItem.class},
    remap = false)
abstract class ParagliderLegacyVesselMixin {
  @Inject(method = "use", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin calls the native item-use hook.
  private void aeroscapes$retirePermanentItems(
      Level level,
      Player player,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
    if (SurvivalStatues.replacedVessels()) {
      cir.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
    }
  }
}
