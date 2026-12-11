package io.github.alittlemorecraft.smoke_screens;

import io.github.alittlemorecraft.smoke_screens.mixin.SmokeBowUseAccessor;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Exposes the arrow being drawn without synchronizing the archer's inventory. */
public final class SmokeBowAmmo {
  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SmokeScreensMod.ID);
  private static final Supplier<AttachmentType<Boolean>> NOCKED =
      ATTACHMENTS.register("smoke_arrow_nocked", () -> AttachmentType.builder(() -> true).build());

  private SmokeBowAmmo() {}

  static void register(IEventBus modBus) {
    ATTACHMENTS.register(modBus);
    modBus.addListener(SmokeBowAmmo::registerPayload);
    NeoForge.EVENT_BUS.addListener(SmokeBowAmmo::updateTracking);
    NeoForge.EVENT_BUS.addListener(SmokeBowAmmo::startTracking);
  }

  private static void registerPayload(RegisterPayloadHandlersEvent event) {
    event
        .registrar("2")
        .optional()
        .playToClient(
            NockState.TYPE,
            NockState.CODEC,
            (state, context) -> {
              var entity = context.player().level().getEntity(state.entityId());
              if (entity instanceof Player archer && !archer.isLocalPlayer()) {
                setNocked(archer, state.nocked());
                if (state.nocked()) restoreTrackedDraw(archer, state.drawTicks());
              }
            });
  }

  public static boolean isNocked(LivingEntity archer) {
    if (!(archer instanceof Player player)
        || !player.isUsingItem()
        || !player.getUseItem().is(Items.BOW)) return false;
    if (player.level().isClientSide() && !player.isLocalPlayer()) {
      return player.hasData(NOCKED);
    }
    return SmokeArrows.isCraftedSmoke(player.getProjectile(player.getUseItem()));
  }

  private static void updateTracking(PlayerTickEvent.Post event) {
    if (!(event.getEntity() instanceof ServerPlayer player)) return;
    boolean nocked = isNocked(player);
    if (nocked == player.hasData(NOCKED)) return;
    setNocked(player, nocked);
    var state = new NockState(player.getId(), nocked, nocked ? player.getTicksUsingItem() : 0);
    for (ServerPlayer observer :
        player.serverLevel().getChunkSource().chunkMap.getPlayersWatching(player))
      send(observer, state);
  }

  private static void startTracking(PlayerEvent.StartTracking event) {
    if (event.getEntity() instanceof ServerPlayer observer
        && event.getTarget() instanceof ServerPlayer archer
        && isNocked(archer)) {
      send(observer, new NockState(archer.getId(), true, archer.getTicksUsingItem()));
    }
  }

  private static void setNocked(Player player, boolean nocked) {
    if (nocked) {
      player.setData(NOCKED, true);
    } else {
      player.removeData(NOCKED);
    }
  }

  private static void restoreTrackedDraw(Player archer, int drawTicks) {
    if (!archer.isUsingItem() || !archer.getUseItem().isEmpty()) return;
    var bow = archer.getItemInHand(archer.getUsedItemHand());
    if (!bow.is(Items.BOW)) return;
    // Initial entity data arrives before the held bow, so vanilla can miss the ongoing use.
    var use = (SmokeBowUseAccessor) archer;
    int duration = bow.getUseDuration(archer);
    use.smokeScreens$setUseItem(bow);
    use.smokeScreens$setUseItemRemaining(duration - Math.clamp(drawTicks, 0, duration - 1));
  }

  private static void send(ServerPlayer observer, NockState state) {
    // The visual update is optional so other builds of the same alpha can still connect.
    if (observer.connection.hasChannel(NockState.TYPE))
      PacketDistributor.sendToPlayer(observer, state);
  }

  private record NockState(int entityId, boolean nocked, int drawTicks)
      implements CustomPacketPayload {
    private static final Type<NockState> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(SmokeScreensMod.ID, "smoke_arrow_nocked"));
    private static final StreamCodec<RegistryFriendlyByteBuf, NockState> CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            NockState::entityId,
            ByteBufCodecs.BOOL,
            NockState::nocked,
            ByteBufCodecs.VAR_INT,
            NockState::drawTicks,
            NockState::new);

    @Override
    public Type<NockState> type() {
      return TYPE;
    }
  }
}
