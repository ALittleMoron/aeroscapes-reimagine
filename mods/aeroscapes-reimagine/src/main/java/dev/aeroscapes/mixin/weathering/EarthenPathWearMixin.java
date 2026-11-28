package dev.aeroscapes.mixin.weathering;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.weathering.EarthenPathWear;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EarthenPathWearMixin {
  @WrapOperation(
      method = "move",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/Block;stepOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$wearWhileWalking(
      Block block,
      Level level,
      BlockPos position,
      BlockState state,
      Entity entity,
      Operation<Void> original,
      @Local(ordinal = 1) Vec3 actualMovement) {
    original.call(block, level, position, state, entity);
    if (entity instanceof ServerPlayer player
        && level instanceof ServerLevel serverLevel
        && player.getAbilities().mayBuild
        && !player.isPassenger()
        && actualMovement.horizontalDistanceSqr() > 1.0E-7) {
      EarthenPathWear.step(serverLevel, position, state, player);
    }
  }
}
