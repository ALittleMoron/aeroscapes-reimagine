package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.races.ClassProgression;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class PoisonCoating {
  public static final TagKey<Item> DAGGERS =
      TagKey.create(
          Registries.ITEM, ResourceLocation.parse("aeroscapes_reimagine:poisoner_daggers"));
  private static final String COATING_KEY = "aeroscapes_reimagine:poison_coating";

  private PoisonCoating() {}

  public static boolean coated(ItemStack item) {
    return item.is(DAGGERS)
        && item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(COATING_KEY);
  }

  public static boolean change(ItemStack dagger, boolean apply) {
    if (!dagger.is(DAGGERS) || apply == coated(dagger)) return false;
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        dagger,
        data -> {
          if (apply) data.putBoolean(COATING_KEY, true);
          else data.remove(COATING_KEY);
        });
    return true;
  }

  static void interact(PlayerInteractEvent.RightClickItem event) {
    var player = event.getEntity();
    var dagger = event.getItemStack();
    if (event.getHand() != InteractionHand.MAIN_HAND
        || !player.isShiftKeyDown()
        || !dagger.is(DAGGERS)
        || player.isSpectator()) return;
    var other = InteractionHand.OFF_HAND;
    var reagent = player.getItemInHand(other);
    boolean poison = reagent.is(Items.SPIDER_EYE);
    boolean rinse =
        reagent.is(Items.POTION)
            && reagent
                .getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                .is(Potions.WATER);
    if (!poison && !rinse) return;
    if (poison == coated(dagger)) {
      event.setCancellationResult(InteractionResult.CONSUME);
      event.setCanceled(true);
      return;
    }
    if (!player.level().isClientSide()
        && poison
        && !player.hasInfiniteMaterials()
        && !ClassProgression.hasTalent(player, Poisoner.COATING)) {
      player.displayClientMessage(
          Component.translatable("aeroscapes_reimagine.poisoner.coating_required"), true);
      event.setCancellationResult(InteractionResult.FAIL);
      event.setCanceled(true);
      return;
    }
    if (!player.level().isClientSide() && change(dagger, poison)) {
      if (!player.hasInfiniteMaterials()) {
        reagent.shrink(1);
        if (rinse) {
          var bottle = new ItemStack(Items.GLASS_BOTTLE);
          if (reagent.isEmpty()) player.setItemInHand(other, bottle);
          else player.getInventory().placeItemBackInInventory(bottle);
        }
      }
      player.displayClientMessage(
          Component.translatable(
              poison
                  ? "aeroscapes_reimagine.poisoner.coated"
                  : "aeroscapes_reimagine.poisoner.cleaned"),
          true);
    }
    event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide()));
    event.setCanceled(true);
  }

  static void tooltip(ItemTooltipEvent event) {
    if (coated(event.getItemStack()))
      event.getToolTip().add(Component.translatable("aeroscapes_reimagine.poisoner.coated"));
  }
}
