package dev.aeroscapes.mixin.reforge.endurance;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.aeroscapes.movement.EnduranceHookReforge;
import dev.aeroscapes.movement.HookReforgeBonuses;
import io.github.alittlemorecraft.endurance.hook.HookItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HookItem.class, remap = false)
abstract class EnduranceHookItemMixin {
  @ModifyReturnValue(
      method =
          "range(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/HolderLookup$Provider;)I",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private int aeroscapes$range(int range, ItemStack stack, HolderLookup.Provider registries) {
    return range + HookReforgeBonuses.of(stack).range();
  }

  @ModifyReturnValue(method = "reelSpeed", at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private float aeroscapes$wind(float speed, ItemStack stack, Level level) {
    return speed * EnduranceHookReforge.reelMultiplier(stack, true);
  }

  @Inject(method = "appendHoverText", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$showBonuses(
      ItemStack stack,
      Item.TooltipContext context,
      List<Component> tooltip,
      TooltipFlag flag,
      CallbackInfo callback) {
    var bonuses = HookReforgeBonuses.of(stack);
    if (bonuses.range() > 0) {
      tooltip.add(aeroscapes$bonus("hook_range_bonus", bonuses.range()));
      tooltip.add(aeroscapes$bonus("hook_wear_saving", bonuses.wearSaving()));
      tooltip.add(aeroscapes$bonus("hook_hunger_saving", bonuses.hungerSaving()));
    }
    int up = EnduranceHookReforge.reelBonus(stack, true);
    int down = EnduranceHookReforge.reelBonus(stack, false);
    if (up == 0 && down == 0) return;
    var line =
        up == down
            ? Component.translatable(
                "aeroscapes_reimagine.equipment.hook_reeling_speed", aeroscapes$signed(up))
            : Component.translatable(
                "aeroscapes_reimagine.equipment.hook_direction_speed",
                aeroscapes$signed(up),
                aeroscapes$signed(down));
    tooltip.add(line.withStyle(up > 0 ? ChatFormatting.BLUE : ChatFormatting.RED));
  }

  @Unique
  private static Component aeroscapes$bonus(String key, int bonus) {
    return Component.translatable("aeroscapes_reimagine.equipment." + key, bonus)
        .withStyle(ChatFormatting.BLUE);
  }

  @Unique
  private static String aeroscapes$signed(int bonus) {
    return bonus > 0 ? "+" + bonus : Integer.toString(bonus);
  }
}
