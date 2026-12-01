package dev.aeroscapes.quests.errands;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aeroscapes.quests.errands.ResidentErrandConditions.Need;
import dev.otectus.mcaquests.api.McaQuestsApi;
import dev.otectus.mcaquests.api.PollingObjective;
import dev.otectus.mcaquests.api.QuestDialogueHooks;
import dev.otectus.mcaquests.api.event.QuestAcceptedEvent;
import dev.otectus.mcaquests.api.event.QuestFailedEvent;
import dev.otectus.mcaquests.compat.McaCompat;
import dev.otectus.mcaquests.quest.QuestDefinition;
import dev.otectus.mcaquests.quest.QuestManager;
import dev.otectus.mcaquests.quest.condition.QuestContext;
import dev.otectus.mcaquests.quest.guidance.GuidanceKind;
import dev.otectus.mcaquests.quest.guidance.GuidanceTarget;
import dev.otectus.mcaquests.quest.objective.ItemDeliveryObjective;
import dev.otectus.mcaquests.quest.objective.ObjectiveProgress;
import dev.otectus.mcaquests.quest.objective.QuestObjective;
import dev.otectus.mcaquests.quest.objective.QuestObjectiveType;
import dev.otectus.mcaquests.quest.situation.QuestDefinitions;
import dev.otectus.mcaquests.state.ActiveQuest;
import dev.otectus.mcaquests.state.DeadGiversData;
import dev.otectus.mcaquests.state.QuestCapabilities;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class ResidentQuests {
  private static final String NAMESPACE = "aeroscapes_reimagine";
  private static final String TARGET_NAME = "resident_target_name";
  private static final String TARGET_VILLAGE = "resident_target_village";
  private static final String TARGET_POS = "resident_target_pos";
  private static final String KITCHEN_SCAN_RETRY = "resident_kitchen_scan_retry";
  private static final String KEEPSAKE = "aeroscapes_family_keepsake";
  private static final WeakHashMap<ServerPlayer, CureAttempt> CURES = new WeakHashMap<>();
  private static QuestObjectiveType<ResidentAction> objectiveType;
  private static QuestObjectiveType<ResidentSupplies> suppliesType;

  private ResidentQuests() {}

  public static void register() {
    ResidentErrandConditions.register();
    objectiveType =
        McaQuestsApi.registerObjective(
            id("resident_action"),
            Codec.STRING
                .xmap(value -> Action.valueOf(value.toUpperCase(Locale.ROOT)), Action::key)
                .fieldOf("action")
                .xmap(ResidentAction::new, ResidentAction::action));
    suppliesType =
        McaQuestsApi.registerObjective(
            id("resident_supplies"),
            RecordCodecBuilder.mapCodec(
                builder ->
                    builder
                        .group(
                            BuiltInRegistries.ITEM
                                .byNameCodec()
                                .fieldOf("item")
                                .forGetter(ResidentSupplies::item),
                            Codec.intRange(1, 64)
                                .fieldOf("count")
                                .forGetter(ResidentSupplies::count))
                        .apply(builder, ResidentSupplies::new)));
    QuestDialogueHooks.addResolver(
        id("resident_targets").toString(), ResidentQuests::questDialogue);
    var bus = NeoForge.EVENT_BUS;
    bus.addListener(ResidentQuests::accepted);
    bus.addListener(ResidentQuests::findKeepsake);
    bus.addListener(ResidentQuests::discarded);
    bus.addListener(ResidentFlightRoutes::tick);
    ResidentErrandJournal.register(bus);
  }

  private static void discarded(EntityLeaveLevelEvent event) {
    if (!(event.getLevel() instanceof ServerLevel level)) return;
    var removed = event.getEntity();
    if (removed.getRemovalReason() != Entity.RemovalReason.DISCARDED
        || !McaCompat.isMcaVillager(removed)) return;
    DeadGiversData.get(level.getServer())
        .record(removed.getUUID(), level.getServer().overworld().getGameTime());
    for (var player : level.getServer().getPlayerList().getPlayers()) {
      QuestCapabilities.get(player)
          .ifPresent(
              data ->
                  List.copyOf(data.byVillager(removed.getUUID())).stream()
                      .filter(active -> owns(active.questId()))
                      .forEach(
                          active ->
                              QuestDefinitions.resolve(active.questId())
                                  .ifPresent(
                                      base ->
                                          QuestManager.failQuest(
                                              player,
                                              active,
                                              active.resolve(base),
                                              QuestFailedEvent.Reason.GIVER_DIED,
                                              removed,
                                              data))));
    }
  }

  public static ResourceLocation id(String name) {
    return ResourceLocation.fromNamespaceAndPath(NAMESPACE, name);
  }

  static Component line(String key, Object... arguments) {
    return Component.translatable(NAMESPACE + ".resident." + key, arguments);
  }

  static boolean owns(ResourceLocation quest) {
    return quest.getNamespace().equals(NAMESPACE);
  }

  private static void accepted(QuestAcceptedEvent event) {
    if (!owns(event.getQuestId()) || event.getVillager() == null) return;
    var player = event.getPlayer();
    var giver = event.getVillager();
    QuestCapabilities.get(player)
        .ifPresent(
            data ->
                data.find(event.getQuestId(), giver.getUUID())
                    .ifPresent(
                        active -> {
                          var definition = active.resolve(event.getDefinition());
                          for (int i = 0; i < definition.objectives().size(); i++) {
                            if (!(definition.objectives().get(i) instanceof ResidentAction action))
                              continue;
                            var context = new QuestContext(player, giver, data, event.getQuestId());
                            action.bind(context, active, active.progress(i));
                          }
                        }));
  }

  private static Component questDialogue(
      ServerPlayer player,
      Entity giver,
      QuestDefinition definition,
      String state,
      Component fallback) {
    if (giver == null || !owns(definition.id()) || !state.equals("offer")) return null;
    return QuestCapabilities.get(player)
        .map(
            data ->
                lineForOffer(
                    new QuestContext(player, giver, data, definition.id()), definition, fallback))
        .orElse(fallback);
  }

  private static Component lineForOffer(
      QuestContext context, QuestDefinition definition, Component fallback) {
    for (var objective : definition.objectives()) {
      if (objective instanceof ResidentAction action && action.action.named()) {
        return ResidentErrandConditions.recipient(context, action.action.need)
            .<Component>map(
                recipient ->
                    line("offer." + action.action.key(), recipient.name(), recipient.village()))
            .orElse(fallback);
      }
    }
    return fallback;
  }

  public static void conversed(ServerPlayer player, Entity villager) {
    if (!McaCompat.canPlayerInteract(player, villager)
        || villager.getPersistentData().contains("aeroscapes_keeper_scene")) return;
    ResidentFlightRoutes.talked(player, villager);
    boolean delivered = false;
    for (BoundAction job : actions(player)) {
      if (job.action != Action.LOCAL_MESSAGE && job.action != Action.ISLAND_MESSAGE) continue;
      if (job.progress.count() == 0 && villager.getUUID().equals(job.progress.targetUuid())) {
        job.progress.setCount(1);
        player.sendSystemMessage(
            line("message.received", McaCompat.getVillagerDisplayName(villager)));
        delivered = true;
      }
    }
    if (delivered) {
      QuestManager.settleProgress(player);
      return;
    }
    var profession = McaCompat.getProfessionId(villager).map(ResourceLocation::getPath).orElse("");
    String role =
        switch (profession) {
          case "fisherman" -> "fisherman";
          case "farmer" -> "farmer";
          case "guard", "archer" -> "guard";
          case "cook" -> "cook";
          case "librarian", "cartographer" -> "librarian";
          default -> "resident";
        };
    player.sendSystemMessage(
        line(
            "conversation",
            McaCompat.getVillagerDisplayName(villager),
            line(
                "conversation."
                    + role
                    + "."
                    + ResidentErrandConditions.season(player.serverLevel()))));
  }

  public static void inspectRemedy(ServerPlayer player, Entity target) {
    if (target == null
        || !McaCompat.canPlayerInteract(player, target)
        || player.getAbilities().instabuild
        || !player.getMainHandItem().is(Items.GOLDEN_APPLE)
        || !McaCompat.isInfected(target)) return;
    for (BoundAction job : actions(player)) {
      if (job.action == Action.FAMILY_REMEDY
          && job.progress.count() == 0
          && target.getUUID().equals(job.progress.targetUuid())) {
        CURES.put(
            player,
            new CureAttempt(target, player.getMainHandItem().getCount(), job.active.instance()));
        return;
      }
    }
  }

  public static void confirmRemedy(ServerPlayer player) {
    CureAttempt attempt = CURES.remove(player);
    if (attempt == null
        || !attempt.patient.isAlive()
        || attempt.patient.level() != player.level()
        || McaCompat.isInfected(attempt.patient)) return;
    var held = player.getMainHandItem();
    if ((!held.isEmpty() && !held.is(Items.GOLDEN_APPLE)) || held.getCount() != attempt.count - 1)
      return;
    for (BoundAction job : actions(player)) {
      if (job.active.isInstance(attempt.instance)
          && job.action == Action.FAMILY_REMEDY
          && attempt.patient.getUUID().equals(job.progress.targetUuid())) {
        job.progress.setCount(1);
        player.sendSystemMessage(
            line("remedy.recovered", McaCompat.getVillagerDisplayName(attempt.patient)));
        QuestManager.settleProgress(player);
        return;
      }
    }
  }

  private static void findKeepsake(PlayerInteractEvent.RightClickBlock event) {
    if (!(event.getEntity() instanceof ServerPlayer player)
        || event.getHand() != InteractionHand.MAIN_HAND
        || !event.getItemStack().isEmpty()) return;
    for (BoundAction job : actions(player)) {
      var extra = job.progress.extra();
      if (job.action != Action.KEEPSAKE
          || !extra.contains(TARGET_POS)
          || extra.hasUUID(KEEPSAKE)
          || !event.getPos().equals(BlockPos.of(extra.getLong(TARGET_POS)))
          || !player
              .serverLevel()
              .getBlockState(event.getPos())
              .is(net.minecraft.tags.BlockTags.BEDS)) {
        continue;
      }
      var memory = new ItemStack(Items.KNOWLEDGE_BOOK);
      var signature = new CompoundTag();
      signature.putUUID(KEEPSAKE, job.active.instance());
      memory.set(DataComponents.CUSTOM_DATA, CustomData.of(signature));
      memory.set(DataComponents.CUSTOM_NAME, line("keepsake.item"));
      if (!player.getInventory().add(memory)) {
        player.sendSystemMessage(line("keepsake.inventory_full"));
        return;
      }
      extra.putUUID(KEEPSAKE, job.active.instance());
      player.sendSystemMessage(line("keepsake.found"));
      event.setCanceled(true);
      event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
      QuestManager.settleProgress(player);
      return;
    }
  }

  public static void kitchenWorked(ServerLevel level, Entity resident) {
    for (ServerPlayer player : level.players()) {
      for (BoundAction job : actions(player)) {
        if (job.action != Action.KITCHEN || job.progress.count() != 1) continue;
        BlockPos anchor = BlockPos.of(job.progress.extra().getLong(TARGET_POS));
        if (ResidentRepairSites.usable(level, anchor, Need.KITCHEN)
            && ResidentRepairSites.cooked(level, anchor, resident)) {
          job.progress.setCount(2);
        }
      }
    }
  }

  private static List<BoundAction> actions(ServerPlayer player) {
    return QuestCapabilities.get(player).stream()
        .flatMap(data -> data.active().stream())
        .filter(
            active ->
                owns(active.questId())
                    && !active.rewardClaimed()
                    && active.dimension().equals(player.serverLevel().dimension().location()))
        .mapMulti(
            (ActiveQuest active, java.util.function.Consumer<BoundAction> consume) ->
                QuestDefinitions.resolve(active.questId())
                    .map(active::resolve)
                    .ifPresent(
                        definition -> {
                          for (int i = 0; i < definition.objectives().size(); i++) {
                            if (definition.objectives().get(i) instanceof ResidentAction action) {
                              var progress = active.progress(i);
                              if (!action.action.repair()
                                  || !progress.extra().contains(TARGET_POS)
                                  || !ResidentRepairSites.paid(
                                      player.serverLevel(),
                                      BlockPos.of(progress.extra().getLong(TARGET_POS)))) {
                                consume.accept(new BoundAction(active, action.action, progress));
                              }
                            }
                          }
                        }))
        .toList();
  }

  private static int keepsakeSlot(ServerPlayer player, ObjectiveProgress progress) {
    var extra = progress.extra();
    if (!extra.hasUUID(KEEPSAKE)) return -1;
    UUID signature = extra.getUUID(KEEPSAKE);
    var inventory = player.getInventory();
    for (int slot = 0; slot < inventory.items.size(); slot++) {
      var custom = inventory.getItem(slot).get(DataComponents.CUSTOM_DATA);
      if (custom == null) continue;
      var data = custom.copyTag();
      if (data.hasUUID(KEEPSAKE) && data.getUUID(KEEPSAKE).equals(signature)) return slot;
    }
    return -1;
  }

  private enum Action {
    LOCAL_MESSAGE(Need.LOCAL_MESSAGE),
    ISLAND_MESSAGE(Need.ISLAND_MESSAGE),
    FAMILY_REMEDY(Need.FAMILY_REMEDY),
    KEEPSAKE(Need.KEEPSAKE),
    WELL(Need.WELL),
    KITCHEN(Need.KITCHEN);

    private final Need need;

    Action(Need need) {
      this.need = need;
    }

    String key() {
      return name().toLowerCase(Locale.ROOT);
    }

    boolean named() {
      return this == LOCAL_MESSAGE || this == ISLAND_MESSAGE || this == FAMILY_REMEDY;
    }

    boolean repair() {
      return this == WELL || this == KITCHEN;
    }
  }

  private record BoundAction(ActiveQuest active, Action action, ObjectiveProgress progress) {}

  private record CureAttempt(Entity patient, int count, UUID instance) {}

  // Provider's explicit deliveries allow partial deposits. Keep the same inventory
  // counting, but consume supplies only during the final completion transaction.
  private record ResidentSupplies(Item item, int count) implements QuestObjective {
    private ItemDeliveryObjective delivery() {
      return new ItemDeliveryObjective(item, count, true);
    }

    @Override
    public QuestObjectiveType<?> type() {
      return suppliesType;
    }

    @Override
    public Component describe() {
      return delivery().describe();
    }

    @Override
    public ItemStack icon() {
      return new ItemStack(item);
    }

    @Override
    public int required() {
      return count;
    }

    @Override
    public int current(ServerPlayer player, ObjectiveProgress progress) {
      return delivery().current(player, progress);
    }

    @Override
    public boolean isSatisfied(ServerPlayer player, ObjectiveProgress progress) {
      return delivery().isSatisfied(player, progress);
    }

    @Override
    public void consumeOnTurnIn(ServerPlayer player, ObjectiveProgress progress) {
      delivery().consumeOnTurnIn(player, progress);
    }
  }

  private record ResidentAction(Action action) implements PollingObjective {
    void bind(QuestContext context, ActiveQuest active, ObjectiveProgress progress) {
      var extra = progress.extra();
      if (action.named()) {
        ResidentErrandConditions.recipient(context, action.need)
            .ifPresent(
                recipient -> {
                  progress.setTargetUuid(recipient.person());
                  extra.putString(TARGET_NAME, recipient.name().getString());
                  extra.putString(TARGET_VILLAGE, recipient.village());
                  extra.putLong(TARGET_POS, recipient.position().asLong());
                });
      } else {
        var point =
            action.repair()
                ? ResidentRepairSites.find(context.level(), context.villager(), action.need)
                : ResidentErrandConditions.keepsake(context.level(), context.villager());
        point.ifPresent(pos -> extra.putLong(TARGET_POS, pos.asLong()));
      }
      if (!extra.contains(TARGET_POS)) {
        QuestDefinitions.resolve(active.questId())
            .ifPresent(
                base ->
                    QuestManager.failQuest(
                        context.player(),
                        active,
                        active.resolve(base),
                        QuestFailedEvent.Reason.TARGET_LOST,
                        context.villager(),
                        context.data()));
      }
    }

    @Override
    public QuestObjectiveType<?> type() {
      return objectiveType;
    }

    @Override
    public Component describe() {
      return line("objective." + action.key());
    }

    @Override
    public Component describe(
        ServerPlayer player, ActiveQuest active, ObjectiveProgress progress, ServerLevel level) {
      var extra = progress.extra();
      if (action.named() && extra.contains(TARGET_NAME)) {
        return line(
            "target." + action.key(),
            extra.getString(TARGET_NAME),
            extra.getString(TARGET_VILLAGE));
      }
      return describe();
    }

    @Override
    public int required() {
      return action == Action.KITCHEN ? 2 : 1;
    }

    @Override
    public int current(ServerPlayer player, ObjectiveProgress progress) {
      if (action == Action.KEEPSAKE) return keepsakeSlot(player, progress) >= 0 ? 1 : 0;
      return Math.min(progress.count(), required());
    }

    @Override
    public boolean isSatisfied(ServerPlayer player, ObjectiveProgress progress) {
      var extra = progress.extra();
      if (action.repair()
          && extra.contains(TARGET_POS)
          && ResidentRepairSites.paid(player.serverLevel(), BlockPos.of(extra.getLong(TARGET_POS))))
        return false;
      return current(player, progress) >= required();
    }

    @Override
    public void consumeOnTurnIn(ServerPlayer player, ObjectiveProgress progress) {
      if (action == Action.KEEPSAKE) {
        int slot = keepsakeSlot(player, progress);
        if (slot >= 0) player.getInventory().removeItem(slot, 1);
      } else if (action.repair()) {
        var extra = progress.extra();
        ResidentRepairSites.claim(player.serverLevel(), BlockPos.of(extra.getLong(TARGET_POS)));
      }
    }

    @Override
    public Optional<GuidanceTarget> guidance(
        ServerPlayer player, ActiveQuest active, ObjectiveProgress progress, ServerLevel level) {
      if (!progress.extra().contains(TARGET_POS) || isSatisfied(player, progress))
        return Optional.empty();
      Entity named = progress.targetUuid() == null ? null : level.getEntity(progress.targetUuid());
      if (named != null) {
        return Optional.of(
            GuidanceTarget.ofEntity(named, GuidanceKind.VILLAGER, named.getDisplayName()));
      }
      var dimension = ResourceKey.create(Registries.DIMENSION, active.dimension());
      var position = BlockPos.of(progress.extra().getLong(TARGET_POS));
      return Optional.of(
          GuidanceTarget.ofPos(
              position,
              dimension,
              GuidanceKind.STRUCTURE,
              describe(player, active, progress, level),
              3,
              false));
    }

    @Override
    public boolean isEventDriven() {
      return action != Action.KEEPSAKE;
    }

    @Override
    public boolean poll(ServerPlayer player, ActiveQuest active, ObjectiveProgress progress) {
      var level = player.serverLevel();
      if (!active.dimension().equals(level.dimension().location())
          || !progress.extra().contains(TARGET_POS)) return false;
      BlockPos anchor = BlockPos.of(progress.extra().getLong(TARGET_POS));
      if (progress.targetUuid() != null
          && progress.count() == 0
          && DeadGiversData.get(level.getServer()).isDead(progress.targetUuid())) {
        failLost(player, active);
        return true;
      }
      if (action.repair() && ResidentRepairSites.paid(level, anchor)) {
        failLost(player, active);
        return true;
      }
      if (progress.count() != 0
          || !action.repair()
          || player.distanceToSqr(Vec3.atCenterOf(anchor)) > 144
          || !ResidentRepairSites.usable(level, anchor, action.need)) return false;
      if (action == Action.KITCHEN) {
        long now = level.getGameTime();
        if (progress.extra().getLong(KITCHEN_SCAN_RETRY) > now) return false;
        if (!ResidentRepairSites.scanKitchen(level, anchor)) {
          progress.extra().putLong(KITCHEN_SCAN_RETRY, now + 100);
          return false;
        }
        progress.extra().remove(KITCHEN_SCAN_RETRY);
      }
      progress.setCount(1);
      return true;
    }

    private static void failLost(ServerPlayer player, ActiveQuest active) {
      // The provider removes active instances as part of failure. Wait until the polling pass ends.
      player
          .getServer()
          .tell(
              new net.minecraft.server.TickTask(
                  player.getServer().getTickCount(),
                  () ->
                      QuestCapabilities.get(player)
                          .ifPresent(
                              data ->
                                  QuestDefinitions.resolve(active.questId())
                                      .ifPresent(
                                          base ->
                                              QuestManager.failQuest(
                                                  player,
                                                  active,
                                                  active.resolve(base),
                                                  QuestFailedEvent.Reason.TARGET_LOST,
                                                  QuestManager.resolveGiver(player, active),
                                                  data)))));
    }
  }
}
