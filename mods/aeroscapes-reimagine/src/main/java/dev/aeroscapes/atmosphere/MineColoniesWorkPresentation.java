package dev.aeroscapes.atmosphere;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;
import punchy.client.state.UseActionTracker;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class MineColoniesWorkPresentation {
  private MineColoniesWorkPresentation() {}

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    if (!ModList.get().isLoaded("minecolonies")) return;
    event
        .registrar("1")
        .optional()
        .playToClient(
            WorkCue.TYPE, WorkCue.CODEC, (cue, context) -> Client.handle(context.player(), cue));
  }

  public static void worked(@Nullable Player player, InteractionHand hand) {
    if (!(player instanceof ServerPlayer serverPlayer)) return;
    ResourceLocation tool = itemId(player.getItemInHand(hand));
    if (!isWorkTool(tool)) return;
    if (!serverPlayer.connection.hasChannel(WorkCue.TYPE)) {
      serverPlayer.swing(hand, true);
      return;
    }
    serverPlayer.swing(hand);
    PacketDistributor.sendToPlayer(
        serverPlayer, new WorkCue(hand == InteractionHand.OFF_HAND, tool));
  }

  public static boolean awaitsServer(Player player, InteractionHand hand) {
    return isWorkTool(itemId(player.getItemInHand(hand))) && Client.hasChannel(player);
  }

  private static ResourceLocation itemId(ItemStack stack) {
    return BuiltInRegistries.ITEM.getKey(stack.getItem());
  }

  private static boolean isWorkTool(ResourceLocation item) {
    return item.getNamespace().equals("minecolonies")
        && switch (item.getPath()) {
          case "scepterlumberjack", "scepterbeekeeper", "scan_analyzer" -> true;
          default -> false;
        };
  }

  private record WorkCue(boolean offHand, ResourceLocation tool) implements CustomPacketPayload {
    private static final Type<WorkCue> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "colony_work"));
    private static final StreamCodec<RegistryFriendlyByteBuf, WorkCue> CODEC =
        StreamCodec.composite(
            ByteBufCodecs.BOOL,
            WorkCue::offHand,
            ResourceLocation.STREAM_CODEC,
            WorkCue::tool,
            WorkCue::new);

    @Override
    public Type<WorkCue> type() {
      return TYPE;
    }
  }

  private static final class Client {
    private Client() {}

    private static boolean hasChannel(Player player) {
      return player instanceof LocalPlayer local && local.connection.hasChannel(WorkCue.TYPE);
    }

    private static void handle(Player player, WorkCue cue) {
      if (!(player instanceof LocalPlayer local)) return;
      InteractionHand hand = cue.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
      if (!itemId(local.getItemInHand(hand)).equals(cue.tool())) return;
      if (ModList.get().isLoaded("punchy"))
        UseActionTracker.recordUse(hand, UseActionTracker.TriggerType.USE_ITEM);
      // The two-argument overload applies the local swing without relaying it back to the server.
      local.swing(hand, false);
    }
  }
}
