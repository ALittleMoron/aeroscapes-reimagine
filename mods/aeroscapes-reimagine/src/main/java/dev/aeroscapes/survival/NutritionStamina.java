package dev.aeroscapes.survival;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.fml.ModList;
import tictim.paraglider.api.stamina.Stamina;
import tictim.paraglider.contents.Contents;

final class NutritionStamina {
  static final int CAPACITY_PERCENT = 20;
  private static final int EXPENDITURE_PERCENT = 20;
  private static final AttributeModifier CAPACITY =
      new AttributeModifier(
          ResourceLocation.parse("aeroscapes_reimagine:nutrition_stamina_capacity"),
          -CAPACITY_PERCENT / 100.0,
          AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
  private static final AttributeModifier EXPENDITURE =
      new AttributeModifier(
          ResourceLocation.parse("aeroscapes_reimagine:nutrition_stamina_expenditure"),
          -EXPENDITURE_PERCENT / 100.0,
          AttributeModifier.Operation.ADD_VALUE);

  private NutritionStamina() {}

  static void update(ServerPlayer player, int deficient) {
    if (!ModList.get().isLoaded("paraglider")) return;
    var contents = Contents.get();
    var capacity = player.getAttribute(contents.maxStamina());
    setModifier(capacity, CAPACITY, deficient >= NutritionDeficits.MOVEMENT_TIER);
    setModifier(
        player.getAttribute(contents.staminaEfficiency()),
        EXPENDITURE,
        deficient >= NutritionDeficits.MINING_TIER);
    if (capacity != null) {
      var stamina = Stamina.get(player);
      if (stamina.stamina() > stamina.maxStamina()) stamina.setStamina(stamina.maxStamina());
    }
  }

  private static void setModifier(
      AttributeInstance attribute, AttributeModifier modifier, boolean enabled) {
    if (attribute == null) return;
    if (enabled && modifier.equals(attribute.getModifier(modifier.id()))) return;
    attribute.removeModifier(modifier.id());
    if (enabled) attribute.addTransientModifier(modifier);
  }
}
