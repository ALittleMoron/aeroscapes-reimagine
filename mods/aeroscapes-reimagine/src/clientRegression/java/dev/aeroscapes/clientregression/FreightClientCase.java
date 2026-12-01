package dev.aeroscapes.clientregression;

import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;

import com.ladderstar.adq.QuestGenerator;
import com.ladderstar.adq.QuestModel;
import com.ladderstar.adq.client.QuestBoardScreen;
import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Recent;
import dev.aeroscapes.quests.QuestJournalProtocol.Result;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.client.QuestJournalScreen;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.freight.FreightText;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class FreightClientCase {
  private static final String FREIGHT = "quest.aeroscapes_reimagine.freight.";
  private static final String JOURNAL = "aeroscapes_reimagine.journal.";
  private static final ResourceLocation TABLE =
      ResourceLocation.parse("aeronautics_delivery_quests:delivery_quests_table");
  private static final UUID OFFER = UUID.fromString("8d0c0d26-0b57-4658-816f-5a835091b661");
  private static final BlockPos PICKUP = new BlockPos(1307, 217, 182);
  private static final BlockPos DROP = new BlockPos(2262, -39, 331);
  private static final BlockPos BOARD = new BlockPos(1371, 281, 182);
  private static final String PICKUP_NAME = FREIGHT + "stop.landing_deck";
  private static final String DROP_NAME = FREIGHT + "stop.cartography_shelter";

  private FreightClientCase() {}

  static void add(ClientTest test) {
    test.fixture("freight");
    test.step(
        "Request the private test board chunk",
        () -> test.command("forceload add 1368 179 1375 187"));
    test.await(
        "Wait for the board chunk to be available on the server thread",
        200,
        new ServerProbe(
            test,
            (server, owner) -> {
              var level = server.overworld();
              var chunk = new ChunkPos(BOARD);
              return level.getForcedChunks().contains(chunk.toLong())
                  && level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null;
            }));
    test.step(
        "Place the native Contract Table and face it in survival",
        () -> {
          test.command("fill 1368 281 179 1375 285 187 minecraft:air");
          test.command("fill 1368 280 179 1375 280 187 minecraft:smooth_stone");
          test.command("setblock 1371 281 182 " + TABLE + "[facing=south]");
          test.command("gamemode survival @s");
          test.command(
              "execute anchored eyes run tp @s 1371.5 281 184.5 facing 1371.5 281.5 182.5");
        });
    test.await("Aim at the real Contract Table", 60, () -> atBoard(test));
    test.check("Start with no delivery compass", () -> noCompass(test));
    test.step("Use the aimed Contract Table", test::use);
    test.await(
        "Open the freight board through block interaction",
        120,
        () -> test.game.screen instanceof QuestBoardScreen);
    test.await(
        "Receive the native offer with the two verified public stops",
        35,
        () -> visibleOffer(test) && boardAccept(test) != null);
    test.step("Click Accept contract on the freight board", () -> test.click(boardAccept(test)));
    test.await(
        "Native board acknowledges this player and issues the pickup compass",
        180,
        () -> accepted(test) && compassAt(test, PICKUP, true));
    test.step("Close the native freight board", () -> test.key(GLFW_KEY_ESCAPE));
    test.await("Return to the world from the board", () -> test.game.screen == null);

    test.openJournal();
    test.step("Select the journal Freight filter", () -> test.click(JOURNAL + "freight"));
    test.await(
        "Show initial freight objective and pickup coordinates from server journal",
        180,
        () -> entryAt(test, PICKUP, true) && test.hasButton(JOURNAL + "cancel_contract"));
    test.step("Close the journal", () -> test.key(GLFW_KEY_ESCAPE));
    test.await("Return to the character sheet", () -> test.hasButton(JOURNAL + "button"));
    test.step("Close the character sheet", () -> test.key(GLFW_KEY_ESCAPE));
    test.await("Return to the player inventory", () -> test.game.screen instanceof InventoryScreen);
    test.step("Close the player inventory", () -> test.key(GLFW_KEY_ESCAPE));
    test.await(
        "Return to the world to approach the natural pickup", () -> test.game.screen == null);
    test.step(
        "Release the test board chunk and approach the native pickup",
        () -> {
          test.command("forceload remove 1368 179 1375 187");
          test.command("tp @s 1307.5 217 185.5 facing 1307.5 218 182.5");
        });
    test.await("Approach within three blocks of the real marked deck", 200, () -> atPickup(test));
    test.await(
        "Native Sable pickup retargets and relabels the issued compass",
        240,
        () -> compassAt(test, DROP, false));
    test.await(
        "The live native contract owns a physical cargo UUID",
        180,
        new ServerProbe(
            test,
            (server, owner) ->
                QuestGenerator.getAvailableQuests().stream()
                    .anyMatch(
                        quest ->
                            exactOffer(quest)
                                && owner.equals(quest.getAcceptedBy())
                                && quest.isCargoPickedUp()
                                && quest.getCargoEntityId() != null)));

    test.openJournal();
    JournalSourcesCase.addToOpenJournal(test);
    test.step("Select Freight after pickup", () -> test.click(JOURNAL + "freight"));
    test.await(
        "Journal switches to in transit and the delivery coordinates",
        180,
        () -> entryAt(test, DROP, false) && test.hasButton(JOURNAL + "cancel_contract"));
    test.step("Request contract cancellation", () -> test.click(JOURNAL + "cancel_contract"));
    test.await(
        "Show confirmation without changing the contract",
        120,
        () -> test.hasButton(JOURNAL + "keep") && compassAt(test, DROP, false));
    test.step("Keep the active freight contract", () -> test.click(JOURNAL + "keep"));
    test.await(
        "Keeping the quest preserves the active contract and compass",
        120,
        () ->
            !test.hasButton(JOURNAL + "keep")
                && entryAt(test, DROP, false)
                && compassAt(test, DROP, false));
    test.step("Request cancellation again", () -> test.click(JOURNAL + "cancel_contract"));
    test.await("Show the freight confirmation again", () -> test.hasButton(JOURNAL + "keep"));
    test.step("Confirm freight cancellation", () -> test.click(JOURNAL + "cancel_contract"));
    test.await(
        "Server confirms abandonment and removes the active entry and compass",
        180,
        () -> cancelled(test) && noCompass(test));
    test.await(
        "The exact accepted freight appears in native cancellation history",
        180,
        new ServerProbe(
            test,
            (server, owner) -> {
              var player = server.getPlayerList().getPlayer(owner);
              return player != null
                  && FreightQuests.active(player).isEmpty()
                  && FreightQuests.history(player).stream()
                      .anyMatch(
                          entry ->
                              OFFER.equals(entry.questId())
                                  && entry.outcome() == FreightQuests.Outcome.ABANDONED);
            }));
    test.step("Open recent freight results", () -> test.click(JOURNAL + "recent"));
    test.check("The freight history tab contains the abandoned crate", () -> recentAbandoned(test));
  }

  private static boolean atBoard(ClientTest test) {
    return test.game.screen == null
        && test.game.level != null
        && test.game.player != null
        && test.game.player.blockPosition().distSqr(PICKUP) > 225
        && test.game.hitResult instanceof BlockHitResult hit
        && hit.getType() == HitResult.Type.BLOCK
        && BOARD.equals(hit.getBlockPos())
        && TABLE.equals(
            BuiltInRegistries.BLOCK.getKey(test.game.level.getBlockState(BOARD).getBlock()));
  }

  private static boolean atPickup(ClientTest test) {
    return test.game.player != null
        && test.game.level != null
        && test.game.player.blockPosition().equals(PICKUP.south(3))
        && test.game.level.getBlockState(PICKUP.below()).is(Blocks.YELLOW_TERRACOTTA)
        && test.game.level.getBlockState(PICKUP.south(3).below()).is(Blocks.SPRUCE_PLANKS);
  }

  private static boolean visibleOffer(ClientTest test) {
    if (!(test.game.screen instanceof QuestBoardScreen board)) return false;
    var quests = Access.boardQuests(board);
    return quests.size() == 1
        && exactOffer(quests.getFirst())
        && quests.getFirst().getAcceptedBy() == null;
  }

  private static AbstractWidget boardAccept(ClientTest test) {
    if (!(test.game.screen instanceof QuestBoardScreen board)) return null;
    return board.children().stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .filter(widget -> widget.visible && widget.active)
        .filter(FreightClientCase::acceptTooltip)
        .findFirst()
        .orElse(null);
  }

  private static boolean acceptTooltip(AbstractWidget widget) {
    if (!widget.getClass().getName().equals("com.simibubi.create.foundation.gui.widget.IconButton"))
      return false;
    try {
      var tooltip = (List<?>) widget.getClass().getMethod("getToolTip").invoke(widget);
      return tooltip.stream()
          .anyMatch(line -> line instanceof Component text && key(text, FREIGHT + "board.accept"));
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException(
          "Cannot read the native Contract Table icon tooltip", failure);
    }
  }

  private static boolean accepted(ClientTest test) {
    if (!(test.game.screen instanceof QuestBoardScreen board) || test.game.player == null)
      return false;
    var current = (QuestModel) read(Access.boardActive, board);
    return exactOffer(current) && test.game.player.getUUID().equals(current.getAcceptedBy());
  }

  private static boolean exactOffer(QuestModel offer) {
    return offer != null
        && OFFER.equals(offer.getQuestId())
        && !offer.isCompleted()
        && (FREIGHT + "crate").equals(offer.getName())
        && PICKUP.equals(offer.getStartingPos())
        && DROP.equals(offer.getEndingPos())
        && key(FreightText.namedStop(offer.getDescription(), true), PICKUP_NAME)
        && key(FreightText.namedStop(offer.getDescription(), false), DROP_NAME);
  }

  private static boolean noCompass(ClientTest test) {
    return test.game.player != null && compasses(test) == 0;
  }

  private static int compasses(ClientTest test) {
    var inventory = test.game.player.getInventory();
    int count = 0;
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      if (FreightText.hasCompassMarker(inventory.getItem(slot))) count++;
    }
    return count;
  }

  private static boolean compassAt(ClientTest test, BlockPos position, boolean pickup) {
    if (test.game.player == null || compasses(test) != 1) return false;
    var inventory = test.game.player.getInventory();
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      var stack = inventory.getItem(slot);
      if (!FreightText.hasCompassMarker(stack)) continue;
      var tracker = stack.get(DataComponents.LODESTONE_TRACKER);
      var lore = stack.get(DataComponents.LORE);
      return tracker != null
          && !tracker.tracked()
          && tracker
              .target()
              .filter(
                  target ->
                      Level.OVERWORLD.equals(target.dimension()) && position.equals(target.pos()))
              .isPresent()
          && key(stack.get(DataComponents.CUSTOM_NAME), FREIGHT + "compass.name")
          && lore != null
          && lore.lines().size() == 2
          && namedArgument(
              lore.lines().getFirst(),
              FREIGHT + (pickup ? "compass.pickup" : "compass.destination"),
              pickup ? PICKUP_NAME : DROP_NAME)
          && key(lore.lines().get(1), FREIGHT + "compass.coordinates");
    }
    return false;
  }

  private static boolean entryAt(ClientTest test, BlockPos position, boolean pickup) {
    if (!(test.game.screen instanceof QuestJournalScreen journal)) return false;
    return Access.active(journal).stream()
        .anyMatch(
            entry ->
                ownEntry(entry)
                    && entry.canAbandon()
                    && entry
                        .location()
                        .filter(
                            target ->
                                Level.OVERWORLD.equals(target.dimension())
                                    && position.equals(target.pos()))
                        .isPresent()
                    && key(entry.status(), JOURNAL + (pickup ? "status.pickup" : "status.transit"))
                    && key(entry.title(), FREIGHT + "crate")
                    && routeArguments(entry.objective())
                    && namedArgument(
                        entry.nextStep(),
                        JOURNAL + (pickup ? "freight.next_pickup" : "freight.next_delivery"),
                        pickup ? PICKUP_NAME : DROP_NAME));
  }

  private static boolean ownEntry(Active entry) {
    return entry.key().source() == Source.FREIGHT
        && entry.key().acceptance().startsWith(OFFER + "/");
  }

  private static boolean cancelled(ClientTest test) {
    return test.game.screen instanceof QuestJournalScreen journal
        && read(Access.journalResult, journal) == Result.ABANDONED
        && Access.active(journal).stream().noneMatch(FreightClientCase::ownEntry);
  }

  private static boolean recentAbandoned(ClientTest test) {
    return test.game.screen instanceof QuestJournalScreen journal
        && Boolean.TRUE.equals(read(Access.journalRecent, journal))
        && Access.history(journal).stream()
            .anyMatch(
                entry ->
                    entry.source() == Source.FREIGHT
                        && !entry.completed()
                        && key(entry.title(), FREIGHT + "crate")
                        && key(entry.result(), JOURNAL + "result.abandoned"));
  }

  private static boolean key(Component component, String key) {
    return component != null
        && component.getContents() instanceof TranslatableContents t
        && key.equals(t.getKey());
  }

  private static boolean namedArgument(Component component, String outer, String inner) {
    return key(component, outer)
        && component.getContents() instanceof TranslatableContents t
        && t.getArgs().length == 1
        && t.getArgs()[0] instanceof Component argument
        && key(argument, inner);
  }

  private static boolean routeArguments(Component component) {
    return key(component, JOURNAL + "freight.objective")
        && component.getContents() instanceof TranslatableContents t
        && t.getArgs().length == 2
        && t.getArgs()[0] instanceof Component from
        && key(from, PICKUP_NAME)
        && t.getArgs()[1] instanceof Component to
        && key(to, DROP_NAME);
  }

  private static Object read(Field field, Object instance) {
    try {
      return field.get(instance);
    } catch (IllegalAccessException failure) {
      throw new IllegalStateException("Cannot inspect synchronized freight state", failure);
    }
  }

  private static Field field(Class<?> type, String name) {
    try {
      var field = type.getDeclaredField(name);
      field.setAccessible(true);
      return field;
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Missing freight client observation " + name, failure);
    }
  }

  private static final class ServerProbe implements BooleanSupplier {
    private final ClientTest test;
    private final BiPredicate<MinecraftServer, UUID> observation;
    private CompletableFuture<Boolean> pending;

    private ServerProbe(ClientTest test, BiPredicate<MinecraftServer, UUID> observation) {
      this.test = test;
      this.observation = observation;
    }

    @Override
    public boolean getAsBoolean() {
      if (pending != null) {
        if (!pending.isDone()) return false;
        if (pending.join()) return true;
      }
      var server = test.game.getSingleplayerServer();
      var player = test.game.player;
      if (server != null && player != null) {
        var owner = player.getUUID();
        pending = server.submit(() -> observation.test(server, owner));
      }
      return false;
    }
  }

  private static final class Access {
    private static final Field boardList = field(QuestBoardScreen.class, "quests");
    private static final Field boardActive = field(QuestBoardScreen.class, "activeQuest");
    private static final Field journalActive = field(QuestJournalScreen.class, "active");
    private static final Field journalResult = field(QuestJournalScreen.class, "actionResult");
    private static final Field journalHistory = field(QuestJournalScreen.class, "shownHistory");
    private static final Field journalRecent = field(QuestJournalScreen.class, "recent");

    @SuppressWarnings("unchecked")
    private static List<QuestModel> boardQuests(QuestBoardScreen board) {
      return (List<QuestModel>) read(boardList, board);
    }

    @SuppressWarnings("unchecked")
    private static List<Active> active(QuestJournalScreen journal) {
      return (List<Active>) read(journalActive, journal);
    }

    @SuppressWarnings("unchecked")
    private static List<Recent> history(QuestJournalScreen journal) {
      return (List<Recent>) read(journalHistory, journal);
    }
  }
}
