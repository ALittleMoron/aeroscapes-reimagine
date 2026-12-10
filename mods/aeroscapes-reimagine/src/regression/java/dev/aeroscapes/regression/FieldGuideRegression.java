package dev.aeroscapes.regression;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.klikli_dev.modonomicon.book.entries.BookEntry;
import com.klikli_dev.modonomicon.book.page.BookCraftingRecipePage;
import com.klikli_dev.modonomicon.book.page.BookTextPage;
import com.klikli_dev.modonomicon.bookstate.BookUnlockStateManager;
import com.klikli_dev.modonomicon.data.BookDataManager;
import com.klikli_dev.modonomicon.networking.BookEntryReadMessage;
import com.mojang.logging.LogUtils;
import dev.aeroscapes.guide.FieldGuide;
import dev.aeroscapes.guide.FieldGuide.RewardStatus;
import dev.aeroscapes.guide.GuideMilestones;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "aeroscapes_regression", value = Dist.DEDICATED_SERVER)
public final class FieldGuideRegression {
  private static final ResourceLocation GUIDE =
      ResourceLocation.parse("aeroscapes_reimagine:field_guide");
  private static final ResourceLocation BOOK = ResourceLocation.parse("modonomicon:modonomicon");
  private static final ResourceLocation BOOK_ID = ResourceLocation.parse("modonomicon:book_id");
  private static final ResourceLocation BOOK_OPEN = ResourceLocation.parse("modonomicon:book_open");
  private static final ResourceLocation INTRODUCTION =
      ResourceLocation.parse("aeroscapes_reimagine:welcome/overview");
  private static final ResourceLocation THERMOMETER =
      ResourceLocation.parse("legendarysurvivaloverhaul:thermometer");
  private static final String THERMOMETER_RECEIPT =
      "aeroscapes_reimagine:guide_thermometer_received";

  private FieldGuideRegression() {}

  @SubscribeEvent
  public static void onStarted(ServerStartedEvent event) {
    if (!Boolean.getBoolean("aeroscapes.regression.fieldGuide")) return;
    var server = event.getServer();
    server.tell(new TickTask(server.getTickCount(), () -> verify(server.overworld())));
  }

  private static void verify(ServerLevel level) {
    buildBook(level);
    SurvivalRegression.verifyStoneCups(level);
    var pos = Vec3.atBottomCenterOf(level.getSharedSpawnPos());
    verifyThermometer(level, pos);
    var uuid = UUID.randomUUID();
    CompoundTag saved;
    try (var session = TestShipPlayerSession.create(level, uuid, "FieldGuideTest", pos, null)) {
      var player = session.player;
      login(player);
      require(countGuides(player) == 1, "A first login grants exactly one actual field guide");
      var inventory = player.getInventory();
      var guide =
          inventory.items.stream().filter(FieldGuideRegression::isGuide).findFirst().orElseThrow();
      int slot = inventory.items.indexOf(guide);
      inventory.setItem(slot, player.getMainHandItem());
      player.setItemInHand(InteractionHand.MAIN_HAND, guide);
      require(
          guide.getHoverName().getContents() instanceof TranslatableContents title
              && title.getKey().equals("book.aeroscapes_reimagine.field_guide.name"),
          "The native item resolves the loaded field guide title");
      var open = BuiltInRegistries.DATA_COMPONENT_TYPE.get(BOOK_OPEN);
      require(
          open != null
              && guide.use(level, player, InteractionHand.MAIN_HAND).getResult().consumesAction()
              && Boolean.TRUE.equals(guide.get(open)),
          "Using the granted item reaches Modonomicon's native open handler");
      verifyProgression(player);
      player.getInventory().clearContent();
      saved = player.saveWithoutId(new CompoundTag());
    }
    try (var session = TestShipPlayerSession.create(level, uuid, "FieldGuideTest", pos, saved)) {
      login(session.player);
      require(
          countGuides(session.player) == 0,
          "Relogging with a saved receipt never grants another guide");
      refreshBook(session.player);
      require(
          isUnlocked(session.player, "workshop/copper_ingots"),
          "Unlocked guide steps survive relog");
      require(
          isCompleted(session.player, "island/rock") && isCompleted(session.player, "island/knap"),
          "Completed guide milestones survive relog with an empty inventory");
    }

    try (var session =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "FieldGuideTest", pos, null)) {
      var player = session.player;
      var inventory = player.getInventory();
      for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
        inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
      }
      login(player);
      require(
          countGuides(player) == 0 && inventory.getFreeSlot() < 0,
          "A full inventory keeps the existing items and defers the guide");
      inventory.setItem(3, ItemStack.EMPTY);
      NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
      require(
          countGuides(player) == 1 && isGuide(inventory.getItem(3)),
          "Freeing a slot delivers the pending guide");
    }

    var input =
        CraftingInput.of(2, 1, List.of(new ItemStack(Items.PAPER), new ItemStack(Items.STICK)));
    var recipe =
        level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
    var crafted = recipe.value().assemble(input, level.registryAccess());
    require(
        recipe.id().equals(GUIDE) && isGuide(crafted) && crafted.getCount() == 1,
        "Paper and stick craft one actual field guide");
    try (var session =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "FieldGuideTest", pos, null)) {
      var player = session.player;
      player.setItemInHand(InteractionHand.OFF_HAND, crafted);
      login(player);
      require(
          player.getOffhandItem() == crafted && countGuides(player) == 1,
          "An existing field guide in the offhand is recognized without duplication");
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
      NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
      require(countGuides(player) == 0, "Carrying an existing copy satisfies the one-time grant");
    }
    LogUtils.getLogger()
        .info(
            "Field guide login, inventory retry, native use and fallback recipe regression passed");
  }

  private static void verifyThermometer(ServerLevel level, Vec3 pos) {
    var thermometer = BuiltInRegistries.ITEM.get(THERMOMETER);
    require(thermometer != Items.AIR, "The native thermometer is registered");
    var temperature = entry("island/temperature");
    require(
        temperature.getParents().isEmpty()
            && temperature.getCategory() == entry("island/rock").getCategory()
            && entry("island/rock").getParents().stream()
                .anyMatch(link -> link.getEntry() == temperature),
        "Temperature is the first node of the starting island chapter");
    var owner = UUID.randomUUID();
    CompoundTag saved;
    try (var session = TestShipPlayerSession.create(level, owner, "GuideReward", pos, null)) {
      var player = session.player;
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.UNAVAILABLE,
          "A direct claim without the guide is rejected");
      player.setItemInHand(
          InteractionHand.OFF_HAND, new ItemStack(BuiltInRegistries.ITEM.get(BOOK)));
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.UNAVAILABLE,
          "An unrelated Modonomicon book does not authorize the reward");
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
      login(player);
      require(
          isUnlocked(player, "island/temperature") && isUnlocked(player, "island/rock"),
          "The first node and the original rock lesson add no progression prerequisite");
      var inventory = player.getInventory();
      require(inventory.countItem(thermometer) == 0, "First login only grants the book");
      new BookEntryReadMessage(GUIDE, INTRODUCTION).onServerReceived(level.getServer(), player);
      new BookEntryReadMessage(GUIDE, temperature.getId())
          .onServerReceived(level.getServer(), player);
      NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
      require(
          inventory.countItem(thermometer) == 0
              && FieldGuide.thermometerReward(player) == RewardStatus.AVAILABLE,
          "Reading both entries and checking reward status grants nothing");
      for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
        if (inventory.getItem(slot).isEmpty()) {
          inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
      }
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.INVENTORY_FULL
              && inventory.countItem(thermometer) == 0,
          "A full inventory leaves the reward claimable without dropping it");
      inventory.setItem(3, ItemStack.EMPTY);
      NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
      require(
          inventory.countItem(thermometer) == 0, "Freeing space alone does not claim the reward");
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.CLAIMED
              && inventory.getItem(3).is(thermometer),
          "The claim delivers the native thermometer to the available slot");
      inventory.setItem(3, ItemStack.EMPTY);
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.CLAIMED
              && inventory.countItem(thermometer) == 0,
          "A second claim cannot duplicate even after the first item is gone");
      saved = player.saveWithoutId(new CompoundTag());
    }
    try (var session = TestShipPlayerSession.create(level, owner, "GuideReward", pos, saved)) {
      login(session.player);
      require(
          FieldGuide.claimThermometer(session.player) == RewardStatus.CLAIMED
              && session.player.getInventory().countItem(thermometer) == 0,
          "A returning player does not receive a second thermometer");
    }
    try (var session =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "GuideReward", pos, null)) {
      var player = session.player;
      BookUnlockStateManager.get().readFor(player, entry("welcome/overview"));
      login(player);
      require(
          player.getInventory().countItem(thermometer) == 0,
          "An existing reader must still click the reward");
      var persisted = new CompoundTag();
      persisted.putBoolean(THERMOMETER_RECEIPT, true);
      player
          .getPersistentData()
          .put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, persisted);
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.CLAIMED
              && player.getInventory().countItem(thermometer) == 0,
          "The prior candidate's saved reward receipt remains valid");
    }
    try (var session =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "GuideReward", pos, null)) {
      var player = session.player;
      player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(thermometer));
      login(player);
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.CLAIMED
              && player.getOffhandItem().is(thermometer)
              && player.getInventory().countItem(thermometer) <= 1,
          "A carried thermometer satisfies the claim without duplication");
      player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
      require(
          FieldGuide.claimThermometer(player) == RewardStatus.CLAIMED
              && player.getInventory().countItem(thermometer) == 0,
          "A carried thermometer also records the persistent claim receipt");
    }
    LogUtils.getLogger().info("Field guide thermometer regression passed");
  }

  private static void buildBook(ServerLevel level) {
    try {
      Class<?> manager = Class.forName("com.klikli_dev.modonomicon.data.BookDataManager");
      Object data = manager.getMethod("get").invoke(null);
      // A synthetic login does not perform the native datapack synchronization.
      manager.getMethod("tryBuildBooks", Level.class).invoke(data, level);
      Class<?> errorManager =
          Class.forName("com.klikli_dev.modonomicon.book.error.BookErrorManager");
      Object errors = errorManager.getMethod("get").invoke(null);
      if (Boolean.TRUE.equals(
          errorManager.getMethod("hasErrors", ResourceLocation.class).invoke(errors, GUIDE))) {
        Object holder =
            errorManager.getMethod("getErrors", ResourceLocation.class).invoke(errors, GUIDE);
        throw new IllegalStateException(
            "Field guide has book errors: "
                + holder.getClass().getMethod("getErrors").invoke(holder));
      }
    } catch (ReflectiveOperationException failure) {
      throw new IllegalStateException("Build guide through installed Modonomicon", failure);
    }
  }

  private static void verifyProgression(ServerPlayer player) {
    refreshBook(player);
    require(!isCompleted(player, "island/rock"), "An available article starts incomplete");
    require(
        isUnlocked(player, "island/rock"), "Flint and stone instructions are open at the start");
    require(!isUnlocked(player, "island/knap"), "Knapping waits until two stones are collected");
    require(!isUnlocked(player, "workshop/copper_ingots"), "Copper waits until the stone pickaxe");
    require(!isUnlocked(player, "flight/preflight"), "Flight checks wait for a usable hull");
    require(isUnlocked(player, "flight/wreck_search"), "Wreck hunting is an independent route");
    require(
        isUnlocked(player, "magic/first_study") && isUnlocked(player, "magic/study_ranks"),
        "Both optional magic study guides are open from the start");
    var book = BookDataManager.get().getBook(GUIDE);
    var chapters = book.getCategoriesSorted();
    require(
        chapters.stream()
            .map(category -> category.getId().getPath())
            .toList()
            .equals(List.of("welcome", "island", "workshop", "flight", "magic", "nether")),
        "The Nether chapter follows Magic and the existing chapters retain their order");
    verifyNetherGuide(player, chapters.getLast().getName());
    var welcome = chapters.getFirst();
    var overview = entry("welcome/overview");
    require(
        welcome.showCategoryButton()
            && overview.getId().equals(welcome.getEntryToOpen())
            && !welcome.openEntryToOpenOnlyOnce()
            && isUnlocked(player, "welcome/overview")
            && overview.getParents().isEmpty(),
        "The welcome article opens from its tab without progression on first and later visits");
    for (var chapter : book.getCategories().values()) {
      require(!chapter.getEntries().isEmpty(), "Each chapter starts with readable entries");
      for (var entry : chapter.getEntries().values()) {
        for (var milestone : GuideMilestones.completionSignals(entry.getId())) {
          require(
              player.server.getAdvancements().get(milestone) != null,
              "Every guide milestone resolves to a loaded advancement: " + milestone);
        }
        require(
            !entry.getDescription().isEmpty()
                && !entry.getPages().isEmpty()
                && entry.getUnlockedPagesFor(player).equals(entry.getPages()),
            "Future entries have readable pages and a summary: " + entry.getId());
        for (var page : entry.getPages()) {
          if (page instanceof BookCraftingRecipePage crafting) {
            require(
                crafting.getRecipe1() != null
                    && (crafting.getRecipeId2() == null || crafting.getRecipe2() != null),
                "Every crafting recipe slot resolves in the loaded entry: " + entry.getId());
          }
        }
      }
    }
    verifyKnappingStoneRecipe(player.serverLevel());

    grantInventoryMilestone(player, "minecraft:oak_log", 1);
    grantInventoryMilestone(player, "minecraft:oak_planks", 4);
    grantInventoryMilestone(player, "minecraft:stick", 2);
    grantInventoryMilestone(player, "overgeared:knappable_rock", 1);
    require(isCompleted(player, "island/rock"), "The first knapping stone completes its article");
    grantInventoryMilestone(player, "overgeared:stone_pickaxe_head", 1);
    require(isCompleted(player, "island/knap"), "A completed action counts out of route order");
    refreshBook(player);
    require(
        !isUnlocked(player, "island/knap") && !isUnlocked(player, "island/stone_pick"),
        "Vanilla actions and an out-of-order head do not skip the two-rock checkpoint");
    grantInventoryMilestone(player, "overgeared:knappable_rock", 2);
    refreshBook(player);
    require(
        isUnlocked(player, "island/knap") && isUnlocked(player, "island/stone_pick"),
        "Two stones open knapping and count an already obtained tool head");
    require(!isUnlocked(player, "workshop/copper_ingots"), "A tool head is not a finished pick");
    grantInventoryMilestone(player, "minecraft:stone_pickaxe", 1);
    refreshBook(player);
    require(isUnlocked(player, "workshop/copper_ingots"), "A finished pick opens copper");
    require(!isUnlocked(player, "flight/engine"), "The workshop route remains gated");

    for (String milestone : List.of("wreck_found", "salvage_parts", "restored_hull")) {
      finishCheckpoint(player, milestone);
    }
    refreshBook(player);
    require(isUnlocked(player, "flight/throttle_place"), "Salvaged parts open hull construction");
    require(isUnlocked(player, "flight/preflight"), "A restored hull opens the flight checks");
    require(
        isCompleted(player, "flight/refit") && !isCompleted(player, "flight/preflight"),
        "The restored hull completes the refit and leaves the preflight check outstanding");
    require(
        !isUnlocked(player, "flight/first_flight"),
        "Restoring equipment alone does not count as passing preflight");
    require(
        !BookUnlockStateManager.get().isReadFor(player, entry("flight/first_flight")),
        "Readable pages do not mark a future step read automatically");
  }

  private static void verifyKnappingStoneRecipe(ServerLevel level) {
    String id = "aeroscapes_reimagine:knappable_rock_from_splitter";
    String result = "overgeared:knappable_rock";
    requireRecipeCard(level, entry("island/rock"), id, result);
    for (String stone :
        List.of(
            "cobblestone",
            "andesite",
            "diorite",
            "granite",
            "sandstone",
            "red_sandstone",
            "netherrack",
            "end_stone")) {
      var splitter =
          BuiltInRegistries.ITEM.get(ResourceLocation.parse("rocks:" + stone + "_splitter"));
      var input = CraftingInput.of(1, 1, List.of(new ItemStack(splitter)));
      var recipe =
          level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
      var stack = recipe.value().assemble(input, level.registryAccess());
      require(
          recipe.id().equals(ResourceLocation.parse(id))
              && stack.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(result)))
              && stack.getCount() == 1,
          "One " + stone + " fragment crafts exactly one knapping stone");
    }
  }

  private static void verifyNetherGuide(ServerPlayer player, String chapterName) {
    var core =
        List.of(
            entry("nether/reconnaissance"),
            entry("nether/field_supplies"),
            entry("nether/cooling_camp"),
            entry("nether/rituals"));
    for (var article : core) {
      require(
          article.getCategoryId().getPath().equals("nether")
              && BookUnlockStateManager.get().isUnlockedFor(player, article)
              && !BookUnlockStateManager.get().isReadFor(player, article)
              && article.getUnlockedPagesFor(player).equals(article.getPages()),
          "A new player can read the complete Nether article: " + article.getId());
    }
    for (String locale : List.of("en_us", "ru_ru")) {
      var language = guideLanguage(locale);
      requireLocalized(language, locale, chapterName);
      for (var article : core) {
        requireLocalized(language, locale, article.getName());
        requireLocalized(language, locale, article.getDescription());
        for (var page : article.getPages()) {
          if (page instanceof BookTextPage text) {
            requireLocalized(language, locale, text.getTitle().getKey());
            requireLocalized(language, locale, text.getText().getKey());
          }
        }
      }
    }
    var level = player.serverLevel();
    requireRecipeCard(
        level,
        entry("nether/field_supplies"),
        "aeroscapes_reimagine:nether/pale_melon_juice",
        "legendarysurvivaloverhaul:melon_juice");
    requireRecipeCard(
        level,
        entry("nether/cooling_camp"),
        "legendarysurvivaloverhaul:cooler",
        "legendarysurvivaloverhaul:cooler");
    var rituals = entry("nether/rituals");
    requireRecipeCard(level, rituals, "luminous_nether:pedestalrecipe", "luminous_nether:pedestal");
    requireRecipeCard(
        level, rituals, "luminous_nether:ritual_table_recipe", "luminous_nether:ritual_table");
    LogUtils.getLogger()
        .info("Nether Field Guide unlocks, languages and loaded recipe cards passed");
  }

  private static JsonObject guideLanguage(String locale) {
    var provider = ModList.get().getModFileById(GUIDE.getNamespace());
    var path = "assets/aeroscapes_reimagine_field_guide/lang/" + locale + ".json";
    try (var reader =
        Files.newBufferedReader(provider.getFile().findResource(path), StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    } catch (IOException failure) {
      throw new IllegalStateException(
          "Read the installed Field Guide dictionary: " + path, failure);
    }
  }

  private static void requireLocalized(JsonObject language, String locale, String key) {
    var line = language.get(key);
    require(
        line != null
            && line.isJsonPrimitive()
            && line.getAsJsonPrimitive().isString()
            && !line.getAsString().isBlank(),
        "Missing guide translation for " + locale + ": " + key);
  }

  private static void requireRecipeCard(
      ServerLevel level, BookEntry article, String recipeId, String resultId) {
    var recipe =
        article.getPages().stream()
            .filter(BookCraftingRecipePage.class::isInstance)
            .map(BookCraftingRecipePage.class::cast)
            .flatMap(card -> Stream.of(card.getRecipe1(), card.getRecipe2()))
            .filter(Objects::nonNull)
            .filter(holder -> holder.id().equals(ResourceLocation.parse(recipeId)))
            .findFirst()
            .orElseThrow(
                () -> new IllegalStateException("Missing loaded recipe card: " + recipeId));
    var result = recipe.value().getResultItem(level.registryAccess());
    require(
        result.getCount() == 1
            && BuiltInRegistries.ITEM
                .getKey(result.getItem())
                .equals(ResourceLocation.parse(resultId)),
        "Expected one " + resultId + " from the recipe card for " + recipeId);
  }

  private static void grantInventoryMilestone(ServerPlayer player, String id, int count) {
    var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    var stack = new ItemStack(item, count);
    player.getInventory().setItem(8, stack);
    CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
  }

  private static void finishCheckpoint(ServerPlayer player, String checkpoint) {
    var id =
        ResourceLocation.fromNamespaceAndPath(
            GUIDE.getNamespace(), "guide/checkpoints/" + checkpoint);
    var advancement = player.server.getAdvancements().get(id);
    require(advancement != null, "Missing guide checkpoint " + id);
    player.getAdvancements().award(advancement, "done");
  }

  private static boolean isUnlocked(ServerPlayer player, String id) {
    return BookUnlockStateManager.get().isUnlockedFor(player, entry(id));
  }

  private static boolean isCompleted(ServerPlayer player, String id) {
    return GuideMilestones.completionSignals(entry(id).getId()).stream()
        .anyMatch(milestone -> FieldGuide.done(player, milestone));
  }

  private static BookEntry entry(String id) {
    var book = BookDataManager.get().getBook(GUIDE);
    return Objects.requireNonNull(
        book.getEntry(ResourceLocation.fromNamespaceAndPath(GUIDE.getNamespace(), id)), id);
  }

  private static void refreshBook(ServerPlayer player) {
    BookUnlockStateManager.get().updateAndSyncFor(player);
  }

  private static void login(ServerPlayer player) {
    var level = player.serverLevel();
    ProgressionRegression.listPlayer(level, player, true);
    try {
      NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
    } finally {
      ProgressionRegression.listPlayer(level, player, false);
    }
  }

  private static int countGuides(ServerPlayer player) {
    var inventory = player.getInventory();
    int count = 0;
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      ItemStack item = inventory.getItem(slot);
      if (isGuide(item)) count += item.getCount();
    }
    return count;
  }

  private static boolean isGuide(ItemStack stack) {
    var id = BuiltInRegistries.DATA_COMPONENT_TYPE.get(BOOK_ID);
    return id != null
        && BOOK.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
        && GUIDE.equals(stack.get(id));
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
