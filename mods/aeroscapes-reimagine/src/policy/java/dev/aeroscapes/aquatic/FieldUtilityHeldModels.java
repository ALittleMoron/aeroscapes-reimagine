package dev.aeroscapes.aquatic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.joml.Vector3f;

/** Hand geometry for dyed chalk and the native Chalk and Tide container states. */
final class FieldUtilityHeldModels {
  private FieldUtilityHeldModels() {}

  static void addResources(Path assets, Map<Path, byte[]> output) throws IOException {
    var models = new LinkedHashMap<String, JsonObject>();
    models.put("chalk:chalk", chalk());
    models.put("chalk:chalk_box", chalkBox(false));
    models.put("chalk:chalk_box_glowing", chalkBox(true));
    models.put("tide:fish_satchel", satchel(false, 0));
    models.put("tide:fish_satchel_open", satchel(true, 0));
    models.put("tide:fish_satchel_fish", satchel(true, 1));
    models.put("tide:fish_satchel_two_fish", satchel(true, 2));
    HeldItemModels.add(assets, output, models);
  }

  private static JsonObject chalk() {
    var textures = new JsonObject();
    textures.addProperty("chalk", "chalk:item/chalk");
    var parts = new JsonArray();
    ForgedHeldModels.box(
        parts, "chalk", 7.26, 5, 7.39, 8.74, 11.56, 8.61, 7.1f, 6.05f, 8.94f, 7.95f);
    tint(parts, 0);
    ForgedHeldModels.box(parts, "chalk", 7.45, 4.62, 7.54, 8.55, 5, 8.46, 8.1f, 5.05f, 9.9f, 6.9f);
    tint(parts, 0);
    ForgedHeldModels.box(
        parts, "chalk", 7.39, 11.56, 7.53, 8.61, 12.02, 8.47, 10.1f, 4.05f, 11.94f, 4.94f);
    tint(parts, 0);
    var display = new JsonObject();
    for (String context : IronHeldMesh.HANDS) {
      boolean first = context.startsWith("firstperson");
      var pose = new JsonObject();
      pose.add("rotation", IronHeldMesh.vector(first ? -24 : 15, first ? 32 : -34, 29));
      pose.add("scale", IronHeldMesh.vector(.78f, .78f, .78f));
      display.add(context, pose);
    }
    HeldItemModels.anchorHeld(display, new Vector3f(8, 6.76f, 8), new Vector3f(0, -.8f, 1.55f));
    return ForgedHeldModels.mesh(textures, parts, display, "chalk");
  }

  private static JsonObject chalkBox(boolean glowing) {
    var textures = new JsonObject();
    textures.addProperty("paper", "chalk:item/chalk_box");
    textures.addProperty("label", "chalk:item/chalk_box" + (glowing ? "_glowing" : ""));
    textures.addProperty("selected", "chalk:item/chalk_box_chalk");
    var parts = new JsonArray();
    ForgedHeldModels.box(parts, "paper", 3.8, 4.3, 5.9, 12.2, 10.18, 10.1, 9.1f, 8, 13.7f, 13);
    ForgedHeldModels.box(
        parts, "paper", 3.62, 9.99, 5.72, 12.38, 10.83, 10.28, 3.1f, 5.1f, 10, 7.85f);
    ForgedHeldModels.box(parts, "paper", 3.54, 4, 5.71, 12.46, 4.38, 10.29, 4, 13.1f, 12.9f, 13.9f);
    ForgedHeldModels.box(parts, "label", 5.36, 5.33, 10.07, 10.29, 8.77, 10.23, 4, 8.85f, 9, 12);
    ForgedHeldModels.box(
        parts, "selected", 5.78, 10.33, 8.76, 7.18, 11.1, 10.31, 4.15f, 3.1f, 6.85f, 4.85f);
    tint(parts, 1);
    var display = HeldItemModels.closedBookDisplay(4.5f, 11.5f, 6.4f, 8, .77f);
    return ForgedHeldModels.mesh(textures, parts, display, "paper");
  }

  private static JsonObject satchel(boolean open, int fish) {
    var textures = new JsonObject();
    textures.addProperty("leather", "tide:item/fish_satchel");
    textures.addProperty("thread", "tide:item/fish_satchel");
    textures.addProperty("fish", "tide:item/fish_satchel_fish");
    var parts = new JsonArray();
    leather(parts, 3.2, 3.25, 5.25, 12.6, 4.15, 10.55);
    leather(parts, 3, 4.12, 4.98, 4.03, 10.95, 10.6);
    leather(parts, 11.8, 4.12, 4.98, 12.78, 10.95, 10.6);
    leather(parts, 3.9, 4.02, 5.04, 12, 11.23, 6.1);
    leather(parts, 3.91, 3.86, 9.44, 11.97, 10.54, 10.72);
    ForgedHeldModels.box(
        parts, "thread", 5.02, 5.27, 10.68, 7, 7.11, 10.83, 4.05f, 10, 6.85f, 12.9f);
    leather(parts, 3.2, 10.37, 9.41, 12.65, 11.04, 10.84);
    leather(parts, 3.1, 10.33, 4.9, 12.77, 11.02, 5.91);
    leather(parts, 4.01, 11.05, 5.59, 11.82, 11.89, 10.14);
    if (open) rotate(parts, "x", 8, 11.33f, 5.45f, -45);
    else leather(parts, 4.14, 8.87, 10.02, 11.74, 11.29, 10.88);
    strap(parts);
    if (fish >= 1) fish(parts, 5.12, 8.93, 7.45, -22.5f);
    if (fish == 2) fish(parts, 8.65, 9.47, 7.4, 22.5f);
    var display = HeldItemModels.closedBookDisplay(4.11f, 11.52f, 6.42f, 8, .78f);
    return ForgedHeldModels.mesh(textures, parts, display, "leather");
  }

  private static void strap(JsonArray parts) {
    leather(parts, 11.94, 6.14, 6.64, 14.13, 6.62, 8.04);
    leather(parts, 13.48, 6.62, 6.64, 14.45, 11.48, 8.04);
    leather(parts, 12.05, 11.48, 6.64, 14.01, 12.52, 8.04);
    leather(parts, 10.95, 10.99, 6.64, 12.05, 12.1, 8.04);
  }

  private static void fish(JsonArray parts, double x, double y, double z, float angle) {
    float pivotX = (float) x + .89f;
    float pivotY = (float) y + 1.6f;
    float pivotZ = (float) z + .66f;
    ForgedHeldModels.box(
        parts, "fish", x, y, z, x + 1.82, y + 3.51, z + 1.37, 5.06f, 7.05f, 8.94f, 7.95f);
    rotate(parts, "z", pivotX, pivotY, pivotZ, angle);
    ForgedHeldModels.box(
        parts, "fish", x + .24, y + 3.49, z + .2, x + 1.6, y + 4.04, z + 1.14, 5.06f, 5.06f, 6.94f,
        6.95f);
    rotate(parts, "z", pivotX, pivotY, pivotZ, angle);
    ForgedHeldModels.box(
        parts, "fish", x + .28, y + 2.95, z + 1.35, x + .57, y + 3.21, z + 1.43, 5.06f, 6.06f,
        5.94f, 6.92f);
    rotate(parts, "z", pivotX, pivotY, pivotZ, angle);
    ForgedHeldModels.box(
        parts, "fish", x + .47, y + 2.27, z - .31, x + 1.04, y + 3.02, z + .08, 5.06f, 7.05f, 6.94f,
        7.95f);
    rotate(parts, "z", pivotX, pivotY, pivotZ, angle);
  }

  private static void leather(
      JsonArray parts, double x1, double y1, double z1, double x2, double y2, double z2) {
    ForgedHeldModels.box(parts, "leather", x1, y1, z1, x2, y2, z2, 7.04f, 9, 12.75f, 15);
  }

  private static void rotate(JsonArray parts, String axis, float x, float y, float z, float angle) {
    var rotation = new JsonObject();
    rotation.add("origin", IronHeldMesh.vector(x, y, z));
    rotation.addProperty("axis", axis);
    rotation.addProperty("angle", angle);
    parts.get(parts.size() - 1).getAsJsonObject().add("rotation", rotation);
  }

  private static void tint(JsonArray parts, int index) {
    var faces = parts.get(parts.size() - 1).getAsJsonObject().getAsJsonObject("faces");
    for (var entry : faces.entrySet())
      entry.getValue().getAsJsonObject().addProperty("tintindex", index);
  }
}
