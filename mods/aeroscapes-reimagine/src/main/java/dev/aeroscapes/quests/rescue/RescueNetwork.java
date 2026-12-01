package dev.aeroscapes.quests.rescue;

import dev.aeroscapes.quests.rescue.client.RescueDialogueScreen;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

public final class RescueNetwork {
  private static final long DIALOGUE_DURATION = 20 * 60;
  private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();

  private RescueNetwork() {}

  static void register(RegisterPayloadHandlersEvent event) {
    var registrar = event.registrar("1");
    registrar.playToClient(
        Dialogue.TYPE, Dialogue.CODEC, (message, context) -> RescueDialogueScreen.open(message));
    registrar.playToServer(
        Choose.TYPE,
        Choose.CODEC,
        (message, context) -> {
          if (context.player() instanceof ServerPlayer player) choose(player, message.request());
        });
  }

  static void open(ServerPlayer player, RescueResident resident, @Nullable UUID replyTo) {
    if (!resident.canTalk(player) || resident.site() == null) return;
    var acceptance = RescueProgress.acceptance(player, resident.site());
    var phase = RescueCamps.phase(player, resident.site(), acceptance);
    var supplies = RescueCamps.supplies(player);
    var request = UUID.randomUUID();
    SESSIONS.put(
        player,
        new Session(
            request,
            resident,
            phase,
            acceptance,
            player.serverLevel().getGameTime() + DIALOGUE_DURATION));
    PacketDistributor.sendToPlayer(
        player, new Dialogue(request, replyTo, phase, supplies.water(), supplies.food()));
  }

  private static void choose(ServerPlayer player, UUID request) {
    var session = SESSIONS.get(player);
    if (session == null || !session.request().equals(request)) return;
    SESSIONS.remove(player);
    var resident = session.resident();
    var site = resident.site();
    if (site == null
        || !resident.canTalk(player)
        || player.serverLevel().getGameTime() > session.expires()) {
      PacketDistributor.sendToPlayer(
          player, new Dialogue(UUID.randomUUID(), request, RescueCamps.Phase.UNAVAILABLE, 0, 0));
      return;
    }
    var acceptance = RescueProgress.acceptance(player, site);
    var phase = RescueCamps.phase(player, site, acceptance);
    if (phase == session.phase()) {
      if (phase == RescueCamps.Phase.OFFER) RescueProgress.accept(player, site);
      if (phase == RescueCamps.Phase.ACTIVE
          && acceptance != null
          && acceptance.equals(session.acceptance())) {
        RescueCamps.deliver(player, site, acceptance);
      }
    }
    open(player, resident, request);
  }

  private record Session(
      UUID request,
      RescueResident resident,
      RescueCamps.Phase phase,
      @Nullable UUID acceptance,
      long expires) {}

  public record Dialogue(
      UUID request, @Nullable UUID replyTo, RescueCamps.Phase phase, int water, int food)
      implements CustomPacketPayload {
    static final Type<Dialogue> TYPE = typeOf("rescue_dialogue");
    static final StreamCodec<RegistryFriendlyByteBuf, Dialogue> CODEC =
        StreamCodec.of(
            (buffer, message) -> {
              buffer.writeUUID(message.request());
              buffer.writeNullable(message.replyTo(), (target, uuid) -> target.writeUUID(uuid));
              buffer.writeEnum(message.phase());
              buffer.writeVarInt(message.water());
              buffer.writeVarInt(message.food());
            },
            buffer ->
                new Dialogue(
                    buffer.readUUID(),
                    buffer.readNullable(input -> input.readUUID()),
                    buffer.readEnum(RescueCamps.Phase.class),
                    buffer.readVarInt(),
                    buffer.readVarInt()));

    @Override
    public Type<Dialogue> type() {
      return TYPE;
    }
  }

  public record Choose(UUID request) implements CustomPacketPayload {
    static final Type<Choose> TYPE = typeOf("rescue_choose");
    static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC =
        StreamCodec.of(
            (buffer, message) -> buffer.writeUUID(message.request()),
            buffer -> new Choose(buffer.readUUID()));

    @Override
    public Type<Choose> type() {
      return TYPE;
    }
  }

  private static <T extends CustomPacketPayload> Type<T> typeOf(String id) {
    return new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", id));
  }
}
