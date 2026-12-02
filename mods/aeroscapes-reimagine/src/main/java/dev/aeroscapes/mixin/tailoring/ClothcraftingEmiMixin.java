package dev.aeroscapes.mixin.tailoring;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xox.labvorty.weaversparadise.init.WeaversParadiseItems;

@Pseudo
@Mixin(targets = "xox.labvorty.weaversparadise.compat.emi.ClothcraftingEMIRecipe", remap = false)
abstract class ClothcraftingEmiMixin {
  @Shadow @Final private ResourceLocation id;

  @Inject(method = "getInputs", at = @At("RETURN"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$includeNeedle(CallbackInfoReturnable<List<EmiIngredient>> callback) {
    if (!aeroscapes$garment()) return;
    var inputs = new ArrayList<>(callback.getReturnValue());
    inputs.add(EmiStack.of(WeaversParadiseItems.NEEDLE_WITH_THREAD.get()));
    callback.setReturnValue(List.copyOf(inputs));
  }

  @Inject(method = "addWidgets", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$showNeedle(WidgetHolder widgets, CallbackInfo callback) {
    if (aeroscapes$garment()) {
      widgets.addSlot(EmiStack.of(WeaversParadiseItems.NEEDLE_WITH_THREAD.get()), 69, 0);
    }
  }

  @Unique
  private boolean aeroscapes$garment() {
    return id.getNamespace().equals("aeroscapes_reimagine") && id.getPath().contains("tailoring/");
  }
}
