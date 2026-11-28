package dev.aeroscapes.races;

import dev.aeroscapes.races.client.RaceClient;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class RaceNetwork {
  private RaceNetwork() {}

  public static void register(IEventBus modBus) {
    modBus.addListener(RaceNetwork::payloads);
    modBus.addListener(ChangeNetwork::register);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RaceNetwork::login);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RaceNetwork::respawn);
    NeoForge.EVENT_BUS.addListener(RaceNetwork::dimension);
    NeoForge.EVENT_BUS.addListener(RaceNetwork::startTracking);
  }

  private static void payloads(RegisterPayloadHandlersEvent event) {
    var registrar = event.registrar("6");
    registrar.playToServer(
        Choose.TYPE,
        Choose.CODEC,
        (msg, ctx) -> {
          if (!(ctx.player() instanceof ServerPlayer player)) return;
          Race race = Race.byId(msg.race());
          var mainClass = CharacterClass.byId(msg.classId());
          var subclass = CharacterSubclass.byId(msg.subclassId());
          if (race != null
              && mainClass != null
              && CharacterSubclass.validChoice(mainClass, msg.subclassId())
              && RaceIdentity.choose(
                  player,
                  race,
                  msg.style(),
                  msg.tint(),
                  mainClass,
                  msg.starter(),
                  Profession.byId(msg.professionId()),
                  msg.professionStarter(),
                  subclass)) {
            // A client in a live world can predict movement while the server holds it in place.
            player.connection.teleport(
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, snapshot(player));
            if (ModList.get().isLoaded("irons_spellbooks")
                && ModList.get().isLoaded("puffish_skills"))
              dev.aeroscapes.magic.PreparedAbilities.sync(player, true);
          } else {
            PacketDistributor.sendToPlayer(player, snapshot(player));
          }
        });
    registrar.playToServer(
        ChooseSubclass.TYPE,
        ChooseSubclass.CODEC,
        (msg, ctx) -> {
          if (!(ctx.player() instanceof ServerPlayer player)) return;
          var chosen = CharacterSubclass.byId(msg.id());
          if (msg.id().isEmpty()) RaceIdentity.deferSubclass(player);
          if (chosen != null && RaceIdentity.chooseSubclass(player, chosen)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, snapshot(player));
            dev.aeroscapes.magic.PreparedAbilities.sync(player, true);
          } else {
            PacketDistributor.sendToPlayer(player, snapshot(player));
          }
        });
    registrar.playToServer(
        Customize.TYPE,
        Customize.CODEC,
        (msg, ctx) -> {
          if (!(ctx.player() instanceof ServerPlayer player)) return;
          Race race = Race.byId(msg.race());
          if (race != null
              && RaceIdentity.customize(player, race, msg.style(), msg.tint(), msg.cosmetics()))
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, snapshot(player));
          else PacketDistributor.sendToPlayer(player, snapshot(player));
        });
    registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (msg, ctx) -> RaceClient.accept(msg));
  }

  public static void choose(
      Race race,
      int style,
      int tint,
      CharacterClass chosenClass,
      String starter,
      Profession profession,
      String professionStarter,
      String subclassId) {
    if (race.canTint(style, tint)
        && chosenClass.starters().contains(starter)
        && profession.starters().contains(professionStarter))
      PacketDistributor.sendToServer(
          new Choose(
              race.id(),
              style,
              tint,
              chosenClass.id(),
              starter,
              profession.id(),
              professionStarter,
              subclassId));
  }

  public static void chooseSubclass(CharacterSubclass chosen) {
    PacketDistributor.sendToServer(new ChooseSubclass(chosen.id()));
  }

  public static void deferSubclass() {
    PacketDistributor.sendToServer(new ChooseSubclass(""));
  }

  public static void customize(Race race, int style, int tint, AppearanceChoices cosmetics) {
    if (race.canTint(style, tint) && cosmetics.valid())
      PacketDistributor.sendToServer(new Customize(race.id(), style, tint, cosmetics));
  }

  static Snapshot snapshot(ServerPlayer player) {
    Race race = RaceIdentity.race(player);
    CharacterClass chosenClass = RaceIdentity.characterClass(player);
    Profession profession = RaceIdentity.profession(player);
    var subclass = RaceIdentity.subclass(player);
    if (subclass == null) subclass = RaceIdentity.pendingSubclass(player);
    return new Snapshot(
        player.getUUID(),
        race == null ? "" : race.id(),
        RaceIdentity.style(player),
        RaceIdentity.tint(player),
        RaceIdentity.cosmetics(player),
        chosenClass == null ? "" : chosenClass.id(),
        RaceIdentity.starter(player),
        profession == null ? "" : profession.id(),
        RaceIdentity.professionStarter(player),
        subclass == null ? "" : subclass.id(),
        RaceIdentity.subclassDeferred(player),
        chosenClass != null && RaceIdentity.grantPending(player));
  }

  private static void login(PlayerEvent.PlayerLoggedInEvent event) {
    if (event.getEntity() instanceof ServerPlayer player)
      PacketDistributor.sendToPlayer(player, snapshot(player));
  }

  private static void respawn(PlayerEvent.PlayerRespawnEvent event) {
    if (event.getEntity() instanceof ServerPlayer player)
      PacketDistributor.sendToPlayer(player, snapshot(player));
  }

  private static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
    if (event.getEntity() instanceof ServerPlayer player)
      PacketDistributor.sendToPlayer(player, snapshot(player));
  }

  private static void startTracking(PlayerEvent.StartTracking event) {
    if (event.getEntity() instanceof ServerPlayer viewer
        && event.getTarget() instanceof ServerPlayer subject)
      PacketDistributor.sendToPlayer(viewer, snapshot(subject));
  }

  public record Choose(
      String race,
      int style,
      int tint,
      String classId,
      String starter,
      String professionId,
      String professionStarter,
      String subclassId)
      implements CustomPacketPayload {
    public static final Type<Choose> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "race_choose"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC =
        StreamCodec.of(
            (buf, msg) -> {
              buf.writeUtf(msg.race(), 16);
              buf.writeVarInt(msg.style());
              buf.writeInt(msg.tint());
              buf.writeUtf(msg.classId(), 16);
              buf.writeUtf(msg.starter(), 32);
              buf.writeUtf(msg.professionId(), 16);
              buf.writeUtf(msg.professionStarter(), 32);
              buf.writeUtf(msg.subclassId(), 16);
            },
            buf ->
                new Choose(
                    buf.readUtf(16),
                    buf.readVarInt(),
                    buf.readInt(),
                    buf.readUtf(16),
                    buf.readUtf(32),
                    buf.readUtf(16),
                    buf.readUtf(32),
                    buf.readUtf(16)));

    @Override
    public Type<Choose> type() {
      return TYPE;
    }
  }

  private record ChooseSubclass(String id) implements CustomPacketPayload {
    private static final Type<ChooseSubclass> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "subclass_choose"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ChooseSubclass> CODEC =
        StreamCodec.of(
            (buf, msg) -> buf.writeUtf(msg.id(), 16), buf -> new ChooseSubclass(buf.readUtf(16)));

    @Override
    public Type<ChooseSubclass> type() {
      return TYPE;
    }
  }

  private record Customize(String race, int style, int tint, AppearanceChoices cosmetics)
      implements CustomPacketPayload {
    private static final Type<Customize> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "race_customize"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Customize> CODEC =
        StreamCodec.of(
            (buf, msg) -> {
              buf.writeUtf(msg.race(), 16);
              buf.writeVarInt(msg.style());
              buf.writeInt(msg.tint());
              AppearanceChoices.CODEC.encode(buf, msg.cosmetics());
            },
            buf ->
                new Customize(
                    buf.readUtf(16),
                    buf.readVarInt(),
                    buf.readInt(),
                    AppearanceChoices.CODEC.decode(buf)));

    @Override
    public Type<Customize> type() {
      return TYPE;
    }
  }

  public record Snapshot(
      UUID player,
      String race,
      int style,
      int tint,
      AppearanceChoices cosmetics,
      String classId,
      String starter,
      String professionId,
      String professionStarter,
      String subclassId,
      boolean subclassDeferred,
      boolean grantPending)
      implements CustomPacketPayload {
    public static final Type<Snapshot> TYPE =
        new Type<>(
            ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "race_appearance"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC =
        StreamCodec.of(
            (buf, msg) -> {
              buf.writeUUID(msg.player());
              buf.writeUtf(msg.race(), 16);
              buf.writeVarInt(msg.style());
              buf.writeInt(msg.tint());
              AppearanceChoices.CODEC.encode(buf, msg.cosmetics());
              buf.writeUtf(msg.classId(), 16);
              buf.writeUtf(msg.starter(), 32);
              buf.writeUtf(msg.professionId(), 16);
              buf.writeUtf(msg.professionStarter(), 32);
              buf.writeUtf(msg.subclassId(), 16);
              buf.writeBoolean(msg.subclassDeferred());
              buf.writeBoolean(msg.grantPending());
            },
            buf ->
                new Snapshot(
                    buf.readUUID(),
                    buf.readUtf(16),
                    buf.readVarInt(),
                    buf.readInt(),
                    AppearanceChoices.CODEC.decode(buf),
                    buf.readUtf(16),
                    buf.readUtf(32),
                    buf.readUtf(16),
                    buf.readUtf(32),
                    buf.readUtf(16),
                    buf.readBoolean(),
                    buf.readBoolean()));

    @Override
    public Type<Snapshot> type() {
      return TYPE;
    }
  }
}
