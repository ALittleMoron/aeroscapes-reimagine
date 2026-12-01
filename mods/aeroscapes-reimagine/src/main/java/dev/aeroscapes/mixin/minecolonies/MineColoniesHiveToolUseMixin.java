package dev.aeroscapes.mixin.minecolonies;

import dev.aeroscapes.atmosphere.MineColoniesWorkPresentation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.minecolonies.core.items.ItemScepterBeekeeper", remap = false)
public abstract class MineColoniesHiveToolUseMixin {
  @Inject(
      method = "useOn",
      at = {
        @At(
            value = "INVOKE",
            target =
                "Lcom/minecolonies/core/colony/buildings/workerbuildings/BuildingBeekeeper;addHive(Lnet/minecraft/core/BlockPos;)V",
            shift = At.Shift.AFTER),
        @At(
            value = "INVOKE",
            target =
                "Lcom/minecolonies/core/colony/buildings/workerbuildings/BuildingBeekeeper;removeHive(Lnet/minecraft/core/BlockPos;)V",
            shift = At.Shift.AFTER)
      },
      require = 2,
      expect = 2)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$assignHive(
      UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
    MineColoniesWorkPresentation.worked(context.getPlayer(), context.getHand());
  }
}
