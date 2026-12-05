package dev.aeroscapes.equipment.tailoring;

import dev.aeroscapes.equipment.tailoring.TailoringNetwork.Requirement;
import dev.aeroscapes.equipment.workshop.WorkshopQuality;
import dev.aeroscapes.progression.PracticeActions;
import dev.aeroscapes.progression.ProfessionDiscipline;
import dev.aeroscapes.races.ProfessionProgression;
import harmonised.pmmo.api.APIUtils;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import xox.labvorty.weaversparadise.blocks.entities.ClothcraftingStationBlockEntity;
import xox.labvorty.weaversparadise.data.recipes.ClothcraftingRecipe;
import xox.labvorty.weaversparadise.data.recipes.ClothcraftingRecipeInput;
import xox.labvorty.weaversparadise.gui.menu.ClothcraftingMenu;
import xox.labvorty.weaversparadise.init.WeaversParadiseItems;
import xox.labvorty.weaversparadise.init.WeaversParadiseRecipes;

public final class Tailoring {
  private static final ProfessionDiscipline DISCIPLINE = ProfessionDiscipline.TAILORING;
  private static final String PACK = "aeroscapes_reimagine";
  private static final String PATTERN_FOLDER = "tailoring/";
  private static final String MANUAL_PATTERNS = "AeroscapesHandSewnPatterns";
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PACK);

  static final DeferredItem<TailoringPieces> CUT_CLOTH =
      ITEMS.registerItem("cut_cloth", TailoringPieces::new);
  static final DeferredItem<TailoringPieces> CUT_LEATHER =
      ITEMS.registerItem("cut_leather", TailoringPieces::new);

  private Tailoring() {}

  public static void register(IEventBus bus) {
    ITEMS.register(bus);
    if (!ModList.get().isLoaded("weaversparadise")) return;
    bus.addListener(TailoringNetwork::register);
    NeoForge.EVENT_BUS.addListener(Tailoring::tick);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, WeaversTemperature::scopeHeadModifiers);
    TailoringSupplies.register();
  }

  private static void tick(PlayerTickEvent.Post event) {
    if (!(event.getEntity() instanceof ServerPlayer player)
        || !(player.containerMenu instanceof ClothcraftingMenu menu)) return;
    var station = station(player, menu);
    if (station == null) return;
    update(player, menu, station);
  }

  static void act(ServerPlayer player, TailoringNetwork.Action action) {
    if (!(player.containerMenu instanceof ClothcraftingMenu menu)
        || menu.containerId != action.menu()) return;
    var station = station(player, menu);
    if (station == null) return;
    var session = active(station);
    int button = action.button();
    if (button == TailoringNetwork.TAKE) {
      take(player, station);
    } else if (session == null
        && (button == TailoringNetwork.SEW || button == TailoringNetwork.QUICK)) {
      start(player, menu, station, button == TailoringNetwork.QUICK);
    } else if (session != null
        && session.menuId == menu.containerId
        && session.owner.equals(player.getUUID())
        && button >= TailoringNetwork.FIRST_DIRECTION
        && button < TailoringNetwork.FIRST_DIRECTION + 4) {
      int elapsed = session.elapsed(player.serverLevel().getGameTime());
      if (elapsed < session.recipe.value().getGameDuration() && elapsed >= session.nextStitch) {
        session.stitches.enter(button - TailoringNetwork.FIRST_DIRECTION);
        session.nextStitch = elapsed + 1;
      }
    }
    update(player, menu, station);
  }

  private static ClothcraftingStationBlockEntity station(
      ServerPlayer player, ClothcraftingMenu menu) {
    var level = player.serverLevel();
    var pos = new BlockPos(menu.x, menu.y, menu.z);
    return !player.isSpectator()
            && menu.world == level
            && level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
            && menu.stillValid(player)
            && level.getBlockEntity(pos) instanceof ClothcraftingStationBlockEntity station
        ? station
        : null;
  }

  private static Session active(ClothcraftingStationBlockEntity station) {
    var storage = (TailoringOrder.Storage) station;
    var session = storage.aeroscapes$session();
    if (session == null) return null;
    var owner = station.getLevel().getServer().getPlayerList().getPlayer(session.owner);
    if (owner != null
        && owner.containerMenu instanceof ClothcraftingMenu menu
        && session.menuId == menu.containerId
        && station(owner, menu) == station
        && session.inputMatches(station.getItem(0))) return session;
    storage.aeroscapes$session(null);
    return null;
  }

  private static RecipeHolder<ClothcraftingRecipe> recipe(
      ServerPlayer player, ClothcraftingStationBlockEntity station) {
    var input = station.getItem(0);
    if (input.isEmpty()) return null;
    return player
        .serverLevel()
        .getRecipeManager()
        .getRecipeFor(
            WeaversParadiseRecipes.CLOTHCRAFTING_TYPE.get(),
            new ClothcraftingRecipeInput(input),
            player.serverLevel())
        .filter(
            holder ->
                holder.value().getSpoolCost() > 0
                    && input.getCount() >= holder.value().getSpoolCost())
        .orElse(null);
  }

  private static void start(
      ServerPlayer player,
      ClothcraftingMenu menu,
      ClothcraftingStationBlockEntity station,
      boolean quick) {
    var pattern = recipe(player, station);
    var order = ((TailoringOrder.Storage) station).aeroscapes$order();
    if (access(player, pattern, order, quick) != Requirement.READY) return;
    if (quick) {
      finish(player, station, pattern, 0, true);
    } else {
      ((TailoringOrder.Storage) station)
          .aeroscapes$session(
              new Session(
                  player.getUUID(),
                  menu.containerId,
                  pattern,
                  station.getItem(0).copy(),
                  new SewingStitches(player.getRandom().nextLong()),
                  player.serverLevel().getGameTime()));
    }
  }

  private static Requirement access(
      ServerPlayer player,
      RecipeHolder<ClothcraftingRecipe> pattern,
      TailoringOrder order,
      boolean quick) {
    if (order != null) return Requirement.BUSY;
    if (pattern == null) return Requirement.PIECES;
    var tier = Tier.of(pattern.id());
    if (tier == Tier.WEAVING) return quick ? Requirement.QUICK_TALENT : Requirement.READY;
    if (tier.pattern != null && !knows(player, tier.pattern)) return Requirement.PATTERN_TALENT;
    if (needle(player) < 0) return Requirement.THREADED_NEEDLE;
    if (!quick) return Requirement.READY;
    if (!PracticeActions.personal(player) || !knows(player, tier.quick))
      return Requirement.QUICK_TALENT;
    return manualPatterns(player).getBoolean(pattern.id().toString())
        ? Requirement.READY
        : Requirement.HAND_SEWING;
  }

  private static void update(
      ServerPlayer player, ClothcraftingMenu menu, ClothcraftingStationBlockEntity station) {
    var session = active(station);
    var storage = (TailoringOrder.Storage) station;
    if (session != null
        && session.menuId == menu.containerId
        && session.owner.equals(player.getUUID())
        && session.elapsed(player.serverLevel().getGameTime())
            >= session.recipe.value().getGameDuration()) {
      storage.aeroscapes$session(null);
      var current = recipe(player, station);
      if (current != null
          && current.equals(session.recipe)
          && access(player, current, storage.aeroscapes$order(), false) == Requirement.READY) {
        finish(player, station, current, session.stitches.completed(), false);
      }
      session = null;
    }
    var last = (TailoringNetwork.ClientStatus) menu;
    var order = storage.aeroscapes$order();
    TailoringNetwork.Status status;
    if (session == null) {
      var pattern = recipe(player, station);
      boolean canTake = order != null && order.owner().equals(player.getUUID());
      status =
          new TailoringNetwork.Status(
              menu.containerId,
              canTake ? Requirement.TAKE : access(player, pattern, order, false),
              access(player, pattern, order, true),
              0,
              0,
              0,
              0,
              canTake ? order.outputs().getFirst() : ItemStack.EMPTY);
    } else if (session.menuId == menu.containerId && session.owner.equals(player.getUUID())) {
      status =
          new TailoringNetwork.Status(
              menu.containerId,
              Requirement.BUSY,
              Requirement.BUSY,
              session.recipe.value().getGameDuration()
                  - session.elapsed(player.serverLevel().getGameTime()),
              session.stitches.completed(),
              session.stitches.directions(),
              session.stitches.entered(),
              ItemStack.EMPTY);
    } else {
      status =
          new TailoringNetwork.Status(
              menu.containerId, Requirement.BUSY, Requirement.BUSY, 0, 0, 0, 0, ItemStack.EMPTY);
    }
    if (!status.equals(last.aeroscapes$tailoringStatus())) {
      last.aeroscapes$updateTailoring(status);
      PacketDistributor.sendToPlayer(player, status);
    }
  }

  private static boolean knows(ServerPlayer player, String talent) {
    return ProfessionProgression.hasTalent(player, DISCIPLINE, talent);
  }

  private static int needle(ServerPlayer player) {
    var inventory = player.getInventory();
    for (int i = 0; i < inventory.getContainerSize(); i++) {
      if (inventory.getItem(i).is(WeaversParadiseItems.NEEDLE_WITH_THREAD.get())) return i;
    }
    return -1;
  }

  private static void finish(
      ServerPlayer player,
      ClothcraftingStationBlockEntity station,
      RecipeHolder<ClothcraftingRecipe> pattern,
      int score,
      boolean quick) {
    var value = pattern.value();
    var result = value.resolve(score).orElse(null);
    if (result == null) return;
    var tier = Tier.of(pattern.id());
    int needleSlot = tier == Tier.WEAVING ? -1 : needle(player);
    if (tier != Tier.WEAVING && needleSlot < 0) return;
    var garment = result.result().copyWithCount(result.count());
    if (garment.isEmpty()) return;
    var outputs = new ArrayList<ItemStack>();
    outputs.add(garment);
    if (needleSlot >= 0) {
      WorkshopQuality.finishTailoring(player, garment, score, quick);
    }
    if (value.getSpoolReturnCount() > 0) {
      var returned = value.getSpoolReturn().copyWithCount(value.getSpoolReturnCount());
      if (!returned.isEmpty()) outputs.add(returned);
    }
    station.removeItem(0, value.getSpoolCost());
    if (needleSlot >= 0) player.getInventory().removeItem(needleSlot, 1);
    var order =
        new TailoringOrder(
            player.getUUID(),
            pattern.id(),
            !quick && needleSlot >= 0 && PracticeActions.personal(player),
            tier.practice,
            outputs);
    ((TailoringOrder.Storage) station).aeroscapes$order(order);
  }

  private static void take(ServerPlayer player, ClothcraftingStationBlockEntity station) {
    var storage = (TailoringOrder.Storage) station;
    var order = storage.aeroscapes$order();
    if (order == null || !order.owner().equals(player.getUUID())) return;
    storage.aeroscapes$order(null);
    for (var output : order.outputs()) ItemHandlerHelper.giveItemToPlayer(player, output);
    if (order.manual() && PracticeActions.personal(player)) {
      manualPatterns(player).putBoolean(order.pattern().toString(), true);
      APIUtils.addXp(DISCIPLINE.skill(), player, order.practice());
    }
  }

  private static CompoundTag manualPatterns(Player player) {
    var data = player.getPersistentData();
    var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
    if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, persisted);
    var patterns = persisted.getCompound(MANUAL_PATTERNS);
    if (!persisted.contains(MANUAL_PATTERNS)) persisted.put(MANUAL_PATTERNS, patterns);
    return patterns;
  }

  private enum Tier {
    WEAVING(null, null, 0),
    BASIC(null, "sewing_basic_quick", 36),
    REINFORCED("sewing_reinforced", "sewing_reinforced_quick", 60),
    MASTER("sewing_master", "sewing_master_quick", 96);

    private final String pattern;
    private final String quick;
    private final int practice;

    Tier(String pattern, String quick, int practice) {
      this.pattern = pattern;
      this.quick = quick;
      this.practice = practice;
    }

    static Tier of(ResourceLocation id) {
      String path = id.getPath();
      if (!PACK.equals(id.getNamespace()) || !path.startsWith(PATTERN_FOLDER)) return WEAVING;
      if (path.startsWith(PATTERN_FOLDER + "master/")) return MASTER;
      if (path.startsWith(PATTERN_FOLDER + "reinforced/")) return REINFORCED;
      return BASIC;
    }
  }

  public static final class Session {
    private final UUID owner;
    private final int menuId;
    private final RecipeHolder<ClothcraftingRecipe> recipe;
    private final ItemStack input;
    private final SewingStitches stitches;
    private final long started;
    private int nextStitch;

    private Session(
        UUID owner,
        int menuId,
        RecipeHolder<ClothcraftingRecipe> recipe,
        ItemStack input,
        SewingStitches stitches,
        long started) {
      this.owner = owner;
      this.menuId = menuId;
      this.recipe = recipe;
      this.input = input;
      this.stitches = stitches;
      this.started = started;
    }

    private boolean inputMatches(ItemStack current) {
      return ItemStack.matches(current, input);
    }

    private int elapsed(long time) {
      return (int) (time - started);
    }
  }
}
