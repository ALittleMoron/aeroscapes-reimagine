package dev.aeroscapes.aerial;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Keeps Sable movement reliably ordered while the client imports a ship's plot chunks. */
@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class SableTrackingOrder {
  private static final Map<ServerPlayer, Marker> PENDING = new WeakHashMap<>();
  private static final boolean TRACE = Boolean.getBoolean("aeroscapes.sableDiagnostics");

  private SableTrackingOrder() {}

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .optional()
        .playBidirectional(
            Marker.TYPE,
            Marker.CODEC,
            (message, context) -> {
              var player = context.player();
              if (!player.level().dimension().location().equals(message.dimension())) return;
              if (player instanceof ServerPlayer serverPlayer) {
                if (PENDING.remove(serverPlayer, message) && TRACE) {
                  LogUtils.getLogger().info("Sable tracking ready for ship {}", message.ship());
                }
                return;
              }
              var container = SubLevelContainer.getContainer(player.level());
              if (container != null
                  && container.getSubLevel(message.ship()) instanceof ClientSubLevel ship
                  && ship.isFinalized()) {
                context.reply(message);
              }
            });
  }

  public static void awaitPlot(ServerPlayer player, ServerSubLevel ship) {
    if (!player.connection.hasChannel(Marker.TYPE)) return;
    var marker =
        new Marker(player.level().dimension().location(), ship.getUniqueId(), UUID.randomUUID());
    // On one TCP connection, acknowledging the latest marker also covers earlier bundles.
    PENDING.put(player, marker);
    if (TRACE) LogUtils.getLogger().info("Sable tracking awaiting ship {}", marker.ship());
    PacketDistributor.sendToPlayer(player, marker);
  }

  public static boolean waitingForPlot(ServerPlayer player) {
    var marker = PENDING.get(player);
    return marker != null && marker.dimension().equals(player.level().dimension().location());
  }

  private record Marker(ResourceLocation dimension, UUID ship, UUID nonce)
      implements CustomPacketPayload {
    private static final Type<Marker> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "sable_tracking"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Marker> CODEC =
        StreamCodec.of(
            (buffer, marker) -> {
              buffer.writeResourceLocation(marker.dimension());
              buffer.writeUUID(marker.ship());
              buffer.writeUUID(marker.nonce());
            },
            buffer ->
                new Marker(buffer.readResourceLocation(), buffer.readUUID(), buffer.readUUID()));

    @Override
    public Type<Marker> type() {
      return TYPE;
    }
  }
}
