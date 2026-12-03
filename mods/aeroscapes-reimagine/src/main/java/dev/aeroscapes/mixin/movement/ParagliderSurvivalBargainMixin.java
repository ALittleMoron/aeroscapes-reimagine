package dev.aeroscapes.mixin.movement;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.aeroscapes.progression.SurvivalProgression;
import dev.aeroscapes.progression.SurvivalStatues;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tictim.paraglider.api.bargain.BargainPreview;
import tictim.paraglider.api.bargain.BargainResult;
import tictim.paraglider.contents.Contents;
import tictim.paraglider.contents.recipe.SimpleBargain;
import tictim.paraglider.contents.recipe.preview.ItemPreview;

@Mixin(value = SimpleBargain.class, remap = false)
abstract class ParagliderSurvivalBargainMixin {
  @Shadow
  public abstract Set<String> getUserTags();

  @Inject(method = "previewOffers", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin calls the native preview hook.
  private void aeroscapes$experiencePreview(CallbackInfoReturnable<List<BargainPreview<?>>> cir) {
    if (!getUserTags().contains(SurvivalStatues.EXCHANGE_TAG)) return;
    var icon = new ItemStack(Items.EXPERIENCE_BOTTLE);
    icon.set(
        DataComponents.CUSTOM_NAME,
        Component.translatable(
            "aeroscapes_reimagine.survival.statue.experience", SurvivalStatues.DISCOVERY_XP));
    cir.setReturnValue(List.of(new ItemPreview(List.of(icon), 1)));
  }

  @WrapMethod(method = "bargain")
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin wraps the native transaction.
  private BargainResult aeroscapes$awardDiscovery(
      Player player, boolean simulate, Operation<BargainResult> original) {
    if (!getUserTags().contains(SurvivalStatues.EXCHANGE_TAG)) {
      return original.call(player, simulate);
    }
    if (!(player instanceof ServerPlayer server)
        || !SurvivalProgression.canAwardDiscovery(server)) {
      return BargainResult.fail(SurvivalStatues.CEILING_REASON);
    }
    var result = original.call(player, simulate);
    if (simulate
        || !result.isSuccess()
        || SurvivalProgression.awardDiscovery(server, SurvivalStatues.DISCOVERY_XP)) {
      return result;
    }
    server.getInventory().placeItemBackInInventory(new ItemStack(Contents.get().spiritOrb(), 4));
    return BargainResult.fail(SurvivalStatues.CEILING_REASON);
  }
}
