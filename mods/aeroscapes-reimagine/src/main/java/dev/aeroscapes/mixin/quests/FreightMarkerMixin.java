package dev.aeroscapes.mixin.quests;

import com.ladderstar.adq.MarkerManager;
import com.ladderstar.adq.QuestModel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aeroscapes.quests.freight.FreightText;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MarkerManager.class, remap = false)
public abstract class FreightMarkerMixin {
  @WrapOperation(
      method = "ensureAndCalibrateCompass",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;",
              ordinal = 0))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into ensureAndCalibrateCompass.
  private static Object aeroscapes$calibratedCompass(
      ItemStack stack,
      DataComponentType<?> type,
      Operation<Object> original,
      @Local(argsOnly = true) QuestModel quest) {
    var identity = FreightText.providerCompassIdentity(stack, original.call(stack, type));
    if (identity != null && !FreightText.hasCompassMarker(stack)) {
      FreightText.markCompass(stack);
      stack.set(DataComponents.CUSTOM_NAME, FreightText.compassTitle());
      stack.set(DataComponents.LORE, aeroscapes$coordinates(quest));
    }
    return identity;
  }

  @WrapOperation(
      method = "clearMarkers",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into clearMarkers.
  private static Object aeroscapes$onlyContractCompasses(
      ItemStack stack, DataComponentType<?> type, Operation<Object> original) {
    return FreightText.providerCompassIdentity(stack, original.call(stack, type));
  }

  @WrapOperation(
      method = "ensureAndCalibrateCompass",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/ItemStack;set(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into ensureAndCalibrateCompass.
  private static Object aeroscapes$localCompass(
      ItemStack stack,
      DataComponentType<?> type,
      Object originalValue,
      Operation<Object> original,
      @Local(argsOnly = true) QuestModel quest) {
    if (type == DataComponents.CUSTOM_NAME) {
      FreightText.markCompass(stack);
      return original.call(stack, type, FreightText.compassTitle());
    }
    return original.call(
        stack, type, type == DataComponents.LORE ? aeroscapes$coordinates(quest) : originalValue);
  }

  @WrapOperation(
      method = "createMarkers",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
  @SuppressWarnings("PMD.UnusedPrivateMethod") // Mixin inserts calls into createMarkers.
  private static void aeroscapes$pickupMarker(
      ServerPlayer player,
      Component text,
      Operation<Void> original,
      @Local(argsOnly = true) QuestModel quest) {
    original.call(
        player,
        FreightText.message(
            "compass.issued_pickup", FreightText.namedStop(quest.getDescription(), true)));
  }

  @WrapOperation(
      method = "ensureAndCalibrateCompass",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
  @SuppressWarnings(
      "PMD.UnusedPrivateMethod") // Mixin inserts calls into ensureAndCalibrateCompass.
  private static void aeroscapes$compassAdded(
      ServerPlayer player, Component text, Operation<Void> original) {
    original.call(player, FreightText.message("compass.issued"));
  }

  @Unique
  private static ItemLore aeroscapes$coordinates(QuestModel quest) {
    boolean pickup = !quest.isCargoPickedUp();
    var destination = pickup ? quest.getStartingPos() : quest.getEndingPos();
    return new ItemLore(
        List.of(
            FreightText.message(
                    pickup ? "compass.pickup" : "compass.destination",
                    FreightText.namedStop(quest.getDescription(), pickup))
                .withStyle(ChatFormatting.GOLD),
            FreightText.message("compass.coordinates", destination.toShortString())
                .withStyle(ChatFormatting.GRAY)));
  }
}
