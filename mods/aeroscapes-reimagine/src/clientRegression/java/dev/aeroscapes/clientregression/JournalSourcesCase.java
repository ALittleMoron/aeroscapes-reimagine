package dev.aeroscapes.clientregression;

import dev.aeroscapes.quests.QuestJournalProtocol.Active;
import dev.aeroscapes.quests.QuestJournalProtocol.Key;
import dev.aeroscapes.quests.QuestJournalProtocol.Source;
import dev.aeroscapes.quests.client.QuestJournalScreen;
import dev.aeroscapes.quests.freight.FreightQuests;
import dev.aeroscapes.quests.rescue.RescueProgress;
import dev.otectus.mcaquests.state.ActiveQuest;
import dev.otectus.mcaquests.state.QuestCapabilities;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

final class JournalSourcesCase {
  private static final String JOURNAL = "aeroscapes_reimagine.journal.";
  private static final String RESIDENT_TITLE =
      "aeroscapes_reimagine.resident.fisherman_raw_fish.title";
  private static final String FREIGHT_TITLE = "quest.aeroscapes_reimagine.freight.crate";
  private static final String RESCUE_TITLE = JOURNAL + "rescue.title";
  private static final ResourceLocation FISH =
      ResourceLocation.parse("aeroscapes_reimagine:fisherman_raw_fish");
  private static final ResourceLocation FISHERMAN =
      ResourceLocation.withDefaultNamespace("fisherman");
  private static final UUID FIXTURE_ISSUER =
      UUID.fromString("ec88e6f1-b2a3-46cc-b84a-79c714aea398");
  private static final BlockPos FIXTURE_RESCUE_SITE = new BlockPos(1600, 220, 350);
  private static final Field SHOWN = field("shown");
  private static final Field FILTER = field("filter");

  private JournalSourcesCase() {}

  // Attach after the verified freight pickup and the normal Character -> Journal entry.
  static void addToOpenJournal(ClientTest test) {
    var setup = new Setup();
    test.step(
        "Stage a fixture resident acceptance and rescue ledger entry beside live freight",
        () -> {
          var server = test.game.getSingleplayerServer();
          var client = test.game.player;
          if (server == null || client == null)
            throw new AssertionError("The mixed Journal requires the integrated freight fixture");
          UUID owner = client.getUUID();
          setup.staged = server.submit(() -> stage(server.getPlayerList().getPlayer(owner)));
        });
    test.await(
        "The default All tab receives and displays all three exact acceptance records",
        180,
        () -> {
          if (!setup.ready() || !(test.game.screen instanceof QuestJournalScreen journal))
            return false;
          var expected = setup.staged.join();
          var rows = shown(journal);
          return read(FILTER, journal) == null
              && rows.size() == 3
              && rows.stream().map(Active::key).collect(Collectors.toSet()).equals(expected.keys())
              && rows.stream().anyMatch(row -> resident(row, expected.resident()))
              && rows.stream().anyMatch(row -> freight(row, expected.freight()))
              && rows.stream().anyMatch(row -> rescue(row, expected.rescue()))
              && visibleRow(journal, RESIDENT_TITLE)
              && visibleRow(journal, FREIGHT_TITLE)
              && visibleRow(journal, RESCUE_TITLE);
        });
    filter(test, setup, Source.RESIDENTS, "residents", RESIDENT_TITLE);
    filter(test, setup, Source.RESCUES, "rescues", RESCUE_TITLE);
    filter(test, setup, Source.FREIGHT, "freight", FREIGHT_TITLE);
    test.step("Restore All in the mixed Journal", () -> test.click(JOURNAL + "all"));
    test.check(
        "All restores the same three acceptance records after filtering",
        () ->
            test.game.screen instanceof QuestJournalScreen journal
                && read(FILTER, journal) == null
                && shown(journal).size() == 3
                && shown(journal).stream()
                    .map(Active::key)
                    .collect(Collectors.toSet())
                    .equals(setup.staged.join().keys()));
  }

  private static Expected stage(ServerPlayer player) {
    if (player == null) throw new AssertionError("The connected fixture player is not registered");
    var freight =
        FreightQuests.active(player)
            .filter(FreightQuests.Active::cargoPickedUp)
            .orElseThrow(
                () -> new AssertionError("A live, in-transit freight contract is required"));
    var residentQuests = QuestCapabilities.get(player).orElseThrow();
    if (residentQuests.hasActive(FISH) || !RescueProgress.snapshot(player).active().isEmpty())
      throw new AssertionError("The freight fixture already contains a mixed Journal setup");

    // Deliberately stage provider-owned acceptance only. Separate cases exercise the entry UIs.
    var resident =
        ActiveQuest.create(
            FISH,
            FIXTURE_ISSUER,
            Component.literal("Journal fixture resident"),
            FISHERMAN,
            player.serverLevel().dimension().location(),
            player.serverLevel().getGameTime(),
            1,
            null);
    residentQuests.add(resident);
    acceptFixtureRescue(player);
    var rescue =
        RescueProgress.snapshot(player).active().stream()
            .filter(entry -> entry.site().equals(FIXTURE_RESCUE_SITE))
            .findFirst()
            .orElseThrow(() -> new AssertionError("The rescue fixture acceptance is missing"));
    return new Expected(
        new Key(Source.RESIDENTS, resident.instance().toString()),
        new Key(Source.FREIGHT, freight.questId() + "/" + freight.acceptance()),
        new Key(Source.RESCUES, rescue.acceptance().toString()));
  }

  private static void acceptFixtureRescue(ServerPlayer player) {
    try {
      Method accept =
          RescueProgress.class.getDeclaredMethod("accept", ServerPlayer.class, BlockPos.class);
      if (!accept.trySetAccessible())
        throw new AssertionError("Cannot access the rescue fixture entry point");
      accept.invoke(null, player, FIXTURE_RESCUE_SITE);
    } catch (ReflectiveOperationException failure) {
      throw new AssertionError("Could not stage the native rescue ledger entry", failure);
    }
  }

  private static void filter(
      ClientTest test, Setup setup, Source source, String button, String title) {
    test.step("Select the " + button + " Journal filter", () -> test.click(JOURNAL + button));
    test.check(
        "The " + button + " filter keeps only its original acceptance and visible row",
        () ->
            test.game.screen instanceof QuestJournalScreen journal
                && read(FILTER, journal) == source
                && shown(journal).size() == 1
                && shown(journal).getFirst().key().equals(setup.staged.join().forSource(source))
                && visibleRow(journal, title));
  }

  private static boolean resident(Active row, Key expected) {
    return row.key().equals(expected)
        && key(row.title(), RESIDENT_TITLE)
        && row.required() == 3
        && !row.objective().getString().isBlank();
  }

  private static boolean freight(Active row, Key expected) {
    return row.key().equals(expected)
        && key(row.title(), FREIGHT_TITLE)
        && key(row.status(), JOURNAL + "status.transit")
        && row.location().isPresent();
  }

  private static boolean rescue(Active row, Key expected) {
    return row.key().equals(expected)
        && key(row.title(), RESCUE_TITLE)
        && key(row.objective(), "aeroscapes_reimagine.rescue.supplies")
        && row.location().filter(loc -> loc.pos().equals(FIXTURE_RESCUE_SITE)).isPresent();
  }

  private static boolean visibleRow(QuestJournalScreen journal, String title) {
    return journal.children().stream()
        .filter(AbstractWidget.class::isInstance)
        .map(AbstractWidget.class::cast)
        .anyMatch(widget -> widget.visible && key(widget.getMessage(), title));
  }

  private static boolean key(Component component, String key) {
    return component.getContents() instanceof TranslatableContents text
        && text.getKey().equals(key);
  }

  private static List<Active> shown(QuestJournalScreen journal) {
    return ((List<?>) read(SHOWN, journal)).stream().map(Active.class::cast).toList();
  }

  private static Field field(String name) {
    try {
      Field field = QuestJournalScreen.class.getDeclaredField(name);
      if (!field.trySetAccessible())
        throw new AssertionError("Cannot inspect the client Journal " + name);
      return field;
    } catch (NoSuchFieldException failure) {
      throw new AssertionError("Cannot inspect the client Journal " + name, failure);
    }
  }

  private static Object read(Field field, QuestJournalScreen journal) {
    try {
      return field.get(journal);
    } catch (IllegalAccessException failure) {
      throw new AssertionError(failure);
    }
  }

  private static final class Setup {
    CompletableFuture<Expected> staged;

    boolean ready() {
      return staged != null && staged.isDone();
    }
  }

  private record Expected(Key resident, Key freight, Key rescue) {
    Set<Key> keys() {
      return Set.of(resident, freight, rescue);
    }

    Key forSource(Source source) {
      return switch (source) {
        case RESIDENTS -> resident;
        case FREIGHT -> freight;
        case RESCUES -> rescue;
      };
    }
  }
}
