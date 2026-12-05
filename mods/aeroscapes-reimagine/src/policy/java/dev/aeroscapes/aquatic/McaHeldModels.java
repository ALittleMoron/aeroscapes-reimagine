package dev.aeroscapes.aquatic;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aeroscapes.aquatic.EquipmentObjMesh.P;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/** Held forms for the Reaper's scythe and the staff made from it. */
final class McaHeldModels {
  private static final String MODEL_DIRECTORY = "models/item/equipment/mca/";
  private static final List<String> HANDS = IronHeldMesh.HANDS;
  private static final double[][] FACE_UV = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};

  private McaHeldModels() {}

  static void addResources(Path assets, Map<Path, byte[]> output) throws IOException {
    var namespace = assets.resolve("mca");
    var materials = new StringBuilder();
    var scythe =
        materials(
            namespace,
            output,
            materials,
            "scythe",
            List.of(
                new Material("wood", 0x462D2E, 0x533431, 0x38282B),
                new Material("fitting", 0x633C36, 0x7A4D46, 0x51312F),
                new Material("binding", 0x493F41, 0x5E5154, 0x3A3336),
                new Material("steel", 0x77727B, 0x827C86, 0x685F68),
                new Material("edge", 0xACA3AE, 0xB6ACB9, 0x968B9A)));
    var staff =
        materials(
            namespace,
            output,
            materials,
            "staff_of_life",
            List.of(
                new Material("wood", 0x5A3824, 0x6D4C34, 0x472C24),
                new Material("fitting", 0x60656B, 0x81838B, 0x464955),
                new Material("rod", 0xAD8B4B, 0xCCAD65, 0x856842),
                new Material("crystal", 0x9F68CA, 0xD8A7EC, 0x714791)));
    scythe(scythe);
    staff(staff);
    add(namespace, output, "scythe", scythe, false);
    add(namespace, output, "staff_of_life", staff, true);
    EquipmentModels.text(
        output, namespace.resolve(MODEL_DIRECTORY + "equipment.mtl"), materials.toString());
  }

  private static EquipmentObjMesh materials(
      Path namespace,
      Map<Path, byte[]> output,
      StringBuilder library,
      String item,
      List<Material> colors)
      throws IOException {
    var mesh = new EquipmentObjMesh();
    var atlas = new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB);
    for (int i = 0; i < colors.size(); i++) {
      Material material = colors.get(i);
      String name = item + "_" + material.name();
      int u = i % 4 * 8;
      int v = i / 4 * 8;
      mesh.material(material.name(), name);
      mesh.region(name, (u + .25) / 32, (v + .25) / 16, (u + 7.75) / 32, (v + 7.75) / 16);
      for (int y = 0; y < 8; y++)
        for (int x = 0; x < 8; x++) atlas.setRGB(u + x, v + y, material.pixel(x, y));
      library
          .append("newmtl ")
          .append(name)
          .append("\nKa 0 0 0\nKd 1 1 1\nmap_Kd mca:item/equipment/")
          .append(item)
          .append("_materials\n\n");
    }
    output.put(
        namespace.resolve("textures/item/equipment/" + item + "_materials.png"),
        EquipmentModels.png(atlas));
    return mesh;
  }

  private static void scythe(EquipmentObjMesh mesh) {
    mesh.group("snath");
    mesh.box("wood", 7.18, -5.7, 7.18, 8.82, 26.3, 8.82);
    mesh.box("fitting", 6.96, -5.95, 6.96, 9.04, -4.35, 9.04);
    mesh.box("binding", 7.08, 7.7, 7.08, 8.92, 13.8, 8.92);
    mesh.box("binding", 7.02, 18, 7.02, 8.98, 20.35, 8.98);
    mesh.group("blade_socket");
    mesh.box("fitting", 6.58, 23.45, 6.75, 9.42, 26.95, 9.25);
    mesh.box("fitting", 8.95, 24.85, 7.1, 11.1, 27.15, 8.9);
    mesh.group("blade");
    double[][] sections = {
      {9.35, 24.9, 27.1, .67},
      {11.95, 24.6, 28.2, .61},
      {15, 24.35, 28.05, .53},
      {17.55, 23.62, 27.45, .44},
      {19.78, 22.45, 26.25, .32},
      {21.46, 20.97, 24.45, .21},
      {22.38, 19.47, 21.55, .12},
      {22.67, 18.65, 18.91, .045}
    };
    P[][] blade = new P[sections.length][];
    for (int i = 0; i < sections.length; i++) {
      double[] s = sections[i];
      double x = s[0], cuttingEdge = s[1], spine = s[2], depth = s[3];
      double shoulder = cuttingEdge + (spine - cuttingEdge) * .34;
      blade[i] =
          new P[] {
            new P(x, spine, 8 + depth),
            new P(x, shoulder, 8 + depth),
            new P(x, cuttingEdge, 8.03),
            new P(x, cuttingEdge, 7.97),
            new P(x, shoulder, 8 - depth),
            new P(x, spine, 8 - depth)
          };
    }
    for (int station = 1; station < blade.length; station++) {
      P[] start = blade[station - 1], end = blade[station];
      for (int side = 0; side < start.length; side++) {
        int next = (side + 1) % start.length;
        P outward = start[side].add(start[next]).scale(.5).add(start[0].add(start[3]).scale(-.5));
        String material = side >= 1 && side <= 3 ? "edge" : "steel";
        mesh.quad(
            material,
            new P[] {start[side], start[next], end[next], end[next]},
            outward,
            new double[][] {FACE_UV[0], FACE_UV[1], FACE_UV[2], FACE_UV[2]});
        mesh.quad(
            material,
            new P[] {start[side], end[next], end[side], end[side]},
            outward,
            new double[][] {FACE_UV[0], FACE_UV[2], FACE_UV[3], FACE_UV[3]});
      }
    }
    closeBlade(mesh, blade[0], -1);
    closeBlade(mesh, blade[blade.length - 1], 1);
  }

  private static void closeBlade(EquipmentObjMesh mesh, P[] section, int side) {
    for (int i = 1; i < section.length - 1; i++)
      mesh.quad(
          "steel",
          new P[] {section[0], section[i], section[i + 1], section[i + 1]},
          new P(side, 0, 0),
          FACE_UV);
  }

  private static void staff(EquipmentObjMesh mesh) {
    mesh.group("shaft");
    mesh.box("wood", 7.19, -7.7, 7.18, 8.81, 22.56, 8.82);
    mesh.box("fitting", 6.91, -8.65, 6.92, 9.09, -6.72, 9.08);
    mesh.box("rod", 7.06, -3.4, 7.06, 8.94, -2.61, 8.94);
    mesh.box("rod", 7.08, 1.0, 7.10, 8.92, 6.45, 8.90);
    mesh.box("fitting", 6.99, 6.40, 6.97, 9.01, 7.21, 9.03);
    mesh.box("fitting", 7.02, 13.84, 7.01, 8.98, 14.60, 8.99);
    mesh.box("rod", 7.07, 18.82, 7.05, 8.93, 19.48, 8.95);
    mesh.group("open_crown");
    mesh.box("fitting", 6.61, 21.15, 6.66, 9.39, 23.06, 9.34);
    mesh.beam("fitting", new P(7.16, 22.48, 7.76), new P(5.36, 24.8, 7.55), .59, 4);
    mesh.beam("fitting", new P(5.36, 24.8, 7.55), new P(6.05, 27.0, 7.70), .43, 4);
    mesh.beam("fitting", new P(8.71, 22.43, 8.13), new P(10.47, 25.23, 8.65), .62, 4);
    mesh.beam("fitting", new P(10.47, 25.23, 8.65), new P(9.68, 28.0, 8.48), .43, 4);
    mesh.box("rod", 6.79, 22.96, 6.88, 9.21, 23.31, 9.12);
    mesh.group("crystal");
    crystal(mesh, 8.05, 22.95, 8.03, 1.63, 1.11, 7.9, 1.00);
  }

  private static void crystal(
      EquipmentObjMesh mesh,
      double x,
      double y,
      double z,
      double width,
      double depth,
      double height,
      double lean) {
    P[][] rings = {
      EquipmentObjMesh.octagonalRing(x, y, z, width * .52, depth * .54),
      EquipmentObjMesh.octagonalRing(x + lean * .3, y + height * .28, z, width, depth),
      EquipmentObjMesh.octagonalRing(x + lean * .7, y + height * .7, z, width * .85, depth * .78),
      EquipmentObjMesh.octagonalRing(x + lean, y + height, z, width * .11, depth * .11)
    };
    mesh.shell("crystal", rings);
  }

  private static void add(
      Path namespace, Map<Path, byte[]> output, String id, EquipmentObjMesh mesh, boolean staff) {
    String icon = "mca:item/" + id;
    var nativeBase =
        JsonParser.parseString(
                """
                {"parent":"builtin/generated","gui_light":"front",
                 "display":{"ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[1,1,1]}}}
                """)
            .getAsJsonObject();
    var nativeTextures = new JsonObject();
    nativeTextures.addProperty("layer0", icon);
    nativeBase.add("textures", nativeTextures);
    var wrapper = new JsonObject();
    wrapper.addProperty("loader", "neoforge:separate_transforms");
    wrapper.addProperty("gui_light", "front");
    wrapper.add("base", nativeBase);
    var children = new JsonObject();
    for (String hand : HANDS) {
      var child = new JsonObject();
      child.addProperty("parent", "mca:item/equipment/held/" + id);
      children.add(hand, child);
    }
    wrapper.add("perspectives", children);

    var model = new JsonObject();
    model.addProperty("loader", "neoforge:obj");
    model.addProperty("model", "mca:" + MODEL_DIRECTORY + id + ".obj");
    model.addProperty("automatic_culling", false);
    model.addProperty("emissive_ambient", false);
    model.addProperty("flip_v", false);
    model.addProperty("ambientocclusion", false);
    model.addProperty("render_type", "minecraft:cutout");
    var textures = new JsonObject();
    textures.addProperty("particle", icon);
    model.add("textures", textures);
    model.add("display", display(staff));

    var gson = new GsonBuilder().setPrettyPrinting().create();
    EquipmentModels.text(
        output, namespace.resolve("models/item/" + id + ".json"), gson.toJson(wrapper) + "\n");
    EquipmentModels.text(
        output,
        namespace.resolve("models/item/equipment/held/" + id + ".json"),
        gson.toJson(model) + "\n");
    EquipmentModels.text(output, namespace.resolve(MODEL_DIRECTORY + id + ".obj"), mesh.obj());
  }

  private static JsonObject display(boolean staff) {
    var result = new JsonObject();
    for (String hand : HANDS) {
      boolean first = hand.startsWith("firstperson");
      boolean left = hand.endsWith("lefthand");
      var pose = new JsonObject();
      Vector3f rotation;
      if (staff) {
        rotation = first ? new Vector3f(-19, 13, 6) : new Vector3f(57, left ? -169 : 11, -4);
      } else {
        rotation =
            first ? new Vector3f(7, left ? -66 : 114, -7) : new Vector3f(-16, left ? -40 : 0, 24);
      }
      pose.add("rotation", IronHeldMesh.vector(rotation.x, rotation.y, rotation.z));
      float scale = first ? (staff ? .71f : .59f) : (staff ? .77f : .81f);
      pose.add("scale", IronHeldMesh.vector(scale, scale, scale));
      var oneHand = new JsonObject();
      oneHand.add(hand, pose);
      HeldItemModels.anchorHeld(
          oneHand,
          new Vector3f(8, staff ? 10.6f : 11, 8),
          first ? new Vector3f(0, staff ? .7f : .5f, -.8f) : new Vector3f(0, -1.2f, 1.4f));
      result.add(hand, pose);
    }
    return result;
  }

  private record Material(String name, int middle, int light, int dark) {
    int pixel(int x, int y) {
      boolean grain = name.equals("wood") || name.equals("binding");
      int value = grain ? (3 * x + (y / 3 + x * y) % 4) % 11 : (x * 3 + y * 7 + x * y) % 13;
      return 0xff000000 | (value < 2 ? light : value < 5 ? dark : middle);
    }
  }
}
