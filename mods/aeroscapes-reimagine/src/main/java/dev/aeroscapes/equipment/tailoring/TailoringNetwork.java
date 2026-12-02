package dev.aeroscapes.equipment.tailoring;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class TailoringNetwork {
  public static final int SEW = 0;
  public static final int QUICK = 1;
  public static final int TAKE = 2;
  public static final int FIRST_DIRECTION = 3;

  private TailoringNetwork() {}

  public static void register(RegisterPayloadHandlersEvent event) {
    event
        .registrar("1")
        .playToServer(
            Action.TYPE,
            Action.CODEC,
            (message, context) -> {
              if (context.player() instanceof ServerPlayer player) Tailoring.act(player, message);
            })
        .playToClient(
            Status.TYPE,
            Status.CODEC,
            (message, context) -> {
              if (context.player().containerMenu.containerId == message.menu()
                  && context.player().containerMenu instanceof ClientStatus sink) {
                sink.aeroscapes$updateTailoring(message);
              }
            });
  }

  public interface ClientStatus {
    Status aeroscapes$tailoringStatus();

    void aeroscapes$updateTailoring(Status status);
  }

  public record Action(int menu, int button) implements CustomPacketPayload {
    public static final Type<Action> TYPE = new Type<>(id("tailoring_action"));
    static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC =
        StreamCodec.of(
            (buffer, message) -> {
              buffer.writeVarInt(message.menu);
              buffer.writeByte(message.button);
            },
            buffer -> new Action(buffer.readVarInt(), buffer.readUnsignedByte()));

    @Override
    public Type<Action> type() {
      return TYPE;
    }
  }

  public enum Requirement {
    PIECES,
    BUSY,
    PATTERN_TALENT,
    THREADED_NEEDLE,
    QUICK_TALENT,
    HAND_SEWING,
    READY,
    TAKE
  }

  public record Status(
      int menu,
      Requirement sew,
      Requirement quick,
      int ticks,
      int score,
      long directions,
      int entered,
      ItemStack result)
      implements CustomPacketPayload {
    public static final Type<Status> TYPE = new Type<>(id("tailoring_status"));
    static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC =
        StreamCodec.of(
            (buffer, message) -> {
              buffer.writeVarInt(message.menu);
              buffer.writeEnum(message.sew);
              buffer.writeEnum(message.quick);
              buffer.writeVarInt(message.ticks);
              buffer.writeVarInt(message.score);
              buffer.writeLong(message.directions);
              buffer.writeByte(message.entered);
              ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, message.result);
            },
            buffer ->
                new Status(
                    buffer.readVarInt(),
                    buffer.readEnum(Requirement.class),
                    buffer.readEnum(Requirement.class),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readLong(),
                    buffer.readUnsignedByte(),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer)));

    @Override
    public Type<Status> type() {
      return TYPE;
    }
  }

  private static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", path);
  }
}
