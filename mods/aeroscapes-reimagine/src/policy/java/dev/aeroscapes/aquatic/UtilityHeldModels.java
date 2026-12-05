package dev.aeroscapes.aquatic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Vector3f;

/** Held forms for construction instruments and two native books. */
final class UtilityHeldModels {
  private UtilityHeldModels() {}

  static void addResources(Path assets, Map<Path, byte[]> output) throws IOException {
    ConchHeldModels.addResources(assets, output);
    ForgedHeldModels.add(
        assets,
        output,
        "structurize",
        "sceptergold",
        scepter("minecraft:block/gold_block", "minecraft:block/raw_gold_block"));
    ForgedHeldModels.add(
        assets,
        output,
        "structurize",
        "sceptersteel",
        scepter("minecraft:block/iron_block", "minecraft:block/polished_andesite"));
    ForgedHeldModels.add(assets, output, "structurize", "caliper", caliper());
    ForgedHeldModels.add(assets, output, "luminous_nether", "ritual_tome", ritualTome());
  }

  private static JsonObject scepter(String inset, String collar) {
    var textures = new JsonObject();
    textures.addProperty("shaft", "minecraft:block/stripped_spruce_log");
    textures.addProperty("collar", collar);
    textures.addProperty("inset", inset);
    var parts = new JsonArray();
    ForgedHeldModels.box(parts, "shaft", 7.35, .65, 7.34, 8.65, 14.2, 8.66, 5, 1, 7, 13);
    part(parts, "collar", 7.29, .3, 7.29, 8.71, 1.07, 8.71);
    part(parts, "collar", 6.95, 12.95, 6.95, 9.05, 14.48, 9.05);
    part(parts, "collar", 6.15, 14.17, 7.06, 9.85, 17.63, 8.94);
    part(parts, "collar", 6.66, 17.61, 7.25, 9.34, 18.24, 8.75);
    part(parts, "inset", 6.57, 14.61, 6.72, 9.43, 17.26, 7.09);
    part(parts, "inset", 6.57, 14.61, 8.91, 9.43, 17.26, 9.28);
    return ForgedHeldModels.mesh(
        textures,
        parts,
        instrumentDisplay(5.6f, .72f, new Vector3f(-24, -30, 45), new Vector3f(0, -.6f, 1.55f)),
        "shaft");
  }

  private static JsonObject caliper() {
    var textures = new JsonObject();
    textures.addProperty("wood", "minecraft:block/stripped_spruce_log");
    textures.addProperty("metal", "minecraft:block/iron_block");
    var parts = new JsonArray();
    for (float angle : new float[] {-22.5f, 22.5f}) {
      ForgedHeldModels.box(parts, "wood", 7.34, 3.15, 7.32, 8.66, 13.45, 8.68, 5, 2, 7, 12);
      rotateLeg(parts, angle);
      part(parts, "metal", 7.49, 2.5, 7.49, 8.51, 3.55, 8.51);
      rotateLeg(parts, angle);
      part(parts, "metal", 7.62, 1.85, 7.62, 8.38, 2.54, 8.38);
      rotateLeg(parts, angle);
    }
    part(parts, "metal", 6.73, 12.55, 6.96, 9.27, 15.04, 9.04);
    part(parts, "metal", 7.16, 13.11, 6.62, 8.84, 14.47, 7.01);
    part(parts, "metal", 7.16, 13.11, 8.99, 8.84, 14.47, 9.38);
    return ForgedHeldModels.mesh(
        textures,
        parts,
        instrumentDisplay(13.45f, .70f, new Vector3f(25, 90, 125), new Vector3f(0, -.3f, 1.55f)),
        "metal");
  }

  private static void rotateLeg(JsonArray elements, float angle) {
    var rotation = new JsonObject();
    rotation.add("origin", IronHeldMesh.vector(8, 13.6f, 8));
    rotation.addProperty("axis", "z");
    rotation.addProperty("angle", angle);
    elements.get(elements.size() - 1).getAsJsonObject().add("rotation", rotation);
  }

  private static JsonObject ritualTome() {
    var textures = new JsonObject();
    textures.addProperty("native", "luminous_nether:item/ritualtome");
    var parts = new JsonArray();
    // Sample inside opaque texels of the native book without projecting its isometric outline.
    ritualPiece(parts, 13, 8, 3.78, 2.42, 6.72, 12.12, 13.58, 9.04);
    ritualPiece(parts, 4, 5, 3.4, 1.86, 6.15, 12.62, 14.1, 6.78);
    ritualPiece(parts, 4, 5, 3.37, 1.87, 8.97, 12.6, 14.11, 9.55);
    ritualPiece(parts, 2, 7, 2.58, 1.91, 6.14, 3.82, 14.07, 9.56);
    ritualPiece(parts, 8, 5, 2.27, 2.29, 6.5, 2.7, 13.65, 9.23);
    ritualPiece(parts, 9, 8, 2.18, 3.15, 6.01, 3.92, 3.53, 9.66);
    ritualPiece(parts, 9, 8, 2.18, 12.32, 6.01, 3.92, 12.74, 9.66);

    ritualInlay(parts, 7, 5, 7.96, 8.03, 3.1, .64, -45);
    ritualInlay(parts, 10, 6, 6.50, 6.48, 1.83, 1.1, -22.5);
    ritualInlay(parts, 12, 6, 9.39, 9.05, 1.65, 1.04, -22.5);
    ritualInlay(parts, 9, 8, 10.25, 10.21, 1.06, 1.07, 45);
    ritualInlay(parts, 10, 6, 5.46, 11.76, .67, .66, 45);
    ritualInlay(parts, 12, 6, 11.42, 4.52, .73, .73, 45);
    return ForgedHeldModels.mesh(
        textures,
        parts,
        HeldItemModels.boundBookDisplay(3.57f, 11.61f, 4.08f, 8.1f, .67f),
        "native");
  }

  private static void ritualInlay(
      JsonArray parts, int u, int v, double x, double y, double w, double h, double angle) {
    ritualPiece(parts, u, v, x - w / 2, y - h / 2, 9.49, x + w / 2, y + h / 2, 9.69 + .01 * u);
    var rotation = new JsonObject();
    rotation.add("origin", IronHeldMesh.vector(x, y, 9.52));
    rotation.addProperty("axis", "z");
    rotation.addProperty("angle", angle);
    parts.get(parts.size() - 1).getAsJsonObject().add("rotation", rotation);
  }

  private static void ritualPiece(
      JsonArray parts,
      int u,
      int v,
      double x,
      double y,
      double z,
      double endX,
      double endY,
      double endZ) {
    ForgedHeldModels.box(
        parts, "native", x, y, z, endX, endY, endZ, u + .1f, v + .1f, u + .9f, v + .9f);
  }

  private static JsonObject instrumentDisplay(
      float gripY, float scale, Vector3f rotation, Vector3f target) {
    var display = new JsonObject();
    for (String context : IronHeldMesh.HANDS) {
      var transform = new JsonObject();
      transform.add("rotation", IronHeldMesh.vector(rotation.x, rotation.y, rotation.z));
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      display.add(context, transform);
    }
    HeldItemModels.anchorHeld(display, new Vector3f(8, gripY, 8), target);
    return display;
  }

  private static void part(
      JsonArray parts,
      String texture,
      double x1,
      double y1,
      double z1,
      double x2,
      double y2,
      double z2) {
    ForgedHeldModels.box(parts, texture, x1, y1, z1, x2, y2, z2, 4, 4, 8, 9);
  }
}
