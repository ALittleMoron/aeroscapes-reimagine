package dev.aeroscapes.aquatic;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Physical shaft in the native haft's local coordinates. */
final class PyriumStaffShaft {
  private static final String MATERIAL = "aeroscapes_reimagine:item/equipment/pyrium_staff_shaft";
  private static final int[] COLORS = {0x623C40, 0x88482E, 0xA96734, 0xC18B3F};

  private PyriumStaffShaft() {}

  static void addResources(Path assets, Map<Path, byte[]> output) throws IOException {
    var model = new JsonObject();
    model.addProperty("parent", "minecraft:block/block");
    model.addProperty("ambientocclusion", false);
    var textures = new JsonObject();
    textures.addProperty("particle", MATERIAL);
    textures.addProperty("shaft", MATERIAL);
    model.add("textures", textures);
    var pieces = new JsonArray();
    pieces.add(section("Closed ferrule", -2.9, -2.5, .57, .93, 1, true, false));
    pieces.add(section("Ferrule rim", -2.54, -1.6, .74, 1.15, 2, true, true));
    pieces.add(section("Lower forged shaft", -1.64, 6.55, .53, .88, 0, false, false));
    pieces.add(section("Copper binding", 6.51, 7.09, .72, 1.12, 2, true, false));
    pieces.add(section("Wrapped grip", 7.05, 9.14, .64, 1.05, 1, false, false));
    pieces.add(section("Pyrium grip ring", 9.1, 9.59, .72, 1.12, 3, true, true));
    pieces.add(section("Upper forged shaft", 9.55, 13.4, .53, .88, 0, false, false));
    pieces.add(section("Head socket", 13.36, 14.55, .81, 1.12, 2, true, true));
    model.add("elements", pieces);
    EquipmentModels.text(
        output,
        assets.resolve("irons_spellbooks/models/item/equipment/held/pyrium_staff_shaft.json"),
        new GsonBuilder().setPrettyPrinting().create().toJson(model) + "\n");

    var texture = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < texture.getHeight(); y++) {
      for (int x = 0; x < texture.getWidth(); x++) {
        int material = x / 4;
        int grain = Math.floorMod(x * 11 + y * 7 + x * y, 9) - 4;
        int shade = material == 1 ? (Math.floorMod(y + x / 2, 3) - 1) * 5 : 0;
        texture.setRGB(x, y, EquipmentModels.shaded(COLORS[material], shade + grain));
      }
    }
    output.put(
        assets.resolve("aeroscapes_reimagine/textures/item/equipment/pyrium_staff_shaft.png"),
        EquipmentModels.png(texture));
  }

  private static JsonObject section(
      String name,
      double start,
      double end,
      double halfWidth,
      double halfDepth,
      int material,
      boolean down,
      boolean up) {
    var cube = new JsonObject();
    cube.addProperty("name", name);
    cube.add("from", vector(8 - halfWidth, start, 8 - halfDepth));
    cube.add("to", vector(8 + halfWidth, end, 8 + halfDepth));
    var rotation = new JsonObject();
    rotation.add("origin", vector(8, 8, 8));
    rotation.addProperty("axis", "z");
    rotation.addProperty("angle", -45);
    cube.add("rotation", rotation);

    var faces = new JsonObject();
    double middle = material * 4 + 2;
    double bottomV = 14 - (start + 2.9) * .7;
    double topV = 14 - (end + 2.9) * .7;
    for (String face : List.of("north", "south")) {
      faces.add(face, sample(middle - halfWidth, topV, middle + halfWidth, bottomV));
    }
    for (String face : List.of("east", "west")) {
      faces.add(face, sample(middle - halfDepth, topV, middle + halfDepth, bottomV));
    }
    if (up) faces.add("up", sample(middle - halfWidth, 5, middle + halfWidth, 5 + 2 * halfDepth));
    if (down)
      faces.add("down", sample(middle - halfWidth, 9, middle + halfWidth, 9 + 2 * halfDepth));
    cube.add("faces", faces);
    return cube;
  }

  private static JsonObject sample(double minU, double minV, double maxU, double maxV) {
    var face = new JsonObject();
    var uv = vector(minU, minV, maxU);
    uv.add(maxV);
    face.add("uv", uv);
    face.addProperty("texture", "#shaft");
    return face;
  }

  private static JsonArray vector(double x, double y, double z) {
    var vector = new JsonArray();
    vector.add(x);
    vector.add(y);
    vector.add(z);
    return vector;
  }
}
