package dev.aeroscapes.mixin.magic;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(
    targets = "io.redspace.ironsspellbooks.player.AdditionalWanderingTrades$RandomCurioTrade",
    remap = false)
abstract class IronCurioTradeMixin {
  @ModifyReturnValue(
      method =
          "lambda$new$0(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/item/trading/MerchantOffer;",
      at = @At("RETURN"),
      require = 2,
      allow = 2)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static MerchantOffer aeroscapes$skipEmptyCurioOffer(MerchantOffer offer) {
    // The loot function can return an empty stack, which the merchant codec cannot save.
    return offer != null && offer.getResult().isEmpty() ? null : offer;
  }
}
