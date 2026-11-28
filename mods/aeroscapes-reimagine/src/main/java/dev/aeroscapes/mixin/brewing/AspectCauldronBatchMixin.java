package dev.aeroscapes.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.brewing.BrewingAttribution;
import dev.aeroscapes.brewing.BrewingProgression;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AspectCauldronBlockEntity.class, remap = false)
abstract class AspectCauldronBatchMixin implements BrewingAttribution.AspectCauldron {
  @Unique private static final String aeroscapes$PREPARER = "aeroscapes_aspect_preparer";

  @Unique @Nullable private UUID aeroscapes$preparer;

  @Override
  public void aeroscapes$recordExperiment(ServerPlayer player) {
    aeroscapes$preparer = player.getUUID();
    ((AspectCauldronBlockEntity) (Object) this).setChanged();
  }

  @Override
  public void aeroscapes$creditExperiment(ServerLevel level) {
    if (aeroscapes$preparer == null) return;
    var player = level.getServer().getPlayerList().getPlayer(aeroscapes$preparer);
    aeroscapes$preparer = null;
    ((AspectCauldronBlockEntity) (Object) this).setChanged();
    if (player != null) BrewingProgression.award(player);
  }

  @WrapOperation(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnezerx/aspectalchemy/block/entity/AspectCauldronBlockEntity;addIngredient(Lnet/minecraft/world/item/ItemStack;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$rejectUnattributedIngredient(
      AspectCauldronBlockEntity cauldron, ItemStack ingredient, Operation<Boolean> original) {
    return false;
  }

  @Inject(method = "clearInventory", at = @At("HEAD"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$clearBatch(CallbackInfo callback) {
    aeroscapes$preparer = null;
  }

  @Inject(method = "loadAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$loadBatch(
      CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo callback) {
    aeroscapes$preparer =
        tag.hasUUID(aeroscapes$PREPARER) ? tag.getUUID(aeroscapes$PREPARER) : null;
  }

  @Inject(method = "saveAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$saveBatch(
      CompoundTag tag, HolderLookup.Provider lookup, CallbackInfo callback) {
    if (aeroscapes$preparer != null) tag.putUUID(aeroscapes$PREPARER, aeroscapes$preparer);
  }
}
