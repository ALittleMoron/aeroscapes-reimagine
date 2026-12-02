package dev.aeroscapes.mixin.tailoring;

import dev.aeroscapes.equipment.tailoring.TailoringNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "xox.labvorty.weaversparadise.gui.menu.ClothcraftingMenu", remap = false)
abstract class ClothcraftingMenuMixin implements TailoringNetwork.ClientStatus {
  @Unique private TailoringNetwork.Status aeroscapes$status;

  @Override
  public TailoringNetwork.Status aeroscapes$tailoringStatus() {
    return aeroscapes$status;
  }

  @Override
  public void aeroscapes$updateTailoring(TailoringNetwork.Status status) {
    aeroscapes$status = status;
  }
}
