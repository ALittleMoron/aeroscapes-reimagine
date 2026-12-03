package dev.aeroscapes.progression;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import tictim.paraglider.api.vessel.VesselContainer;
import tictim.paraglider.config.FeatureCfg;

@EventBusSubscriber(modid = "aeroscapes_reimagine")
public final class SurvivalStatues {
  public static final long DISCOVERY_XP = 160;
  public static final String EXCHANGE_TAG = "aeroscapes_survival_experience";
  public static final String CEILING_REASON = "aeroscapes_survival_ceiling";
  private static final String MIGRATED = "aeroscapes_reimagine_converted_vessels";

  private record RetiredTooltip(String nativeKey, String key) {}

  private SurvivalStatues() {}

  @SubscribeEvent
  public static void describeRetiredVessels(ItemTooltipEvent event) {
    var tooltip =
        switch (event.getItemStack().getItem().getDescriptionId()) {
          case "item.paraglider.heart_container" ->
              new RetiredTooltip("tooltip.paraglider.heart_container.1", "upgrade");
          case "item.paraglider.stamina_vessel" ->
              new RetiredTooltip("tooltip.paraglider.stamina_vessel.1", "upgrade");
          case "item.paraglider.anti_vessel" ->
              new RetiredTooltip("tooltip.paraglider.anti_vessel.0", "refund");
          case "item.paraglider.essence" ->
              new RetiredTooltip("tooltip.paraglider.essence.0", "essence");
          default -> null;
        };
    if (tooltip == null || !replacedVessels()) return;
    var lines = event.getToolTip();
    lines.removeIf(
        line ->
            line.getContents() instanceof TranslatableContents text
                && text.getKey().equals(tooltip.nativeKey()));
    lines.add(
        Component.translatable("aeroscapes_reimagine.survival.statue.retired." + tooltip.key())
            .withStyle(ChatFormatting.GRAY));
  }

  @SubscribeEvent
  public static void migrateOnLogin(PlayerEvent.PlayerLoggedInEvent event) {
    if (event.getEntity() instanceof ServerPlayer player) convertVessels(player);
  }

  @SubscribeEvent
  public static void copyMigration(PlayerEvent.Clone event) {
    if (event.getOriginal().getPersistentData().getBoolean(MIGRATED)) {
      event.getEntity().getPersistentData().putBoolean(MIGRATED, true);
    }
  }

  public static boolean replacedVessels() {
    var config = FeatureCfg.get();
    return !config.enableHeartContainers() && !config.enableStaminaVessels();
  }

  public static void convertVessels(ServerPlayer player) {
    var data = player.getPersistentData();
    if (!replacedVessels() || data.getBoolean(MIGRATED)) return;
    var vessels = VesselContainer.get(player);
    long legacy = (long) vessels.heartContainer() + vessels.staminaVessel() + vessels.essence();
    if (legacy <= 0) return;
    int credit =
        (int)
            Math.min(
                SurvivalProgression.POINT_CAP, legacy + SurvivalProgression.legacyCredit(player));
    vessels.setHeartContainer(0, false, true);
    vessels.setStaminaVessel(0, false, true);
    vessels.setEssence(0, false, true);
    SurvivalProgression.setLegacyCredit(player, credit);
    data.putBoolean(MIGRATED, true);
    ProgressionBridge.refresh(player);
  }
}
