package dev.aeroscapes.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.aeroscapes.brewing.BrewingAttribution;
import dev.aeroscapes.brewing.BrewingProgression;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractContainerMenu.class)
abstract class BrewingStandMenuPracticeMixin {
  @WrapMethod(method = "clicked")
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$recordInputs(
      int slot, int button, ClickType click, Player player, Operation<Void> original) {
    if (player instanceof ServerPlayer actor
        && (Object) this instanceof BrewingStandMenu menu
        && menu.getSlot(0).container instanceof BrewingAttribution.Stand source) {
      var stand = menu.getSlot(0).container;
      var before = BrewingAttribution.snapshot(stand);
      original.call(slot, button, click, player);
      if (!source.aeroscapes$brewAttribution().record(actor, stand, before)) return;
      var recipes = player.level().potionBrewing();
      var ingredient = stand.getItem(BrewingAttribution.INGREDIENT);
      for (int index = 0; index < BrewingAttribution.INGREDIENT; index++) {
        var input = stand.getItem(index);
        var output = recipes.mix(ingredient, input);
        if (ItemStack.matches(input, output)) continue;
        if (BrewingProgression.canBrew(actor, output)) continue;
        player.displayClientMessage(BrewingProgression.requirement(output), true);
        break;
      }
    } else {
      original.call(slot, button, click, player);
    }
  }
}
