package dev.aeroscapes.quests;

import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public final class QuestJournalProtocol {
  private static final int KEY_LENGTH = 96;

  private QuestJournalProtocol() {}

  public enum Source {
    RESIDENTS,
    FREIGHT,
    RESCUES
  }

  public enum Result {
    NONE,
    ABANDONED,
    UNAVAILABLE
  }

  public record Key(Source source, String acceptance) {
    private static final StreamCodec<RegistryFriendlyByteBuf, Key> CODEC =
        StreamCodec.of(Key::write, Key::read);

    private static void write(RegistryFriendlyByteBuf buffer, Key key) {
      buffer.writeEnum(key.source());
      buffer.writeUtf(key.acceptance(), KEY_LENGTH);
    }

    private static Key read(RegistryFriendlyByteBuf buffer) {
      return new Key(buffer.readEnum(Source.class), buffer.readUtf(KEY_LENGTH));
    }
  }

  public record Active(
      Key key,
      Component title,
      Component status,
      Component objective,
      Component progress,
      Component nextStep,
      Optional<GlobalPos> location,
      int current,
      int required,
      boolean canAbandon,
      Component unavailableReason) {
    private static final StreamCodec<RegistryFriendlyByteBuf, Active> CODEC =
        StreamCodec.of(Active::write, Active::read);

    private static void write(RegistryFriendlyByteBuf buffer, Active entry) {
      Key.CODEC.encode(buffer, entry.key());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.title());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.status());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.objective());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.progress());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.nextStep());
      buffer.writeOptional(entry.location(), GlobalPos.STREAM_CODEC);
      buffer.writeVarInt(entry.current());
      buffer.writeVarInt(entry.required());
      buffer.writeBoolean(entry.canAbandon());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.unavailableReason());
    }

    private static Active read(RegistryFriendlyByteBuf buffer) {
      return new Active(
          Key.CODEC.decode(buffer),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          buffer.readOptional(GlobalPos.STREAM_CODEC),
          buffer.readVarInt(),
          buffer.readVarInt(),
          buffer.readBoolean(),
          ComponentSerialization.STREAM_CODEC.decode(buffer));
    }
  }

  public record Recent(Source source, Component title, Component result, boolean completed) {
    private static final StreamCodec<RegistryFriendlyByteBuf, Recent> CODEC =
        StreamCodec.of(Recent::write, Recent::read);

    private static void write(RegistryFriendlyByteBuf buffer, Recent entry) {
      buffer.writeEnum(entry.source());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.title());
      ComponentSerialization.STREAM_CODEC.encode(buffer, entry.result());
      buffer.writeBoolean(entry.completed());
    }

    private static Recent read(RegistryFriendlyByteBuf buffer) {
      return new Recent(
          buffer.readEnum(Source.class),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          ComponentSerialization.STREAM_CODEC.decode(buffer),
          buffer.readBoolean());
    }
  }

  public record Request(int sequence) implements CustomPacketPayload {
    public static final Type<Request> TYPE = journalType("journal_request");
    public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
        StreamCodec.composite(ByteBufCodecs.VAR_INT, Request::sequence, Request::new);

    @Override
    public Type<Request> type() {
      return TYPE;
    }
  }

  public record Abandon(int sequence, Key key) implements CustomPacketPayload {
    public static final Type<Abandon> TYPE = journalType("journal_abandon");
    public static final StreamCodec<RegistryFriendlyByteBuf, Abandon> CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Abandon::sequence, Key.CODEC, Abandon::key, Abandon::new);

    @Override
    public Type<Abandon> type() {
      return TYPE;
    }
  }

  public record Snapshot(
      int sequence, List<Active> active, List<Recent> recent, Result actionResult)
      implements CustomPacketPayload {
    public static final Type<Snapshot> TYPE = journalType("journal_snapshot");
    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        StreamCodec.of(Snapshot::write, Snapshot::read);

    public Snapshot {
      active = List.copyOf(active);
      recent = List.copyOf(recent);
    }

    private static void write(RegistryFriendlyByteBuf buffer, Snapshot snapshot) {
      buffer.writeVarInt(snapshot.sequence());
      buffer.writeVarInt(snapshot.active().size());
      for (Active entry : snapshot.active()) Active.CODEC.encode(buffer, entry);
      buffer.writeVarInt(snapshot.recent().size());
      for (Recent entry : snapshot.recent()) Recent.CODEC.encode(buffer, entry);
      buffer.writeEnum(snapshot.actionResult());
    }

    private static Snapshot read(RegistryFriendlyByteBuf buffer) {
      return new Snapshot(
          buffer.readVarInt(),
          readList(buffer, Active.CODEC),
          readList(buffer, Recent.CODEC),
          buffer.readEnum(Result.class));
    }

    @Override
    public Type<Snapshot> type() {
      return TYPE;
    }
  }

  private static <T> List<T> readList(
      RegistryFriendlyByteBuf buffer, StreamCodec<RegistryFriendlyByteBuf, T> codec) {
    int size = buffer.readVarInt();
    if (size < 0 || size > buffer.readableBytes())
      throw new DecoderException("Invalid journal entry count");
    var entries = new ArrayList<T>();
    for (int index = 0; index < size; index++) entries.add(codec.decode(buffer));
    return entries;
  }

  private static <T extends CustomPacketPayload> Type<T> journalType(String name) {
    return new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", name));
  }
}
