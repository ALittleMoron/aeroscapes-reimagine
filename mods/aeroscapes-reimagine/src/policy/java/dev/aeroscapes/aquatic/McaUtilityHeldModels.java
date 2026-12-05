package dev.aeroscapes.aquatic;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/** Physical hand models for MCA's books, instruments, tailoring tools and gifts. */
final class McaUtilityHeldModels {
  private static final String IRON = "minecraft:block/iron_block";
  private static final List<String> BOOKS =
      List.of(
          "book_blueprint",
          "book_cult_0",
          "book_cult_1",
          "book_cult_2",
          "book_cult_ancient",
          "book_death",
          "book_family",
          "book_infection",
          "book_romance",
          "book_rose_gold",
          "book_supporters",
          "civil_registry",
          "family_tree");

  private McaUtilityHeldModels() {}

  static void addResources(Path namespace, Map<Path, byte[]> output) throws IOException {
    var artwork = new McaUtilityArtwork();
    output.put(
        namespace.resolve("textures/item/equipment/utility_materials.png"),
        EquipmentModels.png(artwork.image()));
    for (String book : BOOKS) {
      String cover = book.startsWith("book_cult_") ? "book_cult" : book;
      add(namespace, output, book, cover, book(cover, artwork));
    }
    add(namespace, output, "whistle", "whistle", whistle());
    add(namespace, output, "comb", "comb", comb());
    add(namespace, output, "needle_and_thread", "needle_and_thread", sewingKit());
    add(namespace, output, "blueprint", "blueprint", blueprint(artwork));
    add(namespace, output, "bouquet", "bouquet", bouquet(artwork));
    for (String item :
        List.of(
            "wedding_ring",
            "wedding_ring_rg",
            "engagement_ring",
            "engagement_ring_rg",
            "matchmakers_ring")) add(namespace, output, item, item, ring(item));
    tracker(namespace, output);
  }

  private static JsonObject book(String cover, McaUtilityArtwork art) {
    var style = McaUtilityArtwork.Cover.of(cover);
    var model = printedModel(cover);
    String leather = style.material("leather");
    String band = style.material("band");
    model.print(art, style.material("pages"), 3.88, 2.35, 6.48, 12.02, 13.45, 9.52);
    for (double y : new double[] {4.7, 7.1, 10.1, 11.7})
      model.print(art, style.material("page_edge"), 11.98, y, 6.57, 12.045, y + .055, 9.43);
    model.print(art, leather, 3.7, 1.8, 5.94, 12.55, 14, 6.5);
    model.print(
        art, leather, Map.of("south", style.material("front")), 3.7, 1.8, 9.5, 12.55, 14, 10.06);
    model.print(art, style.material("spine"), 2.63, 1.82, 5.93, 3.76, 13.98, 10.07);
    model.print(art, style.material("edge"), 2.37, 2.19, 6.29, 2.76, 13.61, 9.71);
    for (double y : new double[] {3.1, 11.7})
      model.print(art, band, 2.31, y, 5.84, 3.94, y + .48, 10.16);
    if (style == McaUtilityArtwork.Cover.REGISTRY || style == McaUtilityArtwork.Cover.ROSE_GOLD) {
      model.print(art, band, 12.31, 7.18, 6.3, 12.75, 8.8, 9.83);
      model.print(art, band, 11.69, 7.35, 9.86, 12.69, 8.63, 10.17);
    }
    return model.finish(HeldItemModels.boundBookDisplay(3.95f, 11.1f, 4.05f, 8.25f, .63f));
  }

  private static JsonObject whistle() {
    var model = new Model("whistle");
    model.texture("iron", IRON);
    model.texture("case", "minecraft:block/polished_andesite");
    model.texture("brass", "minecraft:block/gold_block");
    model.box("case", 7.2, 6.6, 6.72, 11.6, 9.63, 9.28, 5, 5, 10, 10);
    model.box("iron", 8.1, 5.85, 6.92, 10.94, 6.6, 9.08, 4, 4, 7, 7);
    model.box("iron", 8.08, 9.63, 6.92, 10.9, 10.38, 9.08, 4, 4, 7, 7);
    model.box("iron", 11.6, 6.92, 6.92, 12.1, 9.32, 9.08, 4, 4, 7, 7);
    model.box("iron", 4.41, 8.52, 7.01, 7.2, 9.01, 8.99, 5, 5, 9, 7);
    model.box("iron", 4.41, 7.12, 7.01, 7.2, 7.56, 8.99, 5, 5, 9, 7);
    model.box("case", 4.41, 7.56, 7.01, 7.2, 8.52, 7.34, 5, 5, 8, 7);
    model.box("case", 4.41, 7.56, 8.66, 7.2, 8.52, 8.99, 5, 5, 8, 7);
    model.box("brass", 9, 7.55, 9.28, 10.05, 8.6, 9.43, 6, 6, 8, 8);
    model.box("brass", 9, 7.55, 6.57, 10.05, 8.6, 6.72, 6, 6, 8, 8);
    var grip = new Vector3f(10.76f, 7.35f, 8);
    return model.finish(
        pairPose(
            grip,
            grip,
            .84f,
            new Vector3f(-8, -31, -36),
            new Vector3f(-8, -31, -36),
            new Vector3f(12, -32, -28),
            new Vector3f(12, -32, -28),
            new Vector3f(.12f, .8f, 1.45f)));
  }

  private static JsonObject comb() {
    var model = new Model("comb");
    model.texture("back", "minecraft:block/gray_terracotta");
    model.texture("teeth", "minecraft:block/black_concrete");
    model.box("back", 3.8, 7.4, 7.55, 12.2, 8.95, 8.45);
    for (int i = 0; i < 8; i++) {
      float x = 4 + i;
      model.box("teeth", x, 4.6 + (i == 0 || i == 7 ? .45 : 0), 7.68, x + .58, 7.4, 8.32);
    }
    return model.finish(
        objectPose(
            new Vector3f(10.8f, 8.12f, 8),
            new Vector3f(5.2f, 8.12f, 8),
            .9f,
            new Vector3f(-25, -38, -103),
            new Vector3f(-25, -38, -103)));
  }

  private static JsonObject sewingKit() {
    var model = new Model("needle_and_thread");
    model.texture("wood", "minecraft:block/stripped_spruce_log");
    model.texture("thread", "minecraft:block/white_wool");
    model.texture("iron", IRON);
    model.box("wood", 5.8, 4.55, 6.6, 9.6, 5.2, 9.4);
    model.box("thread", 6.12, 5.2, 6.85, 9.28, 8.9, 9.15);
    model.box("wood", 5.8, 8.9, 6.6, 9.6, 9.55, 9.4);
    model.box("iron", 8.8, 7.18, 7.5, 9.15, 12.4, 7.85);
    model.box("iron", 8.76, 11.55, 7.45, 9.19, 12.27, 7.9);
    model.box("thread", 8.75, 11.75, 7.9, 9.2, 12.05, 8.14);
    return model.finish(pose(new Vector3f(7.7f, 4.72f, 8), .93f, -22, -19, -12));
  }

  private static JsonObject blueprint(McaUtilityArtwork art) {
    var model = printedModel("blueprint");
    model.print(
        art,
        "board",
        Map.of("north", "backing", "east", "board_edge", "west", "board_edge"),
        3.6,
        2.1,
        7.19,
        12.4,
        13.85,
        8.35);
    model.print(art, "paper", Map.of("south", "plan"), 4.18, 2.73, 8.32, 11.82, 13.2, 8.53);
    model.print(art, "paper", 4.15, 2.61, 8.4, 4.61, 13.16, 8.57);
    model.print(art, "clamp", 4.31, 12.54, 8.27, 5.19, 13.43, 8.77);
    model.print(art, "clamp", 10.81, 12.54, 8.27, 11.69, 13.43, 8.77);
    return model.finish(
        pairPose(
            point(11.68, 4.85, 8),
            point(4.32, 4.85, 8),
            .66f,
            point(-28, -33, -6),
            point(-26, -33, -6),
            point(-18, -25, -8),
            point(-18, -25, -8),
            point(0, -1.2, 1.2)));
  }

  private static JsonObject bouquet(McaUtilityArtwork art) {
    var model = printedModel("bouquet");
    Vector3f red = stem(model, art, 7.96, 8.26, 11.3, "x", 22.5);
    Vector3f white = stem(model, art, 8.11, 8.03, 12.29, "z", -22.5);
    Vector3f yellow = stem(model, art, 7.89, 7.92, 12.18, "z", 22.5);
    Vector3f violet = stem(model, art, 8.33, 7.84, 11.5, "x", -22.5);
    Vector3f amber = stem(model, art, 8.01, 7.65, 13.88, "z", 0);
    blossom(model, art, red, "red", "red_dark", 1.32, "x", 45);
    blossom(model, art, white, "white", "pollen", 1.20, "x", 45);
    blossom(model, art, yellow, "yellow", "orange", 1.10, "x", 45);
    blossom(model, art, violet, "violet", "violet_light", .92, "x", -45);
    blossom(model, art, amber, "amber", "yellow", .83, "x", 45);
    leaf(model, art, point(6.36, 9, 7.92), false, "leaf");
    leaf(model, art, point(9.19, 7.87, 8.03), true, "leaf_shade");
    leaf(model, art, point(8.33, 8.6, 6.48), true, "leaf");
    leaf(model, art, point(7.96, 9.47, 9.99), false, "leaf_shade");
    leaf(model, art, point(8.01, 9.5, 7.65), true, "leaf");
    leaf(model, art, point(8.01, 10.64, 7.65), false, "leaf_shade");
    model.print(art, "wrap", 7.42, 4.71, 7.41, 8.58, 5.96, 8.58);
    model.print(art, "wrap_seam", 7.4, 4.89, 7.39, 8.6, 5.05, 8.6);
    model.print(art, "wrap", 7.22, 4.45, 8.29, 7.61, 5.17, 8.51);
    model.rotateLast("z", -22.5, point(7.61, 5.17, 8.35));
    return model.finish(
        pairPose(
            point(8, 5.65, 8),
            point(8, 5.65, 8),
            .7f,
            point(-10, 26, 12),
            point(-10, 26, 12),
            point(-2, 19, 8),
            point(-2, 19, 8),
            point(0, -.85, 1.4)));
  }

  private static Vector3f stem(
      Model model,
      McaUtilityArtwork art,
      double x,
      double z,
      double height,
      String axis,
      double angle) {
    var tie = point(x, 5.3, z);
    model.print(art, "stem", x - .17, 2.37, z - .17, x + .17, height, z + .17);
    if (angle != 0) model.rotateLast(axis, angle, tie);
    float radians = (float) Math.toRadians(angle);
    var length = point(0, height - tie.y, 0);
    return (axis.equals("x") ? length.rotateX(radians) : length.rotateZ(radians)).add(tie);
  }

  private static void blossom(
      Model model,
      McaUtilityArtwork art,
      Vector3f tip,
      String outer,
      String center,
      double radius,
      String axis,
      double tilt) {
    double[][] petals = {
      {-radius, -.45, .13, .281, -.24, .45},
      {.24, -.45, .185, .301, radius, .45},
      {-.4, -radius, .12, .312, .40, -.19},
      {-.36, .19, .11, .291, .36, radius},
      {-.49, -.51, .22, .273, .49, .51}
    };
    for (double[] petal : petals) petal(model, art, tip, outer, axis, tilt, petal);
    petal(model, art, tip, center, axis, tilt, new double[] {-.22, -.24, .155, .437, .22, .24});
  }

  private static void petal(
      Model model,
      McaUtilityArtwork art,
      Vector3f tip,
      String material,
      String axis,
      double tilt,
      double[] bounds) {
    model.print(
        art,
        material,
        tip.x + bounds[0],
        tip.y - bounds[2],
        tip.z + bounds[1],
        tip.x + bounds[4],
        tip.y + bounds[3],
        tip.z + bounds[5]);
    model.rotateLast(axis, tilt, tip);
  }

  private static void leaf(
      Model model, McaUtilityArtwork art, Vector3f stem, boolean right, String material) {
    double angle = right ? 22.5 : -22.5;
    model.print(
        art,
        material,
        stem.x + (right ? -.18 : -1.23),
        stem.y - .1,
        stem.z - .27,
        stem.x + (right ? 1.23 : .18),
        stem.y + .13,
        stem.z + .27);
    model.rotateLast("z", angle, stem);
    model.print(
        art,
        "leaf_tip",
        stem.x + (right ? .98 : -1.61),
        stem.y - .075,
        stem.z - .13,
        stem.x + (right ? 1.61 : -.98),
        stem.y + .07,
        stem.z + .13);
    model.rotateLast("z", angle, stem);
  }

  private static Model printedModel(String icon) {
    var model = new Model(icon);
    model.texture("material", McaUtilityArtwork.TEXTURE);
    return model;
  }

  private static Vector3f point(double x, double y, double z) {
    return new Vector3f((float) x, (float) y, (float) z);
  }

  private static JsonObject pairPose(
      Vector3f rightGrip,
      Vector3f leftGrip,
      float scale,
      Vector3f firstRight,
      Vector3f firstLeft,
      Vector3f thirdRight,
      Vector3f thirdLeft,
      Vector3f target) {
    var display = new JsonObject();
    for (String context : IronHeldMesh.HANDS) {
      boolean left = context.endsWith("lefthand");
      boolean first = context.startsWith("firstperson");
      Vector3f angles = first ? (left ? firstLeft : firstRight) : (left ? thirdLeft : thirdRight);
      var transform = new JsonObject();
      transform.add("rotation", IronHeldMesh.vector(angles.x, angles.y, angles.z));
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      var oneHand = new JsonObject();
      oneHand.add(context, transform);
      HeldItemModels.anchorHeld(oneHand, left ? leftGrip : rightGrip, target);
      display.add(context, transform);
    }
    return display;
  }

  private static JsonObject ring(String item) {
    var model = new Model(item);
    String material =
        item.endsWith("_rg")
            ? "minecraft:block/copper_block"
            : item.equals("matchmakers_ring") ? IRON : "minecraft:block/gold_block";
    model.texture("band", material);
    model.box("band", 5.6, 6.55, 7.42, 6.4, 9.45, 8.58);
    model.box("band", 9.6, 6.55, 7.42, 10.4, 9.45, 8.58);
    model.box("band", 6.55, 5.6, 7.45, 9.45, 6.4, 8.55);
    model.box("band", 6.55, 9.6, 7.45, 9.45, 10.4, 8.55);
    model.ringCorner(6.35, 6.35, -45);
    model.ringCorner(9.65, 6.35, 45);
    model.ringCorner(6.35, 9.65, 45);
    model.ringCorner(9.65, 9.65, -45);
    if (item.startsWith("engagement")) {
      model.texture("stone", "minecraft:block/diamond_block");
      model.box("band", 7.15, 10.4, 7.15, 8.85, 10.85, 8.85);
      model.box("stone", 7.25, 10.85, 7.35, 8.75, 12.1, 8.65);
    }
    return model.finish(
        objectPose(
            new Vector3f(10, 7.45f, 8),
            new Vector3f(6, 7.45f, 8),
            .76f,
            new Vector3f(-10, -42, -24),
            new Vector3f(-15, -40, -24)));
  }

  private static void tracker(Path namespace, Map<Path, byte[]> output) {
    var model = new Model("villager_tracker_16");
    model.texture("case", "minecraft:block/red_terracotta");
    model.texture("trim", "minecraft:block/brown_terracotta");
    model.box("case", 5.25, 3.1, 7.05, 10.75, 12.9, 8.75);
    model.box("trim", 4.05, 4.6, 7.05, 5.25, 11.4, 8.75);
    model.box("trim", 10.75, 4.6, 7.05, 11.95, 11.4, 8.75);
    model.box("trim", 5.05, 4.4, 6.61, 10.95, 11.6, 7.22, 4, 5, 12, 12);
    model.box("layer0", 5.0, 4.95, 8.75, 11, 11.05, 9.15, 4, 5, 12, 12);
    write(
        namespace,
        output,
        "equipment/held/villager_tracker",
        model.finish(pose(new Vector3f(11, 6.25f, 8), .86f, -27, -13, 12)));

    var defaults = wrapper("villager_tracker_16", "villager_tracker");
    var states = new JsonArray();
    states.add(angle(0, "villager_tracker"));
    for (int i = 1; i <= 32; i++) {
      int frame = (i + 16) % 32;
      String name = String.format(Locale.ROOT, "villager_tracker_%02d", frame);
      states.add(angle((i - .5) / 32, frame == 16 ? "villager_tracker" : name));
      if (frame != 16) write(namespace, output, name, wrapper(name, "villager_tracker"));
    }
    defaults.add("overrides", states);
    write(namespace, output, "villager_tracker", defaults);
  }

  private static JsonObject angle(double threshold, String model) {
    var condition = new JsonObject();
    condition.addProperty("angle", threshold);
    var override = new JsonObject();
    override.add("predicate", condition);
    override.addProperty("model", "mca:item/" + model);
    return override;
  }

  private static JsonObject objectPose(
      Vector3f rightContact, Vector3f leftContact, float scale, Vector3f right, Vector3f left) {
    var result = new JsonObject();
    for (String context : IronHeldMesh.HANDS) {
      boolean leftHand = context.endsWith("lefthand");
      var rotation = leftHand ? left : right;
      var transform = new JsonObject();
      transform.add("rotation", IronHeldMesh.vector(rotation.x, rotation.y, rotation.z));
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      var hand = new JsonObject();
      hand.add(context, transform);
      HeldItemModels.anchorHeld(
          hand, leftHand ? leftContact : rightContact, new Vector3f(0, -.6f, 1.28f));
      result.add(context, transform);
    }
    return result;
  }

  private static JsonObject pose(
      Vector3f contact, float scale, double pitch, double yaw, double roll) {
    var result = new JsonObject();
    for (String hand : IronHeldMesh.HANDS) {
      var transform = new JsonObject();
      transform.add("rotation", IronHeldMesh.vector(pitch, yaw, roll));
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      result.add(hand, transform);
    }
    HeldItemModels.anchorHeld(result, contact, new Vector3f(0, -1.2f, 1.3f));
    return result;
  }

  private static void add(
      Path namespace, Map<Path, byte[]> output, String id, String icon, JsonObject model) {
    write(namespace, output, id, wrapper(icon, id));
    write(namespace, output, "equipment/held/" + id, model);
  }

  private static JsonObject wrapper(String icon, String model) {
    String texture = "mca:item/" + icon;
    var textures = new JsonObject();
    textures.addProperty("layer0", texture);
    var base = new JsonObject();
    base.addProperty("parent", "minecraft:item/generated");
    base.add("textures", textures);
    var wrapper = new JsonObject();
    wrapper.addProperty("loader", "neoforge:separate_transforms");
    wrapper.addProperty("gui_light", "front");
    wrapper.add("base", base);
    var perspectives = new JsonObject();
    for (String hand : IronHeldMesh.HANDS) {
      var perspective = new JsonObject();
      perspective.addProperty("parent", "mca:item/equipment/held/" + model);
      if (model.equals("villager_tracker")) perspective.add("textures", textures.deepCopy());
      perspectives.add(hand, perspective);
    }
    wrapper.add("perspectives", perspectives);
    return wrapper;
  }

  private static void write(Path namespace, Map<Path, byte[]> output, String id, JsonObject model) {
    var gson = new GsonBuilder().setPrettyPrinting().create();
    EquipmentModels.text(
        output, namespace.resolve("models/item/" + id + ".json"), gson.toJson(model) + "\n");
  }

  private static final class Model {
    private final JsonObject textures = new JsonObject();
    private final JsonArray elements = new JsonArray();

    Model(String icon) {
      texture("layer0", "mca:item/" + icon);
      texture("particle", "#layer0");
    }

    void texture(String name, String asset) {
      textures.addProperty(name, asset);
    }

    void box(String material, double x, double y, double z, double toX, double toY, double toZ) {
      box(material, x, y, z, toX, toY, toZ, 3, 3, 13, 13);
    }

    void box(
        String material,
        double x,
        double y,
        double z,
        double toX,
        double toY,
        double toZ,
        double u,
        double v,
        double toU,
        double toV) {
      var box = new JsonObject();
      box.add("from", IronHeldMesh.vector(x, y, z));
      box.add("to", IronHeldMesh.vector(toX, toY, toZ));
      var faces = new JsonObject();
      for (String side : List.of("north", "south", "east", "west", "up", "down")) {
        var face = new JsonObject();
        face.addProperty("texture", "#" + material);
        face.add("uv", IronHeldMesh.vector(u, v, toU, toV));
        faces.add(side, face);
      }
      box.add("faces", faces);
      elements.add(box);
    }

    void print(
        McaUtilityArtwork art,
        String material,
        double x,
        double y,
        double z,
        double toX,
        double toY,
        double toZ) {
      print(art, material, Map.of(), x, y, z, toX, toY, toZ);
    }

    void print(
        McaUtilityArtwork art,
        String material,
        Map<String, String> faceMaterials,
        double x,
        double y,
        double z,
        double toX,
        double toY,
        double toZ) {
      var box = new JsonObject();
      box.add("from", IronHeldMesh.vector(x, y, z));
      box.add("to", IronHeldMesh.vector(toX, toY, toZ));
      var faces = new JsonObject();
      for (String side : List.of("north", "south", "east", "west", "up", "down")) {
        var face = new JsonObject();
        face.addProperty("texture", "#material");
        face.add("uv", IronHeldMesh.vector(art.uv(faceMaterials.getOrDefault(side, material))));
        faces.add(side, face);
      }
      box.add("faces", faces);
      elements.add(box);
    }

    void rotateLast(String axis, double angle, Vector3f pivot) {
      var rotation = new JsonObject();
      rotation.addProperty("axis", axis);
      rotation.addProperty("angle", angle);
      rotation.add("origin", IronHeldMesh.vector(pivot.x, pivot.y, pivot.z));
      elements.get(elements.size() - 1).getAsJsonObject().add("rotation", rotation);
    }

    void ringCorner(double x, double y, double angle) {
      box("band", x - .75, y - .4, 7.44, x + .75, y + .4, 8.56);
      var rotation = new JsonObject();
      rotation.addProperty("axis", "z");
      rotation.addProperty("angle", angle);
      rotation.add("origin", IronHeldMesh.vector(x, y, 8));
      elements.get(elements.size() - 1).getAsJsonObject().add("rotation", rotation);
    }

    JsonObject finish(JsonObject display) {
      var result = new JsonObject();
      result.addProperty("parent", "minecraft:block/block");
      result.addProperty("ambientocclusion", false);
      result.add("display", display);
      result.add("textures", textures);
      result.add("elements", elements);
      return result;
    }
  }
}
