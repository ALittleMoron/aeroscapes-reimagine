package dev.aeroscapes.mixin.end;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SpikeConfiguration;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpikeFeature.class)
abstract class BetterEndSpikesMixin {
  @WrapOperation(
      method = "place",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/feature/SpikeFeature;placeSpike(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/feature/configurations/SpikeConfiguration;Lnet/minecraft/world/level/levelgen/feature/SpikeFeature$EndSpike;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private void aeroscapes$serializeBetterEndPillarState(
      SpikeFeature feature,
      ServerLevelAccessor level,
      RandomSource random,
      SpikeConfiguration config,
      SpikeFeature.EndSpike spike,
      Operation<Void> original) {
    if (!ModList.get().isLoaded("betterend")) {
      original.call(feature, level, random, config, spike);
      return;
    }
    // BetterEnd mutates the shared pillar map and writes a single per-world temp file from here.
    synchronized (SpikeFeature.class) {
      original.call(feature, level, random, config, spike);
    }
  }
}
