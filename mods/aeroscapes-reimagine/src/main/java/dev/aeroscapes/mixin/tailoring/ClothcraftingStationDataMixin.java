package dev.aeroscapes.mixin.tailoring;

import dev.aeroscapes.equipment.tailoring.Tailoring;
import dev.aeroscapes.equipment.tailoring.TailoringOrder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "xox.labvorty.weaversparadise.blocks.entities.ClothcraftingStationBlockEntity",
    remap = false)
abstract class ClothcraftingStationDataMixin implements TailoringOrder.Storage {
  @Unique private static final String ORDER_TAG = "AeroscapesTailoringOrder";
  @Unique private TailoringOrder aeroscapes$order;
  @Unique private Tailoring.Session aeroscapes$session;

  @Override
  public Tailoring.Session aeroscapes$session() {
    return aeroscapes$session;
  }

  @Override
  public void aeroscapes$session(Tailoring.Session session) {
    aeroscapes$session = session;
  }

  @Override
  public TailoringOrder aeroscapes$order() {
    return aeroscapes$order;
  }

  @Override
  public void aeroscapes$order(TailoringOrder order) {
    aeroscapes$order = order;
    ((BlockEntity) (Object) this).setChanged();
  }

  @Inject(method = "loadAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$loadOrder(
      CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callback) {
    aeroscapes$order = TailoringOrder.load(tag.getCompound(ORDER_TAG), registries);
  }

  @Inject(method = "saveAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$saveOrder(
      CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callback) {
    if (aeroscapes$order != null) tag.put(ORDER_TAG, aeroscapes$order.save(registries));
  }
}
