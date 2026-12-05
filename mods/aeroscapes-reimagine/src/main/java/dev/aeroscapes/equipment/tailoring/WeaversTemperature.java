package dev.aeroscapes.equipment.tailoring;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;

final class WeaversTemperature {
  private WeaversTemperature() {}

  static void scopeHeadModifiers(CurioAttributeModifierEvent event) {
    var slot = event.getSlotContext();
    if (!slot.identifier().equals("head") || slot.cosmetic()) return;

    var item = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
    if (!item.getNamespace().equals("weaversparadise")) return;

    // Legendary Survival Overhaul uses the same ID for identical hats in either head slot.
    for (var entry : List.copyOf(event.getModifiers().entries())) {
      var attribute = entry.getKey();
      var key = attribute.unwrapKey().orElse(null);
      if (key == null || !key.location().getNamespace().equals("legendarysurvivaloverhaul"))
        continue;

      var modifier = entry.getValue();
      if (!modifier.id().equals(item.withSuffix("_" + key.location().getPath()))) continue;

      event.removeModifier(attribute, modifier);
      event.addModifier(
          attribute,
          new AttributeModifier(
              modifier.id().withSuffix("/head_" + slot.index()),
              modifier.amount(),
              modifier.operation()));
    }
  }
}
