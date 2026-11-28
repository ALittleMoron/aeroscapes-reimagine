package dev.aeroscapes.mixin.agriculture;

import com.agricraft.agricraft.common.neoforge.lootmodifier.GrassLootModifier;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GrassLootModifier.class, remap = false)
abstract class GrassSeedDropMixin {
  @WrapOperation(
      method = "doApply",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/agricraft/agricraft/common/neoforge/lootmodifier/GrassLootModifier$Entry;generateSeed(Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private ItemStack aeroscapes$useOrdinaryWildWheat(
      GrassLootModifier.Entry entry,
      RandomSource random,
      RegistryAccess registries,
      Operation<ItemStack> original) {
    ItemStack seed = original.call(entry, random, registries);
    if (!seed.isEmpty()
        && entry.plantId().equals(ResourceLocation.withDefaultNamespace("wheat"))
        && entry.minStat() == 1
        && entry.maxStat() == 1) {
      return new ItemStack(Items.WHEAT_SEEDS, seed.getCount());
    }
    return seed;
  }
}
