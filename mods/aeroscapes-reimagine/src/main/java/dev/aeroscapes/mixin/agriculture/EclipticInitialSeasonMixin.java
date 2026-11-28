package dev.aeroscapes.mixin.agriculture;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.teamtea.eclipticseasons.api.constant.solar.SolarTerm;
import com.teamtea.eclipticseasons.common.core.solar.SolarDataManager;
import dev.aeroscapes.season.SeasonWorldData;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.teamtea.eclipticseasons.common.core.solar.SolarDataManager", remap = false)
abstract class EclipticInitialSeasonMixin {
  @WrapOperation(
      method = "create",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/teamtea/eclipticseasons/common/core/solar/SolarDataManager;getSolarTerm()Lcom/teamtea/eclipticseasons/api/constant/solar/SolarTerm;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static SolarTerm aeroscapes$initialTerm(
      SolarDataManager calendar,
      Operation<SolarTerm> original,
      @Local(argsOnly = true) ServerLevel level) {
    SeasonWorldData.initialize(level, calendar);
    return original.call(calendar);
  }
}
