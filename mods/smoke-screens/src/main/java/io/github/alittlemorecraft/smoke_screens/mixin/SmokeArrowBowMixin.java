package io.github.alittlemorecraft.smoke_screens.mixin;

import io.github.alittlemorecraft.smoke_screens.SmokeArrows;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileWeaponItem.class)
abstract class SmokeArrowBowMixin {
  @Inject(
      method =
          "getAllSupportedProjectiles(Lnet/minecraft/world/item/ItemStack;)Ljava/util/function/Predicate;",
      at = @At("RETURN"),
      cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$acceptSmokeArrow(
      ItemStack weapon, CallbackInfoReturnable<Predicate<ItemStack>> callback) {
    // Adding the item to the shared arrows tag would also load it into crossbows.
    if (weapon.is(Items.BOW)) {
      callback.setReturnValue(callback.getReturnValue().or(SmokeArrows::isCraftedSmoke));
    }
  }
}
