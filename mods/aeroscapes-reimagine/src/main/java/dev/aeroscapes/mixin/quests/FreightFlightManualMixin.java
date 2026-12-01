package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.client.FlightManualScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aeroscapes.quests.freight.FreightText;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = FlightManualScreen.class, remap = false)
public abstract class FreightFlightManualMixin {
  @WrapOperation(
      method = "init",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into init.
  private MutableComponent aeroscapes$back(String title, Operation<MutableComponent> original) {
    return FreightText.message("manual.back");
  }

  @ModifyConstant(method = "renderWindow", constant = @Constant(stringValue = "FLIGHT MANUAL"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into renderWindow.
  private String aeroscapes$manualTitle(String original) {
    return FreightText.message("manual.title").getString();
  }

  @ModifyConstant(
      method = "renderWindow",
      constant = @Constant(stringValue = "§lDelivery Operations"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into renderWindow.
  private String aeroscapes$manualHeading(String original) {
    return "§l" + FreightText.message("manual.heading").getString();
  }

  @WrapOperation(
      method = "renderWindow",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/lang/String;split(Ljava/lang/String;)[Ljava/lang/String;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into renderWindow.
  private String[] aeroscapes$manualBody(
      String text, String delimiter, Operation<String[]> original) {
    return original.call(FreightText.message("manual.body").getString(), delimiter);
  }
}
