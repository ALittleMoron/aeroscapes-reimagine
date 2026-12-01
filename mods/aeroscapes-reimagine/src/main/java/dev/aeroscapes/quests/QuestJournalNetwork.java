package dev.aeroscapes.quests;

import dev.aeroscapes.quests.QuestJournalProtocol.Abandon;
import dev.aeroscapes.quests.QuestJournalProtocol.Request;
import dev.aeroscapes.quests.QuestJournalProtocol.Result;
import dev.aeroscapes.quests.QuestJournalProtocol.Snapshot;
import dev.aeroscapes.quests.client.QuestJournalScreen;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class QuestJournalNetwork {
  private static final Map<ServerPlayer, Long> LAST_REQUEST = new WeakHashMap<>();
  private static final Map<ServerPlayer, Long> LAST_ABANDON = new WeakHashMap<>();

  private QuestJournalNetwork() {}

  @SubscribeEvent
  public static void register(RegisterPayloadHandlersEvent event) {
    var registrar = event.registrar("1").optional();
    registrar.playToServer(
        Request.TYPE,
        Request.CODEC,
        (request, context) -> {
          if (context.player() instanceof ServerPlayer player && allow(player, LAST_REQUEST, 10))
            send(player, request.sequence(), Result.NONE);
        });
    registrar.playToServer(
        Abandon.TYPE,
        Abandon.CODEC,
        (request, context) -> {
          if (context.player() instanceof ServerPlayer player && allow(player, LAST_ABANDON, 2)) {
            var result =
                QuestJournal.abandon(player, request.key()) ? Result.ABANDONED : Result.UNAVAILABLE;
            send(player, request.sequence(), result);
          }
        });
    registrar.playToClient(
        Snapshot.TYPE, Snapshot.CODEC, (snapshot, context) -> QuestJournalScreen.receive(snapshot));
  }

  private static boolean allow(
      ServerPlayer player, Map<ServerPlayer, Long> requests, int interval) {
    long time = player.server.overworld().getGameTime();
    Long previous = requests.get(player);
    if (previous != null && time - previous < interval) return false;
    requests.put(player, time);
    return true;
  }

  private static void send(ServerPlayer player, int sequence, Result result) {
    PacketDistributor.sendToPlayer(player, QuestJournal.snapshot(player, sequence, result));
  }
}
