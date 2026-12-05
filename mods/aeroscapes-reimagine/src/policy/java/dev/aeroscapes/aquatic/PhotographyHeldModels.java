package dev.aeroscapes.aquatic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.joml.Vector3f;

/** Folded photographic equipment and bound field books using their native item selections. */
final class PhotographyHeldModels {
  private static final String ATLAS = "exposure:item/equipment/photography_materials";
  private static final String GUIDE_HELD = "aspectalchemy:item/equipment/held/alchemists_guide";

  private PhotographyHeldModels() {}

  static void addResources(Path assets, Map<Path, byte[]> output) throws IOException {
    var exposure = new LinkedHashMap<String, JsonObject>();
    String[] albums = {"album", "album_one", "album_two", "album_three"};
    for (int photos = 0; photos < albums.length; photos++)
      exposure.put("exposure:" + albums[photos], album(photos, false));
    exposure.put("exposure:signed_album", album(0, true));
    exposure.put("exposure:camera_stand", foldedStand());
    HeldItemModels.add(assets, output, exposure);
    output.put(
        assets.resolve("exposure/textures/item/equipment/photography_materials.png"),
        EquipmentModels.png(materials()));

    ForgedHeldModels.add(assets, output, "aspectalchemy", "alchemists_guide", alchemistsGuide());
    var brownBook = new JsonObject();
    brownBook.addProperty("parent", "patchouli:item/book_brown");
    EquipmentModels.text(
        output,
        assets.resolve("aspectalchemy/models/item/alchemists_guide_patchouli.json"),
        patchouliCover(brownBook, GUIDE_HELD).toString());
    generatedGuide(assets, output, "irons_spellbooks", "patchouli_book", ironGuide());
    generatedGuide(assets, output, "weaversparadise", "weavers_manual", weaversManual());
  }

  private static JsonObject album(int photos, boolean signed) {
    var parts = boundBook(Material.LEATHER, Material.SPINE, Material.COPPER, Material.PAGES);
    double[][] printBounds = {
      {7.1, 10.3, 13.7, 14.64}, {8.57, 10.1, 14.28, 14.94}, {10.06, 9, 15.2, 15.3}
    };
    for (int index = 0; index < photos; index++) {
      double[] bounds = printBounds[index];
      double x = bounds[0];
      double y = bounds[1];
      double right = bounds[2];
      double top = bounds[3];
      double z = 7.22 + .47 * index;
      part(parts, Material.PHOTO, x, y, z, right, top, z + .17);
      part(parts, Material.PRINT, x + .48, y + .49, z + .13, right - .42, top - .33, z + .21);
    }
    if (signed) {
      part(parts, Material.SPINE, 6.17, 6.68, 9.40, 11.15, 10.22, 9.56);
      mark(parts, Material.LEATHER, 6.76, 8.21, 9.52, 10.44, 8.51, 9.63, 22.5);
      mark(parts, Material.LEATHER, 7.74, 7.58, 9.54, 10.60, 7.80, 9.66, -22.5);
    }
    return mesh(
        parts, HeldItemModels.boundBookDisplay(3.77f, 12.04f, 3.9f, 8.1f, .68f), Material.LEATHER);
  }

  private static JsonObject alchemistsGuide() {
    var parts = boundBook(Material.COPPER, Material.SPINE, Material.BRASS, Material.PAGES);
    part(parts, Material.BRASS, 11.82, 7.22, 9.4, 13.17, 8.76, 9.57);
    for (double x : new double[] {3.21, 11.41}) {
      part(parts, Material.BRASS, x, 2.17, 9.39, x + 1.32, 2.52, 9.58);
      part(parts, Material.BRASS, x, 13.72, 9.4, x + 1.32, 14.03, 9.58);
    }
    part(parts, Material.BLUE_DARK, 7.08, 6.21, 9.42, 9.64, 8.57, 9.66);
    part(parts, Material.BLUE_LIGHT, 7.44, 6.55, 9.6, 9.23, 8.27, 9.77);
    part(parts, Material.BLUE_DARK, 7.99, 8.43, 9.44, 8.72, 9.2, 9.64);
    part(parts, Material.BRASS, 7.76, 9.11, 9.42, 8.96, 9.47, 9.67);
    var model =
        mesh(
            parts,
            HeldItemModels.boundBookDisplay(3.77f, 12.04f, 4.06f, 8.1f, .64f),
            Material.COPPER);
    // The playable guide uses Patchouli's brown cover; the smaller vial echoes Aspect's item icon.
    model.getAsJsonObject("textures").addProperty("copper", "patchouli:item/book_brown");
    model.getAsJsonObject("textures").addProperty("spine", "patchouli:item/book_brown");
    for (var element : parts) {
      for (var side : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
        var face = side.getValue().getAsJsonObject();
        switch (face.get("texture").getAsString()) {
          case "#copper" -> face.add("uv", IronHeldMesh.vector(9.15, 5.15, 9.85, 7.85));
          case "#spine" -> face.add("uv", IronHeldMesh.vector(12.15, 7.12, 13.85, 7.84));
          default -> {}
        }
      }
    }
    return model;
  }

  private static JsonObject ironGuide() {
    var parts = boundBook(Material.CHARCOAL, Material.IRON_DARK, Material.COBALT, Material.PHOTO);
    part(parts, Material.COBALT, 10.87, 2.17, 9.38, 12.72, 13.98, 9.69);
    part(parts, Material.IRON, 10.55, 2.66, 9.59, 12.51, 4.06, 9.91);
    part(parts, Material.IRON, 10.47, 11.87, 9.58, 12.43, 13.27, 9.90);
    mark(parts, Material.IRON, 6.14, 8.70, 9.40, 8.22, 8.98, 9.61, 22.5);
    part(parts, Material.IRON, 6.55, 5.44, 9.42, 6.89, 8.91, 9.60);
    mark(parts, Material.IRON, 6.55, 5.76, 9.37, 8.63, 6.01, 9.59, -22.5);
    return mesh(
        parts,
        HeldItemModels.boundBookDisplay(3.77f, 12.04f, 4.06f, 8.1f, .65f),
        Material.CHARCOAL);
  }

  private static JsonObject weaversManual() {
    var parts =
        boundBook(Material.WEAVER_COVER, Material.CHARCOAL, Material.THREAD, Material.PHOTO);
    part(parts, Material.CHARCOAL, 3.71, 2.15, 9.40, 12.87, 3.86, 9.65);
    part(parts, Material.WEAVER_COVER, 9.27, 2.99, 9.60, 12.31, 4.04, 9.77);
    part(parts, Material.THREAD, 5.63, 5.58, 9.39, 9.44, 7.86, 9.66);
    part(parts, Material.LEATHER, 6.98, 5.87, 9.62, 8.30, 7.46, 9.82);
    mark(parts, Material.IRON, 5.35, 8.43, 9.38, 10.59, 8.68, 9.61, 22.5);
    mark(parts, Material.THREAD, 9.35, 7.20, 9.37, 10.75, 7.46, 9.58, -22.5);
    return mesh(
        parts,
        HeldItemModels.boundBookDisplay(3.77f, 12.04f, 4.06f, 8.1f, .65f),
        Material.WEAVER_COVER);
  }

  private static void generatedGuide(
      Path assets, Map<Path, byte[]> output, String namespace, String item, JsonObject mesh) {
    var modelPath = assets.resolve(namespace).resolve("models/item");
    var base = new JsonObject();
    base.addProperty("parent", "item/generated");
    var textures = new JsonObject();
    textures.addProperty("layer0", namespace + ":item/" + item);
    base.add("textures", textures);
    EquipmentModels.text(
        output, modelPath.resolve("equipment/held/" + item + ".json"), mesh.toString());
    EquipmentModels.text(
        output,
        modelPath.resolve(item + ".json"),
        patchouliCover(base, namespace + ":item/equipment/held/" + item).toString());
  }

  private static JsonArray boundBook(
      Material cover, Material spine, Material bands, Material pages) {
    var parts = new JsonArray();
    part(parts, pages, 3.63, 2.43, 6.98, 12.68, 13.81, 8.99);
    part(parts, cover, 2.96, 2.02, 6.5, 13.05, 14.15, 7.12);
    part(parts, cover, 2.94, 2.01, 8.9, 13.04, 14.16, 9.45);
    part(parts, spine, 2.41, 2.06, 6.51, 3.72, 14.1, 9.44);
    part(parts, spine, 2.24, 2.66, 6.78, 2.6, 13.56, 9.2);
    for (double y : new double[] {3.36, 11.77})
      part(parts, bands, 2.17, y, 6.38, 3.94, y + .41, 9.57);
    return parts;
  }

  private static JsonObject foldedStand() {
    var parts = new JsonArray();
    for (double x : new double[] {6.26, 8.31}) {
      for (double z : new double[] {6.28, 8.29}) {
        part(parts, Material.WOOD, x, 1.43, z, x + 1.41, 15.11, z + 1.43);
        part(parts, Material.IRON_DARK, x - .09, .24, z - .07, x + 1.49, 1.60, z + 1.51);
      }
    }
    part(parts, Material.IRON_DARK, 5.89, 14.82, 5.91, 10.13, 15.96, 10.15);
    part(parts, Material.IRON, 6.61, 15.81, 6.63, 9.42, 16.97, 9.44);
    part(parts, Material.IRON_DARK, 7.12, 16.77, 7.14, 8.88, 17.70, 8.90);
    part(parts, Material.IRON, 7.54, 17.57, 7.56, 8.47, 18.07, 8.49);
    part(parts, Material.SPINE, 6.09, 6.18, 6.11, 9.90, 6.97, 9.92);

    var display = new JsonObject();
    for (String hand : IronHeldMesh.HANDS) {
      var transform = new JsonObject();
      boolean first = hand.startsWith("firstperson");
      transform.add(
          "rotation", first ? IronHeldMesh.vector(18, -22, 0) : IronHeldMesh.vector(30, -26, -18));
      float scale = first ? .68f : .78f;
      transform.add("scale", IronHeldMesh.vector(scale, scale, scale));
      var slot = new JsonObject();
      slot.add(hand, transform);
      float edge = hand.endsWith("righthand") ? 9.55f : 6.42f;
      HeldItemModels.anchorHeld(slot, new Vector3f(edge, 6.6f, 8.0f), new Vector3f(0, -1, 1.25f));
      display.add(hand, transform);
    }
    return mesh(parts, display, Material.WOOD);
  }

  private static JsonObject patchouliCover(JsonObject base, String held) {
    var wrapper = new JsonObject();
    wrapper.addProperty("loader", "neoforge:separate_transforms");
    wrapper.addProperty("gui_light", "front");
    wrapper.add("base", base);
    var textures = new JsonObject();
    textures.addProperty("particle", ATLAS);
    wrapper.add("textures", textures);
    var perspectives = new JsonObject();
    for (String hand : IronHeldMesh.HANDS) {
      var child = new JsonObject();
      child.addProperty("parent", held);
      perspectives.add(hand, child);
    }
    wrapper.add("perspectives", perspectives);
    return wrapper;
  }

  private static JsonObject mesh(JsonArray elements, JsonObject display, Material particle) {
    var textures = new JsonObject();
    for (Material material : Material.values()) textures.addProperty(material.key(), ATLAS);
    return ForgedHeldModels.mesh(textures, elements, display, particle.key());
  }

  private static void mark(
      JsonArray elements,
      Material material,
      double x,
      double y,
      double z,
      double endX,
      double endY,
      double endZ,
      double angle) {
    part(elements, material, x, y, z, endX, endY, endZ);
    var rotation = new JsonObject();
    rotation.addProperty("axis", "z");
    rotation.addProperty("angle", angle);
    rotation.add(
        "origin",
        IronHeldMesh.vector((float) ((x + endX) * .5), (float) ((y + endY) * .5), (float) z));
    elements.get(elements.size() - 1).getAsJsonObject().add("rotation", rotation);
  }

  private static void part(
      JsonArray elements,
      Material material,
      double x,
      double y,
      double z,
      double endX,
      double endY,
      double endZ) {
    float u = material.ordinal() % 4 * 4;
    float v = material.ordinal() / 4 * 4;
    ForgedHeldModels.box(
        elements,
        material.key(),
        x,
        y,
        z,
        endX,
        endY,
        endZ,
        u + .16f,
        v + .16f,
        u + 3.84f,
        v + 3.84f);
  }

  private static BufferedImage materials() {
    var atlas = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
    for (Material material : Material.values()) {
      int tileX = material.ordinal() % 4 * 8;
      int tileY = material.ordinal() / 4 * 8;
      for (int y = 0; y < 8; y++) {
        for (int x = 0; x < 8; x++) {
          int accent =
              material == Material.WOOD
                  ? (x * 5 + (y / 3) * 2) % 17
                  : (x * 13 + y * 11 + x * y * 3) % 23;
          int rgb = accent < 4 ? material.shade : accent > 18 ? material.light : material.base;
          if (material == Material.LEATHER
              || material == Material.COPPER
              || material == Material.CHARCOAL
              || material == Material.WEAVER_COVER
              || material == Material.PAGES) rgb = softerGrain(material.base, rgb);
          atlas.setRGB(tileX + x, tileY + y, 0xff000000 | rgb);
        }
      }
    }
    return atlas;
  }

  private static int softerGrain(int base, int variation) {
    int blended = 0;
    for (int shift = 0; shift <= 16; shift += 8)
      blended |= ((((base >> shift) & 255) * 3 + ((variation >> shift) & 255)) / 4) << shift;
    return blended;
  }

  private enum Material {
    LEATHER(0x713325, 0x783729, 0x652c22),
    SPINE(0x512b25, 0x59312a, 0x47241e),
    PAGES(0xd3b78e, 0xddc39a, 0xc8a780),
    PHOTO(0xecede5, 0xf1f3ec, 0xe1e4dd),
    PRINT(0x91928b, 0x9a9c93, 0x82867f),
    WOOD(0x846b3d, 0x907749, 0x776039),
    IRON_DARK(0x575957, 0x626562, 0x4f5352),
    IRON(0x979b94, 0xa5aaa2, 0x8a8f8a),
    COPPER(0xa75841, 0xb26047, 0x974c37),
    BRASS(0xbaa178, 0xc7ad81, 0xab926b),
    BLUE_DARK(0x557285, 0x5b798e, 0x4b6577),
    BLUE_LIGHT(0x83aab5, 0x93b7c1, 0x789eaa),
    CHARCOAL(0x343641, 0x444651, 0x2e3039),
    COBALT(0x4f6186, 0x62749a, 0x455672),
    WEAVER_COVER(0x89334a, 0x9b4058, 0x782d41),
    THREAD(0xd19b5e, 0xe3ab6b, 0xba8651);

    final int base;
    final int light;
    final int shade;

    Material(int base, int light, int shade) {
      this.base = base;
      this.light = light;
      this.shade = shade;
    }

    String key() {
      return name().toLowerCase(Locale.ROOT);
    }
  }
}
