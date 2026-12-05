package dev.aeroscapes.mixin.agriculture;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.teamtea.eclipticseasons.common.core.biome.WeatherManager;
import com.teamtea.eclipticseasons.common.core.biome.WeatherManager.SnowRenderStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WeatherManager.class, remap = false)
abstract class EclipticWeatherSnowAltitudeMixin {
  @ModifyReturnValue(
      method =
          "getPrecipitationAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/biome/Biome;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static Biome.Precipitation aeroscapes$keepSnowAboveZero(
      Biome.Precipitation precipitation, Level level, Biome biome, BlockPos pos) {
    if (level.isClientSide()
        && precipitation == Biome.Precipitation.SNOW
        && pos.getY() < 0
        && level.dimension().equals(Level.OVERWORLD)) {
      return Biome.Precipitation.RAIN;
    }
    return precipitation;
  }

  @ModifyReturnValue(
      method =
          "getSnowStatus(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;Z)Lcom/teamtea/eclipticseasons/common/core/biome/WeatherManager$SnowRenderStatus;",
      at = @At("RETURN"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static SnowRenderStatus aeroscapes$preventFreshAccumulation(
      SnowRenderStatus status,
      ServerLevel level,
      Holder<Biome> biome,
      BlockPos pos,
      boolean precipitation) {
    if (status == SnowRenderStatus.SNOW
        && pos.getY() < 0
        && level.dimension().equals(Level.OVERWORLD)) return SnowRenderStatus.NONE;
    return status;
  }
}
