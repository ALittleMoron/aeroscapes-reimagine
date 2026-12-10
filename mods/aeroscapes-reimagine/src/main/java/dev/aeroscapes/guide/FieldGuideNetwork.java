package dev.aeroscapes.guide;

import dev.aeroscapes.guide.FieldGuide.RewardStatus;
import dev.aeroscapes.guide.client.FieldGuideScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class FieldGuideNetwork {
  private FieldGuideNetwork() {}

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    var registrar = event.registrar("1").optional();
    registrar.playToServer(
        ThermometerRequest.TYPE,
        ThermometerRequest.CODEC,
        (request, context) -> {
          if (context.player() instanceof ServerPlayer player
              && player.connection.hasChannel(ThermometerReward.TYPE)) {
            var status =
                request.claim()
                    ? FieldGuide.claimThermometer(player)
                    : FieldGuide.thermometerReward(player);
            PacketDistributor.sendToPlayer(player, new ThermometerReward(status));
          }
        });
    registrar.playToClient(
        ThermometerReward.TYPE,
        ThermometerReward.CODEC,
        (reward, context) -> FieldGuideScreen.thermometerReward(reward.status()));
  }

  public record ThermometerRequest(boolean claim) implements CustomPacketPayload {
    public static final Type<ThermometerRequest> TYPE =
        new Type<>(ResourceLocation.parse("aeroscapes_reimagine:guide_thermometer_request"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ThermometerRequest> CODEC =
        StreamCodec.composite(
            ByteBufCodecs.BOOL, ThermometerRequest::claim, ThermometerRequest::new);

    @Override
    public Type<ThermometerRequest> type() {
      return TYPE;
    }
  }

  private record ThermometerReward(RewardStatus status) implements CustomPacketPayload {
    private static final Type<ThermometerReward> TYPE =
        new Type<>(ResourceLocation.parse("aeroscapes_reimagine:guide_thermometer_reward"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ThermometerReward> CODEC =
        StreamCodec.of(
            (buffer, reward) -> buffer.writeEnum(reward.status()),
            buffer -> new ThermometerReward(buffer.readEnum(RewardStatus.class)));

    @Override
    public Type<ThermometerReward> type() {
      return TYPE;
    }
  }
}
