package dev.aeroscapes.regression;

import dev.aeroscapes.equipment.SurvivalAvailability;
import dev.aeroscapes.progression.SurvivalProgression;
import dev.aeroscapes.progression.SurvivalStatues;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import tictim.paraglider.api.bargain.ParagliderBargainTypes;
import tictim.paraglider.api.vessel.VesselContainer;
import tictim.paraglider.bargain.BargainHandler;
import tictim.paraglider.contents.Contents;

final class SurvivalStatueRegression {
  private SurvivalStatueRegression() {}

  static void verifyRetiredExchange(ServerLevel level) {
    var manager = level.getRecipeManager();
    require(
        manager.byKey(ResourceLocation.parse("aeroscapes_reimagine:survival_experience")).isEmpty()
            && manager.getAllRecipesFor(Contents.get().bargainRecipeType()).stream()
                .noneMatch(
                    recipe -> {
                      var type = recipe.value().getBargainType();
                      return type.equals(ParagliderBargainTypes.GODDESS_STATUE)
                          || type.equals(ParagliderBargainTypes.HORNED_STATUE);
                    }),
        "Statues must have no Survival XP or permanent upgrade exchanges");
    Vec3 position = Vec3.atCenterOf(level.getSharedSpawnPos()).add(0, 40, 0);
    try (var session =
        TestShipPlayerSession.create(level, UUID.randomUUID(), "StatueFixture", position, null)) {
      ServerPlayer player = session.player;
      var orbs = new ItemStack(Contents.get().spiritOrb(), 4);
      player.getInventory().setItem(0, orbs);
      require(
          orbs.is(SurvivalAvailability.UNAVAILABLE), "Existing Spirit Orbs must be marked retired");
      require(
          !BargainHandler.initiate(
                  player,
                  ParagliderBargainTypes.GODDESS_STATUE,
                  player.blockPosition(),
                  ResourceLocation.parse("paraglider:pray_to_the_goddess"),
                  position)
              && player.getInventory().countItem(orbs.getItem()) == 4,
          "Retired statue exchange must stay closed and preserve existing Spirit Orbs");
    }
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

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }
}
