package dev.aeroscapes.mixin.tailoring;

import dev.aeroscapes.equipment.tailoring.TailoringOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "xox.labvorty.weaversparadise.blocks.ClothcraftingStation", remap = false)
abstract class ClothcraftingStationDropsMixin {
  @Inject(method = "onRemove", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$dropFinishedOrder(
      BlockState state,
      Level level,
      BlockPos pos,
      BlockState replacement,
      boolean moving,
      CallbackInfo callback) {
    if (level.isClientSide()
        || state.is(replacement.getBlock())
        || !(level.getBlockEntity(pos) instanceof TailoringOrder.Storage storage)) return;
    var order = storage.aeroscapes$order();
    if (order == null) return;
    storage.aeroscapes$order(null);
    for (var item : order.outputs()) {
      var drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, item);
      drop.setTarget(order.owner());
      drop.setDefaultPickUpDelay();
      level.addFreshEntity(drop);
    }
  }
}
