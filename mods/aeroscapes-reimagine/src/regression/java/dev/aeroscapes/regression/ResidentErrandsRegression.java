package dev.aeroscapes.regression;

import com.mojang.logging.LogUtils;
import dev.aeroscapes.quests.errands.ResidentErrandJournal;
import dev.otectus.mcaquests.compat.McaCompat;
import dev.otectus.mcaquests.quest.QuestManager;
import dev.otectus.mcaquests.quest.situation.QuestDefinitions;
import dev.otectus.mcaquests.state.ActiveQuest;
import dev.otectus.mcaquests.state.QuestCapabilities;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = "aeroscapes_regression", value = Dist.DEDICATED_SERVER)
public final class ResidentErrandsRegression {
  private static final ResourceLocation FISH =
      ResourceLocation.parse("aeroscapes_reimagine:fisherman_raw_fish");
  private static final ResourceLocation FISHERMAN =
      ResourceLocation.withDefaultNamespace("fisherman");
  private static final UUID FIRST = UUID.fromString("e0150000-0000-0000-0000-000000000001");
  private static final UUID SECOND = UUID.fromString("e0150000-0000-0000-0000-000000000002");

  private ResidentErrandsRegression() {}

  @SubscribeEvent
  public static void register(RegisterCommandsEvent event) {
    if (!ModList.get().isLoaded("mcaquests")) return;
    event
        .getDispatcher()
        .register(
            Commands.literal("aeroscapes-residents-regression")
                .requires(source -> source.hasPermission(4))
                .executes(
                    context -> {
                      verify(context.getSource().getLevel());
                      return 1;
                    }));
  }

  static void verify(ServerLevel level) {
    require(level.getServer().isDedicatedServer(), "Use a disposable dedicated server");
    var place = Vec3.atBottomCenterOf(level.getSharedSpawnPos()).add(0, 1, 0);
    var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager"));
    var issuer = type.create(level);
    require(issuer != null && McaCompat.isMcaVillager(issuer), "Expected the pinned MCA entity");
    issuer.setCustomName(Component.literal("Errand test resident"));
    issuer.setPos(place.add(1, 0, 0));
    require(level.addFreshEntity(issuer), "Fixture resident joins this level");
    try {
      var definition = QuestDefinitions.resolve(FISH).orElseThrow();
      require(
          QuestDefinitions.resolve(ResourceLocation.parse("mcaquests:template_fisherman_catch"))
              .isEmpty(),
          "The bundled fisherman task is suppressed");
      CompoundTag saved;
      UUID firstInstance;
      try (var first = TestShipPlayerSession.create(level, FIRST, "ErrandFirst", place, null)) {
        var player = first.player;
        var active = start(player, issuer);
        firstInstance = active.instance();
        player.getInventory().setItem(0, new ItemStack(Items.COD, 2));
        player.getInventory().setItem(1, new ItemStack(Items.COOKED_COD));
        var row = ResidentErrandJournal.active(player).getFirst();
        require(row.current() == 2 && row.required() == 3, "Only the carried raw cod counts");
        require(
            !QuestManager.turnIn(player, issuer, FISH, firstInstance),
            "Short supply cannot be handed in");
        require(
            player.getInventory().getItem(0).getCount() == 2, "Short supply stays with the player");
        saved = player.saveWithoutId(new CompoundTag());
      }
      try (var outsider =
          TestShipPlayerSession.create(level, SECOND, "ErrandSecond", place, null)) {
        require(
            ResidentErrandJournal.active(outsider.player).isEmpty(),
            "The second player sees no first-player entry");
        require(
            !ResidentErrandJournal.abandon(outsider.player, firstInstance),
            "The second player cannot abandon the first player's entry");
      }
      try (var reopened = TestShipPlayerSession.create(level, FIRST, "ErrandFirst", place, saved)) {
        var player = reopened.player;
        var row = ResidentErrandJournal.active(player).getFirst();
        require(
            row.current() == 2 && row.key().acceptance().equals(firstInstance.toString()),
            "Reload preserves the same instance and its carried progress");
        player.getInventory().getItem(0).grow(1);
        require(
            QuestManager.turnIn(player, issuer, FISH, firstInstance), "Final hand-in pays once");
        require(
            player.getInventory().getItem(0).isEmpty()
                || player.getInventory().getItem(0).is(Items.EMERALD),
            "Full hand-in consumed exactly the required raw cod");
        require(
            player.getInventory().countItem(Items.EMERALD) == 1, "Exactly one emerald was paid");
        require(
            !QuestManager.turnIn(player, issuer, FISH, firstInstance),
            "Repeated turn-in cannot pay");
        require(
            ResidentErrandJournal.history(player).stream()
                .anyMatch(
                    entry ->
                        entry.row().completed()
                            && entry
                                .row()
                                .title()
                                .equals(
                                    definition.title(
                                        dev.otectus.mcaquests.quest.template.PlaceholderResolver
                                            .forPlayer(player)))),
            "Provider completion appears in recent history");
        var stale = start(player, issuer);
        require(
            ResidentErrandJournal.abandon(player, stale.instance()),
            "Owner can abandon a current instance");
        var retry = start(player, issuer);
        require(
            !ResidentErrandJournal.abandon(player, stale.instance()),
            "Old token cannot abandon retry");
        require(
            ResidentErrandJournal.abandon(player, retry.instance()),
            "Retry remains independently active");
      }
    } finally {
      issuer.discard();
    }
    LogUtils.getLogger()
        .info(
            "Resident errands regression passed: two players, save/reopen, hand-in, payout and"
                + " abandonment");
  }

  private static ActiveQuest start(ServerPlayer player, Entity issuer) {
    var level = player.serverLevel();
    var data = QuestCapabilities.get(player).orElseThrow();
    var active =
        ActiveQuest.create(
            FISH,
            issuer.getUUID(),
            issuer.getDisplayName(),
            FISHERMAN,
            level.dimension().location(),
            level.getGameTime(),
            1,
            null);
    data.add(active);
    return active;
  }

  private static void require(boolean condition, String failure) {
    if (!condition) throw new IllegalStateException(failure);
  }
}
