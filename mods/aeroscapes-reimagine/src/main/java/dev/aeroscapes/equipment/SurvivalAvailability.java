package dev.aeroscapes.equipment;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine", value = Dist.CLIENT)
public final class SurvivalAvailability {
  public static final TagKey<Item> UNAVAILABLE =
      TagKey.create(
          Registries.ITEM,
          ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "unavailable_in_survival"));

  public static final TagKey<Item> OPERATOR_TOOLS =
      TagKey.create(
          Registries.ITEM,
          ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "operator_tools"));

  private SurvivalAvailability() {}

  public static Component unavailable() {
    return Component.translatable("aeroscapes_reimagine.acquisition.unavailable")
        .withStyle(ChatFormatting.GRAY);
  }

  public static Component operatorTool() {
    return Component.translatable("aeroscapes_reimagine.acquisition.operator_tool")
        .withStyle(ChatFormatting.GRAY);
  }

  @SubscribeEvent
  public static void tooltip(ItemTooltipEvent event) {
    if (event.getItemStack().is(OPERATOR_TOOLS)) {
      event.getToolTip().add(operatorTool());
    } else if (event.getItemStack().is(UNAVAILABLE)) {
      event.getToolTip().add(unavailable());
    }
  }
}
