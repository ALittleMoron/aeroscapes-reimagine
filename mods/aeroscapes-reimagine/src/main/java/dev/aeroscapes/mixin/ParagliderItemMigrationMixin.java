package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.Codec;
import dev.aeroscapes.movement.ParagliderSaveMigration;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class ParagliderItemMigrationMixin {
  @ModifyExpressionValue(
      method = "<clinit>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/mojang/serialization/Codec;lazyInitialized(Ljava/util/function/Supplier;)Lcom/mojang/serialization/Codec;"),
      require = 2)
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin hooks both persistent stack codecs.
  private static Codec<ItemStack> aeroscapes$readLegacyStack(Codec<ItemStack> vanilla) {
    return ParagliderSaveMigration.migrateItems(vanilla);
  }
}
