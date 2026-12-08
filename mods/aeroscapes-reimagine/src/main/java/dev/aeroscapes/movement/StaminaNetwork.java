package dev.aeroscapes.movement;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class StaminaNetwork {
  private StaminaNetwork() {}

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToClient(
            Update.TYPE,
            Update.CODEC,
            (update, context) -> StaminaReserve.get(context.player()).receive(update));
  }

  @SubscribeEvent
  public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) StaminaReserve.get(player).sent = null;
  }

  static void sync(ServerPlayer player, StaminaReserve reserve) {
    if (player.connection == null || !player.connection.hasChannel(Update.TYPE)) return;
    var previous = reserve.sent;
    boolean urgent = previous == null || previous.depleted() != reserve.isDepleted();
    if (!urgent && player.tickCount % 2 != 0) return;
    var update =
        new Update(
            reserve.stamina(), reserve.extraStamina(), reserve.maxStamina(), reserve.isDepleted());
    if (update.equals(previous)) return;
    PacketDistributor.sendToPlayer(player, update);
    reserve.sent = update;
  }

  record Update(double regular, double extra, double capacity, boolean depleted)
      implements CustomPacketPayload {
    private static final Type<Update> TYPE = new Type<>(StaminaReserve.id("stamina_update"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC =
        StreamCodec.composite(
            ByteBufCodecs.DOUBLE,
            Update::regular,
            ByteBufCodecs.DOUBLE,
            Update::extra,
            ByteBufCodecs.DOUBLE,
            Update::capacity,
            ByteBufCodecs.BOOL,
            Update::depleted,
            Update::new);

    @Override
    public Type<Update> type() {
      return TYPE;
    }
  }
}
