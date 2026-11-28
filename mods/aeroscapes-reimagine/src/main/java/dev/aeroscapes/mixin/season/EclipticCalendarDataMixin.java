package dev.aeroscapes.mixin.season;

import com.teamtea.eclipticseasons.common.core.solar.SolarDataManager;
import com.teamtea.eclipticseasons.common.network.message.SolarTermsMessage;
import dev.aeroscapes.season.client.SeasonClient;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.teamtea.eclipticseasons.common.network.NetworkUtil", remap = false)
abstract class EclipticCalendarDataMixin {
  @Inject(
      method = "lambda$processSolarTermsMessage2$0",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/teamtea/eclipticseasons/common/core/solar/SolarDataManager;setSolarTermsDay(I)V",
              shift = At.Shift.AFTER))
  @SuppressWarnings("PMD.UnusedPrivateMethod")
  private static void aeroscapes$markCalendarReady(
      SolarTermsMessage message,
      IPayloadContext context,
      SolarDataManager calendar,
      CallbackInfo info) {
    SeasonClient.receive(calendar);
  }
}
