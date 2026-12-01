package dev.aeroscapes.mixin.minecolonies;

import dev.aeroscapes.magic.PharaohScepter;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.minecolonies.core.items.ItemPharaoScepter", remap = false)
abstract class PharaohScepterCastMixin extends BowItem {
  protected PharaohScepterCastMixin(Item.Properties properties) {
    super(properties);
  }

  @Inject(method = "use", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$castFromHand(
      Level level,
      Player player,
      InteractionHand hand,
      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> callback) {
    var stack = player.getItemInHand(hand);
    boolean used =
        level.isClientSide()
            || player instanceof ServerPlayer server && PharaohScepter.start(server, hand);
    callback.setReturnValue(
        used ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack));
  }

  @Override
  public UseAnim getUseAnimation(ItemStack stack) {
    return UseAnim.NONE;
  }

  @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$ignoreBowRelease(
      ItemStack stack, Level level, LivingEntity user, int timeLeft, CallbackInfo callback) {
    callback.cancel();
  }
}
