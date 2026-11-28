package dev.aeroscapes.brewing;

import dev.aeroscapes.equipment.combat.Poisoner;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

public final class BrewingRecipes {
  private BrewingRecipes() {}

  public static int mastery(ItemStack result) {
    return mastery(result.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY));
  }

  public static int mastery(PotionContents contents) {
    if (Poisoner.isLongSplash(contents)) return 2;
    return contents
        .potion()
        .flatMap(potion -> potion.unwrapKey())
        .map(key -> key.location())
        .filter(id -> id.getNamespace().equals("minecraft"))
        .map(
            id -> id.getPath().startsWith("long_") ? 1 : id.getPath().startsWith("strong_") ? 2 : 0)
        .orElse(0);
  }

  public static boolean isFinishedPotion(ItemStack stack) {
    return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).hasEffects();
  }
}
