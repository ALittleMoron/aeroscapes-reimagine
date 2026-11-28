package dev.aeroscapes.mixin.agriculture;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.teamtea.eclipticseasons.common.core.crop.CropGrowthHandler;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.teamtea.eclipticseasons.common.core.crop.CropGrowthHandler", remap = false)
abstract class EclipticCropChanceMixin {
  @ModifyExpressionValue(
      method =
          "beforeCropGrowUp(Lnet/neoforged/bus/api/Event;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/teamtea/eclipticseasons/common/core/crop/CropGrowthHandler;getGrowChance(Lnet/neoforged/bus/api/Event;Lcom/teamtea/eclipticseasons/api/data/crop/GrowParameter;)F"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static float aeroscapes$zeroChance(float chance) {
    // The provider compares chance * 1000 >= roll, so even a zero chance accepts roll zero.
    return chance == 0 ? -Float.MIN_NORMAL : chance;
  }

  @ModifyArg(
      method = "clip",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/BlockGetter;traverseBlocks(Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Ljava/lang/Object;Ljava/util/function/BiFunction;Ljava/util/function/Function;)Ljava/lang/Object;"),
      index = 3)
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static BiFunction<CropGrowthHandler.SectionClipContext, BlockPos, BlockHitResult>
      aeroscapes$testLoadedWalls(
          BiFunction<CropGrowthHandler.SectionClipContext, BlockPos, BlockHitResult> testBlock,
          @Local(argsOnly = true) LevelReader level) {
    if (!(level instanceof ServerLevel server)) return testBlock;
    return (context, pos) -> {
      // The provider's block tester otherwise falls back to a forced chunk lookup.
      if (server
              .getChunkSource()
              .getChunkNow(
                  SectionPos.blockToSectionCoord(pos.getX()),
                  SectionPos.blockToSectionCoord(pos.getZ()))
          == null) {
        context.release();
        return BlockHitResult.miss(Vec3.atCenterOf(pos), Direction.UP, pos);
      }
      return testBlock.apply(context, pos);
    };
  }
}
