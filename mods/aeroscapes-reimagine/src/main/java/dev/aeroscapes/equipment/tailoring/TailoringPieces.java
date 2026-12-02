package dev.aeroscapes.equipment.tailoring;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

final class TailoringPieces extends Item {
  TailoringPieces(Properties properties) {
    super(properties);
  }

  @Override
  public Component getName(ItemStack stack) {
    var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    String pattern = data.getString("pattern");
    int namespace = pattern.indexOf('/');
    if (namespace < 0) return super.getName(stack);
    var id =
        ResourceLocation.tryParse(
            pattern.substring(0, namespace) + ":" + pattern.substring(namespace + 1));
    if (id == null) return super.getName(stack);
    return BuiltInRegistries.ITEM
        .getOptional(id)
        .map(
            item ->
                Component.translatable(
                    "aeroscapes_reimagine.tailoring.pieces_for", item.getDescription()))
        .orElseGet(() -> super.getName(stack).copy());
  }
}
