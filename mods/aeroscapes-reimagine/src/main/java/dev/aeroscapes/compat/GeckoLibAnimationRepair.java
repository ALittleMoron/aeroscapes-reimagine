package dev.aeroscapes.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

public final class GeckoLibAnimationRepair {
  private static final ResourceLocation CALCINATION_OVEN =
      ResourceLocation.fromNamespaceAndPath(
          "theurgy", "animations/calcination_oven.animation.json");
  private static final ResourceLocation BABY_SNAIL =
      ResourceLocation.fromNamespaceAndPath(
          "crittersandcompanions", "animations/entity/baby_snail.animation.json");

  private GeckoLibAnimationRepair() {}

  public static JsonObject repair(ResourceLocation id, JsonObject file) {
    if (CALCINATION_OVEN.equals(id)) {
      String prefix = "animation.calcination_oven.";
      repairClip(
          file, prefix + "start", prefix + "off", "0.0", prefix + "on", "0.0", "easeInOutQuint");
      repairClip(
          file, prefix + "stop", prefix + "on", "0.0", prefix + "off", "0.0", "easeInOutQuint");
    } else if (BABY_SNAIL.equals(id)) {
      repairClip(file, "sit", "hide", "0.2083", "wake_up", "0.0", "easeInOutSine");
      repairSnailBodyPosition(object(file, "animations"));
    }
    return file;
  }

  private static void repairSnailBodyPosition(JsonObject animations) {
    JsonObject wakeBody = object(bones(animations, "wake_up"), "body");
    if (wakeBody == null || wakeBody.has("position")) {
      return;
    }
    // GeckoLib uses zero position offset when a bone has no position track.
    JsonArray neutral = new JsonArray();
    neutral.add(0);
    neutral.add(0);
    neutral.add(0);
    JsonObject sitBody = object(bones(animations, "sit"), "body");
    JsonObject hideBody = object(bones(animations, "hide"), "body");
    repairTrack(
        object(sitBody, "position"),
        frameVector(object(hideBody, "position"), "0.2083"),
        neutral,
        "easeInOutSine");
  }

  private static void repairClip(
      JsonObject file,
      String clip,
      String previousClip,
      String previousFrame,
      String nextClip,
      String nextFrame,
      String badCoordinate) {
    JsonObject animations = object(file, "animations");
    JsonObject broken = bones(animations, clip);
    JsonObject previous = bones(animations, previousClip);
    JsonObject next = bones(animations, nextClip);
    if (broken == null || previous == null || next == null) {
      return;
    }
    // A constant pose between two animations is recoverable when their adjacent frames agree.
    broken
        .asMap()
        .forEach(
            (bone, transforms) -> {
              if (!transforms.isJsonObject()) {
                return;
              }
              transforms
                  .getAsJsonObject()
                  .asMap()
                  .forEach(
                      (transform, track) -> {
                        if (track.isJsonObject()) {
                          repairTrack(
                              track.getAsJsonObject(),
                              frameVector(object(object(previous, bone), transform), previousFrame),
                              frameVector(object(object(next, bone), transform), nextFrame),
                              badCoordinate);
                        }
                      });
            });
  }

  private static void repairTrack(
      JsonObject track, JsonArray before, JsonArray after, String badCoordinate) {
    JsonArray invalid = vector(track);
    if (invalid == null
        || invalid.asList().stream()
            .anyMatch(
                value ->
                    !value.isJsonPrimitive()
                        || !value.getAsJsonPrimitive().isString()
                        || !badCoordinate.equals(value.getAsString()))) {
      return;
    }
    if (before != null
        && before.equals(after)
        && before.asList().stream()
            .allMatch(value -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber())) {
      track.add("vector", before.deepCopy());
    }
  }

  private static JsonArray frameVector(JsonObject track, String frame) {
    JsonArray constant = vector(track);
    return constant != null ? constant : vector(object(track, frame));
  }

  private static JsonArray vector(JsonObject object) {
    JsonElement value = object == null ? null : object.get("vector");
    return value != null && value.isJsonArray() && value.getAsJsonArray().size() == 3
        ? value.getAsJsonArray()
        : null;
  }

  private static JsonObject bones(JsonObject animations, String clip) {
    return object(object(animations, clip), "bones");
  }

  private static JsonObject object(JsonObject parent, String key) {
    JsonElement child = parent == null ? null : parent.get(key);
    return child != null && child.isJsonObject() ? child.getAsJsonObject() : null;
  }
}
