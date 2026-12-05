package dev.aeroscapes.aquatic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Vector3f;

/** In-hand forms for the native dart and field repair kit. */
final class CompanionHeldModels {
  private static final String NAMESPACE = "aeroscapes_reimagine";

  private CompanionHeldModels() {}

  static void addResources(Path assets, Map<Path, byte[]> output) {
    ForgedHeldModels.add(assets, output, NAMESPACE, "poison_dart", dart(), "none");
    ForgedHeldModels.add(assets, output, NAMESPACE, "field_repair_kit", repairKit());
  }

  private static JsonObject dart() {
    var textures = new JsonObject();
    textures.addProperty("shaft", "minecraft:block/stripped_spruce_log");
    textures.addProperty("flight", "minecraft:block/purple_terracotta");
    textures.addProperty("collar", "minecraft:block/raw_copper_block");
    textures.addProperty("venom", "minecraft:block/moss_block");
    textures.addProperty("point", "minecraft:block/iron_block");
    var parts = new JsonArray();
    piece(parts, "shaft", 7.7, 4.05, 7.68, 8.3, 12.73, 8.32);
    piece(parts, "flight", 6.93, 3.68, 7.85, 9.07, 6.23, 8.15);
    piece(parts, "flight", 7.85, 3.69, 6.93, 8.15, 6.24, 9.07);
    piece(parts, "collar", 7.56, 10.7, 7.57, 8.44, 11.14, 8.43);
    piece(parts, "venom", 7.53, 11.13, 7.52, 8.47, 12.7, 8.48);
    piece(parts, "point", 7.7, 12.65, 7.7, 8.3, 13.85, 8.3);
    piece(parts, "point", 7.86, 13.83, 7.86, 8.14, 14.23, 8.14);
    JsonObject display =
        display(
            new Vector3f(8, 8.5f, 8), new Vector3f(0, .45f, 1.7f), new Vector3f(-26, -68, 75), 1);
    return ForgedHeldModels.mesh(textures, parts, display, "shaft");
  }

  private static JsonObject repairKit() {
    var textures = new JsonObject();
    textures.addProperty("leather", "minecraft:block/brown_terracotta");
    textures.addProperty("lining", "minecraft:block/stripped_spruce_log");
    textures.addProperty("belt", "minecraft:block/stripped_dark_oak_log");
    textures.addProperty("metal", "minecraft:block/iron_block");
    textures.addProperty("buckle", "minecraft:block/raw_copper_block");
    var parts = new JsonArray();
    piece(parts, "lining", 4.48, 4.18, 7.22, 11.52, 10.01, 8.76);
    piece(parts, "leather", 4.46, 4.17, 8.71, 11.54, 8.84, 9.44);
    piece(parts, "leather", 4.32, 4.39, 7.25, 4.55, 9.19, 9.22);
    piece(parts, "leather", 11.52, 4.39, 7.25, 11.68, 9.19, 9.22);
    piece(parts, "belt", 4.40, 5.78, 9.40, 11.61, 6.67, 9.65);
    piece(parts, "buckle", 7.27, 5.67, 9.62, 8.15, 6.81, 9.88);
    piece(parts, "metal", 5.44, 8.62, 8.30, 6.22, 12.04, 8.78);
    piece(parts, "metal", 4.97, 11.90, 8.24, 6.70, 12.51, 8.85);
    piece(parts, "metal", 4.99, 12.39, 8.27, 5.50, 13.13, 8.82);
    piece(parts, "metal", 6.14, 12.39, 8.27, 6.67, 13.04, 8.82);
    piece(parts, "belt", 8.53, 8.63, 8.32, 9.48, 10.78, 8.83);
    piece(parts, "metal", 8.68, 10.74, 8.36, 9.31, 12.25, 8.78);
    piece(parts, "metal", 8.77, 12.22, 8.41, 9.24, 12.59, 8.72);
    JsonObject display =
        display(
            new Vector3f(8.2f, 5.15f, 7.94f),
            new Vector3f(0, -.25f, 1.15f),
            new Vector3f(22, -16, -13),
            .82f);
    return ForgedHeldModels.mesh(textures, parts, display, "leather");
  }

  private static JsonObject display(
      Vector3f grip, Vector3f target, Vector3f rotation, float scale) {
    var display = new JsonObject();
    for (String context : IronHeldMesh.HANDS) {
      var transform = new JsonObject();
      transform.add("rotation", IronHeldMesh.vector(rotation.x, rotation.y, rotation.z));
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      display.add(context, transform);
    }
    HeldItemModels.anchorHeld(display, grip, target);
    return display;
  }

  private static void piece(
      JsonArray parts,
      String texture,
      double x1,
      double y1,
      double z1,
      double x2,
      double y2,
      double z2) {
    ForgedHeldModels.box(parts, texture, x1, y1, z1, x2, y2, z2, 4, 4, 7, 8);
  }
}
