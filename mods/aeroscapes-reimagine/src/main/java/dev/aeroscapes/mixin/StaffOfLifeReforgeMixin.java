package dev.aeroscapes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.equipment.ReforgeProfiles;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.conczin.mca.item.StaffOfLifeItem", remap = false)
abstract class StaffOfLifeReforgeMixin {
  @WrapOperation(
      method = "useOn",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;Ljava/util/function/Consumer;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$preserveUseOnSuccessfulResurrection(
      ItemStack stack,
      int amount,
      ServerLevel level,
      ServerPlayer player,
      Consumer<Item> onBreak,
      Operation<Void> original) {
    float chance =
        switch (ReforgeProfiles.basePath(stack)) {
          case "life_staff_fine" -> 0.10F;
          case "life_staff_exceptional" -> 0.15F;
          case "life_staff_epic" -> 0.20F;
          case "life_staff_legendary" -> 0.25F;
          default -> 0.0F;
        };
    if (chance == 0 || player.getRandom().nextFloat() >= chance)
      original.call(stack, amount, level, player, onBreak);
  }
}
