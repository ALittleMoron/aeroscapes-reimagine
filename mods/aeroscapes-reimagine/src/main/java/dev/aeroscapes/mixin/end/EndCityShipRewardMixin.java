package dev.aeroscapes.mixin.end;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.end.EndExpeditionCache;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EndCityPieces.EndCityPiece.class)
abstract class EndCityShipRewardMixin {
  @WrapOperation(
      method = "handleDataMarker",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;Z)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$replaceShipElytra(
      ItemFrame frame, ItemStack wings, boolean updateNeighbours, Operation<Void> original) {
    original.call(frame, EndExpeditionCache.atFrame(frame), updateNeighbours);
  }
}
