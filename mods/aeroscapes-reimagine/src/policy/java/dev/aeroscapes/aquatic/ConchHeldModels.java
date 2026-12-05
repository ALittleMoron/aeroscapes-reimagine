package dev.aeroscapes.aquatic;

import com.google.gson.JsonObject;
import dev.aeroscapes.aquatic.EquipmentObjMesh.P;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Vector3f;

final class ConchHeldModels {
  private static final String CONCH = "hybrid_aquatic:ominous_conch";
  private static final String TOOTING = CONCH + "_tooting";
  private static final String SPRITE = "hybrid_aquatic:item/ominous_conch";
  private static final String SHELL = "hybrid_aquatic:models/item/equipment/held/conch/body.obj";
  private static final int SIDES = 8;
  private static final double[][] TRIANGLE_UV = {{0, 0}, {1, 0}, {1, 1}, {1, 1}};

  private ConchHeldModels() {}

  static void addResources(Path assets, Map<Path, byte[]> output) throws IOException {
    EquipmentObjMesh shell = shell();
    Path path = assets.resolve("hybrid_aquatic/models/item/equipment/held/conch");
    output.put(path.resolve("body.obj"), shell.obj().getBytes(StandardCharsets.UTF_8));
    var materials = new StringBuilder();
    for (String material : new String[] {"shell", "ridge", "rib", "lip", "recess"}) {
      materials
          .append("newmtl ")
          .append(material)
          .append("\nKa 0 0 0\nKd 1 1 1\nmap_Kd ")
          .append(SPRITE)
          .append("\n\n");
    }
    output.put(
        path.resolve("equipment.mtl"), materials.toString().getBytes(StandardCharsets.UTF_8));

    HeldItemModels.add(assets, output, Map.of(CONCH, model(false), TOOTING, model(true)));
  }

  private static JsonObject model(boolean tooting) {
    var result = new JsonObject();
    result.addProperty("loader", "neoforge:obj");
    result.addProperty("model", SHELL);
    result.addProperty("automatic_culling", false);
    result.addProperty("emissive_ambient", false);
    result.addProperty("flip_v", false);
    result.addProperty("ambientocclusion", false);
    result.addProperty("render_type", "minecraft:cutout");
    var textures = new JsonObject();
    textures.addProperty("layer0", SPRITE);
    textures.addProperty("particle", SPRITE);
    result.add("textures", textures);
    result.add("display", display(tooting));
    return result;
  }

  private static EquipmentObjMesh shell() {
    var mesh = new EquipmentObjMesh();
    swatch(mesh, "shell", 2, 1);
    swatch(mesh, "ridge", 5, 8);
    swatch(mesh, "rib", 3, 2);
    swatch(mesh, "lip", 3, 5);
    swatch(mesh, "recess", 2, 0);
    P[] centers = {
      new P(4.8, 12.8, 8),
      new P(5.18, 12.05, 8),
      new P(6.0, 10.6, 8),
      new P(7.14, 9.55, 8),
      new P(8.5, 8.7, 8),
      new P(9.6, 7.61, 8),
      new P(10.28, 7.05, 8),
      new P(11.45, 5.95, 8),
      new P(12.25, 5.18, 8),
      new P(13.4, 4.07, 8),
      new P(14.0, 3.48, 8)
    };
    double[] widths = {2.7, 2.73, 3.08, 3.43, 2.88, 2.51, 2.06, 1.85, 1.48, 1.02, .66};
    double[] depths = {2.2, 2.3, 2.92, 3.12, 2.5, 2.35, 1.86, 1.7, 1.33, .92, .51};
    double[] dorsalRises = {.15, .22, .25, 1.03, .4, .80, .26, .6, .26, .46, .20};
    P[][] exterior = new P[centers.length][];
    for (int i = 0; i < centers.length; i++) {
      P before = centers[Math.max(0, i - 1)];
      P after = centers[Math.min(centers.length - 1, i + 1)];
      P tangent = after.add(before.scale(-1));
      double length = Math.hypot(tangent.x(), tangent.y());
      P across = new P(-tangent.y() / length, tangent.x() / length, 0);
      exterior[i] = ring(centers[i], across, widths[i], depths[i], dorsalRises[i]);
    }
    for (int i = 0; i < exterior.length - 1; i++) {
      String material =
          switch (i) {
            case 0 -> "lip";
            case 3, 5, 7, 9 -> "rib";
            case 2, 4, 6, 8 -> "ridge";
            default -> "shell";
          };
      join(mesh, material, exterior[i], exterior[i + 1], centers[i], 1);
    }
    P near = new P(5.27, 12.23, 8);
    P deep = new P(6.67, 10.13, 8);
    P[] opening = ring(near, new P(.89, .46, 0), 2.06, 1.65, .13);
    P[] throat = ring(deep, new P(.76, .65, 0), .92, .83, 0);
    join(mesh, "shell", exterior[0], opening, centers[0], 1);
    join(mesh, "recess", opening, throat, near, -1);
    cap(mesh, "recess", throat, deep, near.add(deep.scale(-1)));

    P tail = centers[centers.length - 1];
    P[] end = exterior[exterior.length - 1];
    P[] mouth = ring(tail, new P(.72, .69, 0), .36, .27, 0);
    P[] bore = ring(tail.add(new P(-.51, .49, 0)), new P(.72, .69, 0), .29, .22, 0);
    join(mesh, "lip", end, mouth, tail, 1);
    join(mesh, "recess", mouth, bore, tail, -1);
    cap(mesh, "recess", bore, tail.add(new P(-.51, .49, 0)), new P(.72, -.69, 0));
    return mesh;
  }

  private static void swatch(EquipmentObjMesh mesh, String material, int x, int y) {
    mesh.region(material, (x + .27) / 16, (y + .27) / 16, (x + .73) / 16, (y + .73) / 16);
  }

  private static P[] ring(P center, P across, double width, double depth, double rise) {
    P[] points = new P[SIDES];
    for (int side = 0; side < SIDES; side++) {
      double angle = side * Math.TAU / SIDES;
      double dorsal = side == 0 ? rise : side == 1 || side == SIDES - 1 ? rise * .35 : 0;
      points[side] =
          center
              .add(across.scale(Math.cos(angle) * width + dorsal))
              .add(new P(0, 0, Math.sin(angle) * depth));
    }
    return points;
  }

  private static void join(
      EquipmentObjMesh mesh, String material, P[] first, P[] second, P center, int direction) {
    for (int side = 0; side < SIDES; side++) {
      int next = (side + 1) % SIDES;
      P a = first[side];
      P b = first[next];
      P c = second[next];
      P d = second[side];
      P outward = a.add(b).scale(.5).add(center.scale(-1)).scale(direction);
      String tone = material.equals("rib") && side >= 2 && side <= 5 ? "shell" : material;
      mesh.quad(tone, new P[] {a, b, c, c}, outward, TRIANGLE_UV);
      mesh.quad(tone, new P[] {a, c, d, d}, outward, TRIANGLE_UV);
    }
  }

  private static void cap(EquipmentObjMesh mesh, String material, P[] ring, P center, P outward) {
    for (int side = 0; side < SIDES; side++) {
      P end = ring[(side + 1) % SIDES];
      mesh.quad(material, new P[] {center, ring[side], end, end}, outward, TRIANGLE_UV);
    }
  }

  private static JsonObject display(boolean tooting) {
    var result = new JsonObject();
    for (String hand : IronHeldMesh.HANDS) {
      boolean first = hand.startsWith("firstperson");
      boolean left = hand.endsWith("lefthand");
      Vector3f rotation =
          first
              ? left ? new Vector3f(80, 20, -60) : new Vector3f(-80, -20, -120)
              : tooting
                  ? left ? new Vector3f(30, 30, -90) : new Vector3f(30, -150, 90)
                  : new Vector3f(24, 28, -37);
      float scale = first ? .76f : tooting ? .82f : .68f;
      var transform = new JsonObject();
      transform.add("rotation", IronHeldMesh.vector(rotation.x, rotation.y, rotation.z));
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      var pose = new JsonObject();
      pose.add(hand, transform);
      HeldItemModels.anchorHeld(
          pose,
          first || tooting ? new Vector3f(9.25f, 7.9f, 8) : new Vector3f(10.55f, 6.6f, 8),
          new Vector3f(0, .4f, 1.25f));
      result.add(hand, transform);
    }
    return result;
  }
}
