package dev.aeroscapes.regression;

import dev.aeroscapes.progression.SurvivalProgression;
import dev.aeroscapes.progression.SurvivalStatues;
import harmonised.pmmo.api.APIUtils;
import harmonised.pmmo.storage.Experience;
import java.util.UUID;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tictim.paraglider.api.bargain.Bargain;
import tictim.paraglider.api.bargain.ParagliderBargainTypes;
import tictim.paraglider.api.vessel.VesselContainer;
import tictim.paraglider.contents.Contents;

final class SurvivalStatueRegression {
  private SurvivalStatueRegression() {}

  static void verifyExchange(ServerLevel level) {
    UUID identity = UUID.randomUUID();
    Vec3 position = Vec3.atCenterOf(level.getSharedSpawnPos()).add(0, 40, 0);
    try (var session =
        TestShipPlayerSession.create(level, identity, "StatueFixture", position, null)) {
      ServerPlayer player = session.player;
      // Project MMO queues awards for UUIDs absent from the server's player list.
      ProgressionRegression.listPlayer(level, player, true);
      try {
        verifyExchange(level, player);
      } finally {
        ProgressionRegression.listPlayer(level, player, false);
      }
    }
  }

  private static void verifyExchange(ServerLevel level, ServerPlayer player) {
    var manager = level.getRecipeManager();
    var recipes = manager.getAllRecipesFor(Contents.get().bargainRecipeType());
    require(
        recipes.stream()
                    .filter(
                        recipe ->
                            recipe
                                .value()
                                .getBargainType()
                                .equals(ParagliderBargainTypes.GODDESS_STATUE))
                    .count()
                == 1
            && recipes.stream()
                .noneMatch(
                    recipe ->
                        recipe
                            .value()
                            .getBargainType()
                            .equals(ParagliderBargainTypes.HORNED_STATUE)),
        "Native permanent and reallocation bargains must be absent");
    var key = ResourceLocation.parse("aeroscapes_reimagine:survival_experience");
    var recipe = manager.byKey(key).orElseThrow().value();
    require(recipe instanceof Bargain, "The Spirit Orb exchange must use the native statue recipe");
    var exchange = (Bargain) recipe;
    require(
        exchange.previewDemands().getFirst().quantity() == 4
            && exchange.previewOffers().getFirst().display().getFirst().getHoverName().getContents()
                instanceof TranslatableContents text
            && Long.valueOf(SurvivalStatues.DISCOVERY_XP).equals(text.getArgs()[0]),
        "The statue must preview the price and Survival XP");
    var orb = Contents.get().spiritOrb();
    player.getInventory().clearContent();
    player.getInventory().setItem(0, new ItemStack(orb, 8));
    long before = totalSurvivalXp(player);
    require(exchange.bargain(player, true).isSuccess(), "The affordable exchange was unavailable");
    require(
        player.getInventory().countItem(orb) == 8 && totalSurvivalXp(player) == before,
        "Preview performed a transaction");
    var result = exchange.bargain(player, false);
    int remaining = player.getInventory().countItem(orb);
    long awarded = totalSurvivalXp(player) - before;
    require(result.isSuccess(), "The affordable exchange must succeed: " + result);
    require(remaining == 4, "The exchange must leave four of eight orbs, remaining: " + remaining);
    require(
        awarded == SurvivalStatues.DISCOVERY_XP,
        "The exchange must grant the shown Survival experience, awarded: " + awarded);
    SurvivalProgression.awardDiscovery(player, 1_000_000);
    require(
        !exchange.bargain(player, true).isSuccess()
            && !exchange.bargain(player, false).isSuccess()
            && player.getInventory().countItem(orb) == 4,
        "A player at the ceiling must keep all orbs");
  }

  static void verifyLegacy(ServerPlayer player, boolean essenceOnly) {
    var contents = Contents.get();
    var vessels = VesselContainer.get(player);
    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(contents.heartContainer()));
    contents.heartContainer().use(player.level(), player, InteractionHand.MAIN_HAND);
    require(
        vessels.heartContainer() == 0 && player.getMainHandItem().getCount() == 1,
        "The retired item must preserve the stack and leave the native bonus at zero");
    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    if (!essenceOnly) {
      vessels.setHeartContainer(1, false, true);
      vessels.setStaminaVessel(2, false, true);
    }
    vessels.setEssence(3, false, true);
    SurvivalStatues.convertVessels(player);
    SurvivalStatues.convertVessels(player);
    require(
        SurvivalProgression.legacyCredit(player) == (essenceOnly ? 3 : 6)
            && vessels.heartContainer() == 0
            && vessels.staminaVessel() == 0
            && vessels.essence() == 0,
        "Legacy vessels and essence must convert once into the common pool");
  }

  private static long totalSurvivalXp(ServerPlayer player) {
    String skill = SurvivalProgression.SKILL;
    long xp = APIUtils.getXp(skill, player);
    long level = APIUtils.getLevel(skill, player);
    for (long completed = 0; completed < level; completed++) {
      xp += Experience.XpLevel.getXpForNextLevel(completed);
    }
    return xp;
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
