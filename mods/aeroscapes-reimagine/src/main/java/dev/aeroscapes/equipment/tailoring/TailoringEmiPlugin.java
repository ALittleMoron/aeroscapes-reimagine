package dev.aeroscapes.equipment.tailoring;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.Comparison;
import net.minecraft.core.component.DataComponents;

@EmiEntrypoint
public final class TailoringEmiPlugin implements EmiPlugin {
  @Override
  public void register(EmiRegistry registry) {
    // The sewing ingredient requires this component and accepts other components, such as a custom
    // name.
    var pattern =
        Comparison.compareData(stack -> stack.getItemStack().get(DataComponents.CUSTOM_DATA));
    registry.setDefaultComparison(Tailoring.CUT_CLOTH.get(), pattern);
    registry.setDefaultComparison(Tailoring.CUT_LEATHER.get(), pattern);
  }
}
