package dev.aeroscapes.survival;

import io.github.alittlemorecraft.endurance.movement.StaminaReserve;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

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
    setModifiers(
        player,
        deficient >= NutritionDeficits.MOVEMENT_TIER,
        deficient >= NutritionDeficits.MINING_TIER);
    var stamina = StaminaReserve.get(player);
    if (stamina.stamina() > stamina.maxStamina()) stamina.setStamina(stamina.maxStamina());
  }

  static void restore(PlayerEvent.PlayerLoggedInEvent event) {
    if (!(event.getEntity() instanceof ServerPlayer player)) return;
    // The tier effects persist, but their stamina modifiers are transient.
    setModifiers(
        player,
        player.hasEffect(NutritionDeficits.MOVEMENT),
        player.hasEffect(NutritionDeficits.MINING));
  }

  private static void setModifiers(
      ServerPlayer player, boolean capacityPenalty, boolean expenditurePenalty) {
    setModifier(player.getAttribute(StaminaReserve.MAX_STAMINA), CAPACITY, capacityPenalty);
    setModifier(player.getAttribute(StaminaReserve.EFFICIENCY), EXPENDITURE, expenditurePenalty);
  }

  private static void setModifier(
      AttributeInstance attribute, AttributeModifier modifier, boolean enabled) {
    if (attribute == null) return;
    if (enabled && modifier.equals(attribute.getModifier(modifier.id()))) return;
    attribute.removeModifier(modifier.id());
    if (enabled) attribute.addTransientModifier(modifier);
  }
}
