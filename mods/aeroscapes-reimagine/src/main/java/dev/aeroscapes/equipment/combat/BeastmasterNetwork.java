package dev.aeroscapes.equipment.combat;

import dev.aeroscapes.races.client.BeastmasterScreen;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class BeastmasterNetwork {
  public static final int MAX_NAME_LENGTH = 32;
  private static final int MAX_MEMBERS = 3;
  private static final int MAX_FOODS = 1024;

  private BeastmasterNetwork() {}

  public static void register(RegisterPayloadHandlersEvent event) {
    var registrar = event.registrar("1");
    registrar.playToServer(Request.TYPE, Request.CODEC, BeastmasterNetwork::request);
    registrar.playToServer(Rename.TYPE, Rename.CODEC, BeastmasterNetwork::rename);
    registrar.playToClient(
        Snapshot.TYPE, Snapshot.CODEC, (message, context) -> BeastmasterScreen.accept(message));
  }

  private static void request(Request message, IPayloadContext context) {
    if (context.player() instanceof ServerPlayer player) {
      context.reply(BeastmasterCompanions.roster(player));
    }
  }

  private static void rename(Rename message, IPayloadContext context) {
    if (context.player() instanceof ServerPlayer player) {
      BeastmasterCompanions.rename(player, message.identity(), message.name());
      context.reply(BeastmasterCompanions.roster(player));
    }
  }

  static boolean validName(String name) {
    return name.length() <= MAX_NAME_LENGTH && name.codePoints().noneMatch(Character::isISOControl);
  }

  public record Request() implements CustomPacketPayload {
    public static final Type<Request> TYPE = packetType("request");
    public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
        StreamCodec.unit(new Request());

    @Override
    public Type<Request> type() {
      return TYPE;
    }
  }

  public record Rename(UUID identity, String name) implements CustomPacketPayload {
    public static final Type<Rename> TYPE = packetType("rename");
    public static final StreamCodec<RegistryFriendlyByteBuf, Rename> CODEC =
        StreamCodec.of(
            (buffer, message) -> {
              buffer.writeUUID(message.identity());
              buffer.writeUtf(message.name(), MAX_NAME_LENGTH);
            },
            buffer -> new Rename(buffer.readUUID(), buffer.readUtf(MAX_NAME_LENGTH)));

    @Override
    public Type<Rename> type() {
      return TYPE;
    }
  }

  public record Member(
      UUID identity,
      String species,
      String name,
      float health,
      float maxHealth,
      double attackDamage,
      double armor,
      long remainingTicks,
      List<ItemStack> food,
      boolean protectedGroup) {
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> FOODS =
        ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_FOODS));
    private static final StreamCodec<RegistryFriendlyByteBuf, Member> CODEC =
        StreamCodec.of(Member::write, Member::read);

    private static void write(RegistryFriendlyByteBuf buffer, Member member) {
      buffer.writeUUID(member.identity());
      buffer.writeUtf(member.species());
      buffer.writeUtf(member.name(), MAX_NAME_LENGTH);
      buffer.writeFloat(member.health());
      buffer.writeFloat(member.maxHealth());
      buffer.writeDouble(member.attackDamage());
      buffer.writeDouble(member.armor());
      buffer.writeVarLong(member.remainingTicks());
      FOODS.encode(buffer, member.food());
      buffer.writeBoolean(member.protectedGroup());
    }

    private static Member read(RegistryFriendlyByteBuf buffer) {
      return new Member(
          buffer.readUUID(),
          buffer.readUtf(),
          buffer.readUtf(MAX_NAME_LENGTH),
          buffer.readFloat(),
          buffer.readFloat(),
          buffer.readDouble(),
          buffer.readDouble(),
          buffer.readVarLong(),
          FOODS.decode(buffer),
          buffer.readBoolean());
    }
  }

  public record Snapshot(List<Member> members) implements CustomPacketPayload {
    public static final Type<Snapshot> TYPE = packetType("snapshot");
    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        Member.CODEC.apply(ByteBufCodecs.list(MAX_MEMBERS)).map(Snapshot::new, Snapshot::members);

    @Override
    public Type<Snapshot> type() {
      return TYPE;
    }
  }

  private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> packetType(String id) {
    return new CustomPacketPayload.Type<>(
        ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "beastmaster/" + id));
  }
}
