package dev.aeroscapes.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.brewing.BrewingAttribution;
import dev.aeroscapes.brewing.BrewingProgression;
import dev.aeroscapes.brewing.BrewingRecipes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingStandPracticeMixin implements BrewingAttribution.Stand {
  @Shadow int brewTime;

  @Unique private final BrewingAttribution aeroscapes$attribution = new BrewingAttribution();

  @Override
  public BrewingAttribution aeroscapes$brewAttribution() {
    return aeroscapes$attribution;
  }

  @WrapOperation(
      method = "serverTick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/entity/BrewingStandBlockEntity;isBrewable(Lnet/minecraft/world/item/alchemy/PotionBrewing;Lnet/minecraft/core/NonNullList;)Z"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static boolean aeroscapes$checkMastery(
      PotionBrewing recipes,
      NonNullList<ItemStack> inventory,
      Operation<Boolean> original,
      @Local(argsOnly = true) Level level,
      @Local(argsOnly = true) BrewingStandBlockEntity stand) {
    if (!original.call(recipes, inventory)) return false;
    if (!(level instanceof ServerLevel serverLevel)) return true;
    var mixin = (BrewingStandPracticeMixin) (Object) stand;
    if (mixin.brewTime > 1) return true;
    var actor = mixin.aeroscapes$attribution.actor(serverLevel, inventory);
    var ingredient = inventory.get(BrewingAttribution.INGREDIENT);
    for (int slot = 0; slot < BrewingAttribution.INGREDIENT; slot++) {
      var input = inventory.get(slot);
      var output = recipes.mix(ingredient, input);
      if (!ItemStack.matches(input, output) && !BrewingProgression.canBrew(actor, output)) {
        return false;
      }
    }
    return true;
  }

  @WrapOperation(
      method = "serverTick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/entity/BrewingStandBlockEntity;doBrew(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/NonNullList;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$practiceAtBrew(
      Level level,
      BlockPos pos,
      NonNullList<ItemStack> inventory,
      Operation<Void> original,
      @Local(argsOnly = true) BrewingStandBlockEntity stand) {
    var attribution = ((BrewingAttribution.Stand) stand).aeroscapes$brewAttribution();
    var actor =
        level instanceof ServerLevel serverLevel ? attribution.actor(serverLevel, inventory) : null;
    List<ItemStack> before = actor == null ? List.of() : BrewingAttribution.snapshot(stand);
    original.call(level, pos, inventory);
    attribution.clear();
    if (actor == null
        || ItemStack.matches(
            before.get(BrewingAttribution.INGREDIENT),
            inventory.get(BrewingAttribution.INGREDIENT))) return;
    for (int slot = 0; slot < BrewingAttribution.INGREDIENT; slot++) {
      var output = inventory.get(slot);
      if (!ItemStack.matches(before.get(slot), output) && BrewingRecipes.isFinishedPotion(output)) {
        BrewingProgression.award(actor);
        return;
      }
    }
  }

  @Inject(method = "saveAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$saveClaim(
      CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callback) {
    aeroscapes$attribution.save(tag, registries);
  }

  @Inject(method = "loadAdditional", at = @At("TAIL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$loadClaim(
      CompoundTag tag, HolderLookup.Provider registries, CallbackInfo callback) {
    aeroscapes$attribution.load(tag, registries);
  }
}
