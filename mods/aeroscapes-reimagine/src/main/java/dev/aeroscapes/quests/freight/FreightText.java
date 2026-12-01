package dev.aeroscapes.quests.freight;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class FreightText {
  public static final String PREFIX = "quest.aeroscapes_reimagine.freight.";
  public static final String CRATE = PREFIX + "crate";
  private static final Pattern COOLDOWN =
      Pattern.compile(".*Cooldown remaining: (\\d+)m (\\d+)s\\.");
  private static final Pattern PICKUP =
      Pattern.compile(
          "Proceed to the starting location at (.+) \\((\\d+) blocks\\) to secure the cargo\\.");
  private static final Pattern ITEM_REWARD = Pattern.compile("- Received Reward: (.+) x(\\d+)");
  private static final Pattern XP_REWARD =
      Pattern.compile("- Received Reward: (\\d+) Experience Points");
  private static final Pattern ACTION_WAIT =
      Pattern.compile(
          "Please wait ([0-9]+(?:[.,][0-9]+)?) seconds before running this command/action"
              + " again\\.");
  private static final Pattern DELETED_COUNT =
      Pattern.compile(".*Successfully deleted all (\\d+) quests\\.");
  private static final Pattern CANCELLED =
      Pattern.compile("\\[ADQ] (.+) has canceled the contract: (.+)\\. Cargo recalled\\.");
  private static final Pattern ACCEPTED =
      Pattern.compile("\\[ADQ] (.+) has accepted the contract: (.+)");
  private static final Pattern SECURED =
      Pattern.compile(
          "\\[ADQ] (.+) has secured the cargo for contract: (.+)\\. Ready for transport!");
  private static final Pattern COMPLETED =
      Pattern.compile(
          "\\[ADQ] (.+) has successfully completed the contract: (.+) and received their rewards!");
  private static final Pattern EXPIRED =
      Pattern.compile("\\[ADQ] (.+) failed to complete the contract: (.+) in time\\.");
  private static final Pattern DAMAGE = Pattern.compile(".*Rewards scaled down to (\\d+)%!");
  private static final String ROUTE_PREFIX = "aeroscapes:route|";

  private static final String COMPASS_TAG = "aeroscapes_freight_compass";
  private static final Component PROVIDER_COMPASS_NAME =
      Component.literal("Quest Delivery Compass");

  private FreightText() {}

  public static boolean hasCompassMarker(ItemStack stack) {
    var data = stack.get(DataComponents.CUSTOM_DATA);
    return stack.is(Items.COMPASS) && data != null && data.contains(COMPASS_TAG);
  }

  public static void markCompass(ItemStack stack) {
    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(COMPASS_TAG, true));
  }

  public static MutableComponent compassTitle() {
    return message("compass.name").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
  }

  public static Component providerCompassIdentity(ItemStack stack, Object existingName) {
    if (hasCompassMarker(stack)) return PROVIDER_COMPASS_NAME;
    var tracker = stack.get(DataComponents.LODESTONE_TRACKER);
    return stack.is(Items.COMPASS)
            && tracker != null
            && !tracker.tracked()
            && tracker.target().isPresent()
            && existingName instanceof Component name
            && "§6§lQuest Delivery Compass".equals(name.getString())
        ? PROVIDER_COMPASS_NAME
        : null;
  }

  public static String route(IslandFreightRoutes.Route route) {
    return ROUTE_PREFIX
        + route.pickup().structure()
        + '|'
        + route.destination().structure()
        + '|'
        + encodeName(route.pickup().villageName())
        + '|'
        + encodeName(route.destination().villageName());
  }

  private static String encodeName(@Nullable String name) {
    return name == null
        ? ""
        : Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(name.getBytes(StandardCharsets.UTF_8));
  }

  private static @Nullable Component decodeName(String[] route, int index) {
    if (route.length <= index || route[index].isEmpty()) return null;
    try {
      return Component.literal(
          new String(Base64.getUrlDecoder().decode(route[index]), StandardCharsets.UTF_8));
    } catch (IllegalArgumentException malformed) {
      return null;
    }
  }

  public static MutableComponent title(String name) {
    return CRATE.equals(name) ? message("crate") : Component.literal(name);
  }

  public static MutableComponent namedStop(String route, boolean pickup) {
    if (route == null || !route.startsWith(ROUTE_PREFIX)) return message("location");
    String[] parts = route.substring(ROUTE_PREFIX.length()).split("\\|", -1);
    if (parts.length < 2) return message("location");
    ResourceLocation id = ResourceLocation.tryParse(parts[pickup ? 0 : 1]);
    if (id == null) return message("location");
    String type = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
    var place =
        message(
            switch (type) {
              case "skyvillage" -> "stop.sky_village";
              case "landing_deck" -> "stop.landing_deck";
              case "landing_freight_stage" -> "stop.freight_stage";
              case "landing_repair_bay" -> "stop.repair_bay";
              case "landing_water_stop" -> "stop.water_stop";
              case "landing_cartography_shelter" -> "stop.cartography_shelter";
              case "village_beach" -> "stop.beach";
              case "village_christmas" -> "stop.christmas";
              case "village_dark_forest" -> "stop.dark_forest";
              case "village_desert", "village_desert_oasis" -> "stop.desert";
              case "village_jungle", "village_jungle_tree" -> "stop.jungle";
              case "village_mesa", "village_mesa_fortified" -> "stop.mesa";
              case "village_mountain", "village_mountain_alpine" -> "stop.mountain";
              case "village_mushroom" -> "stop.mushroom";
              case "village_plains", "village_plains_fortified" -> "stop.plains";
              case "village_savanna", "village_savanna_na" -> "stop.savanna";
              case "village_snowy", "village_snowy_igloo" -> "stop.snowy";
              case "village_swamp", "village_swamp_fortified" -> "stop.swamp";
              case "village_taiga", "village_taiga_fortified" -> "stop.taiga";
              default -> "stop.village";
            });
    var name = decodeName(parts, pickup ? 2 : 3);
    if (name == null) return place;
    return "aeroscapes_reimagine".equals(id.getNamespace()) && type.startsWith("landing_")
        ? message("stop.serves_village", place, name)
        : name.copy();
  }

  public static MutableComponent description(String route) {
    return route != null && route.startsWith(ROUTE_PREFIX)
        ? message("route", namedStop(route, true), namedStop(route, false))
        : Component.literal(route == null ? "" : route);
  }

  public static Component nativeMessage(Component original) {
    String text = ChatFormatting.stripFormatting(original.getString());
    if (text == null) return original;
    String key =
        switch (text) {
          case "[ADQ] Contract not found on the board!" -> "missing_contract";
          case "This contract has already been claimed by another pilot!" -> "claimed_contract";
          case "You are already on an active delivery contract! Abandon it first." ->
              "active_contract";
          case "You do not have any active delivery contracts to cancel." -> "nothing_to_cancel";
          case "[ADQ] Quest Canceled: The delivery cargo has been recalled." -> "cancel";
          case "You do not have any active delivery contracts to reissue a compass for." ->
              "nothing_to_track";
          case "You already possess a Quest Delivery Compass in your inventory!" -> "have_compass";
          case "Quest Delivery Compass reissued." -> "new_compass";
          case "[ADQ] Cargo Secured! The delivery location has been marked. Quest Compass"
                  + " updated." ->
              "pickup_ready";
          case "[ADQ] Quest Broken! Failed to compile Aeronautics physics contraption. Cancel"
                  + " contract via the Quest Board." ->
              "pickup_failed";
          case "[ADQ] Cargo physics sublevel missing! Re-locate or cancel contract." ->
              "cargo_missing";
          case "You have successfully navigated the trade route and delivered the cargo!" ->
              "delivered";
          case "[ADQ] CONTRACT FAILED: The delivery contract time limit has expired! Cargo"
                  + " recalled." ->
              "expired";
          case "[ADQ] Cargo damaged! Block broken with no drop." -> "no_salvage";
          case "[ADQ] Cargo blocks are protected and cannot be broken.",
              "[ADQ] You cannot break quest cargo blocks!" ->
              "cargo_protected";
          case "You do not have permission to run admin commands." -> "admin.permission";
          case "Quest board is already full." -> "admin.full";
          case "Quest generation is already running. Please wait." -> "admin.busy";
          case "[ADQ] Admin: Procedural quest generation started in background.",
              "[ADQ] Admin: Procedural quest generation started in background. Check the quest"
                  + " board in a moment." ->
              "admin.generating";
          case "[ADQ] Quest Force Deleted by Admin: The delivery cargo has been recalled." ->
              "admin.recalled";
          case "[ADQ] Admin: Quests and Cooldowns successfully reloaded from disk!" ->
              "admin.reloaded";
          case "This command can only be run by a player." -> "admin.player_only";
          case "You do not have any active delivery contracts.",
              "You do not have any active delivery contracts to complete." ->
              "admin.no_active";
          case "[ADQ] Invalid quest index. Please check active quest count." -> "admin.bad_index";
          default -> null;
        };
    if (key != null) return message(key);
    if (text.startsWith("[ADQ] Admin: Triggered procedural generation for "))
      return message("admin.fill");
    String reloadError = "Failed to reload ADQ data: ";
    if (text.startsWith(reloadError))
      return message("admin.reload_error", text.substring(reloadError.length()));
    String deletedPrefix = "[ADQ] Admin: Successfully deleted quest '";
    if (text.startsWith(deletedPrefix) && text.endsWith("'."))
      return message(
          "admin.deleted", title(text.substring(deletedPrefix.length(), text.length() - 2)));
    var deletedCount = DELETED_COUNT.matcher(text);
    if (deletedCount.matches()) return message("admin.deleted_all", deletedCount.group(1));
    var wait = ACTION_WAIT.matcher(text);
    if (wait.matches()) return message("action_wait", wait.group(1));
    Component announcement = announcement(text);
    if (announcement != null) return announcement;
    if (text.startsWith("[ADQ] Contract Accepted: "))
      return message("accept", title(text.substring("[ADQ] Contract Accepted: ".length())));
    var pickup = PICKUP.matcher(text);
    if (pickup.matches()) return message("follow_pickup", pickup.group(1), pickup.group(2));
    String delivery = "Transport the physical cargo contraption to the destination village at ";
    if (text.startsWith(delivery))
      return message("follow_destination", text.substring(delivery.length()));
    if (text.startsWith("[ADQ] Travel to Cargo pickup: ") && text.endsWith(" blocks"))
      return message(
          "pickup_distance",
          text.substring(
              "[ADQ] Travel to Cargo pickup: ".length(), text.length() - " blocks".length()));
    if (text.startsWith("[ADQ] Cargo distance to delivery: ")) {
      int end = text.indexOf(" blocks");
      if (end > 0)
        return message(
            "destination_distance",
            text.substring("[ADQ] Cargo distance to delivery: ".length(), end));
    }
    if (text.contains("CONTRACT COMPLETE:")) return message("complete", message("crate"));
    var cooldown = COOLDOWN.matcher(text);
    if (cooldown.matches()) return message("cooldown", cooldown.group(1), cooldown.group(2));
    var xp = XP_REWARD.matcher(text);
    if (xp.matches()) return message("reward_xp", xp.group(1));
    var item = ITEM_REWARD.matcher(text);
    if (item.matches()) {
      Component name =
          switch (item.group(1)) {
            case "Emerald" -> Component.translatable("item.minecraft.emerald");
            case "Coal" -> Component.translatable("item.minecraft.coal");
            default -> Component.literal(item.group(1));
          };
      return message("reward_item", name, item.group(2));
    }
    var damage = DAMAGE.matcher(text);
    if (damage.matches()) return message("damage", damage.group(1));
    return original;
  }

  private static Component announcement(String text) {
    var cancelled = CANCELLED.matcher(text);
    if (cancelled.matches())
      return message("announcement.cancelled", cancelled.group(1), title(cancelled.group(2)));
    var accepted = ACCEPTED.matcher(text);
    if (accepted.matches())
      return message("announcement.accepted", accepted.group(1), title(accepted.group(2)));
    var secured = SECURED.matcher(text);
    if (secured.matches())
      return message("announcement.secured", secured.group(1), title(secured.group(2)));
    var completed = COMPLETED.matcher(text);
    if (completed.matches())
      return message("announcement.completed", completed.group(1), title(completed.group(2)));
    var expired = EXPIRED.matcher(text);
    if (expired.matches())
      return message("announcement.expired", expired.group(1), title(expired.group(2)));
    return null;
  }

  public static MutableComponent message(String key, Object... args) {
    return Component.translatable(PREFIX + key, args);
  }
}
