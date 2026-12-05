package dev.aeroscapes.aquatic;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

final class McaUtilityArtwork {
  static final String TEXTURE = "mca:item/equipment/utility_materials";
  private static final int ATLAS_SIZE = 128;
  private final BufferedImage image =
      new BufferedImage(ATLAS_SIZE, ATLAS_SIZE, BufferedImage.TYPE_INT_ARGB);
  private final Map<String, double[]> coordinates = new LinkedHashMap<>();
  private int swatches;

  enum Cover {
    BLUEPRINT(0x31345F, 0x525783, 0x20234C, 0x527AB2, 0xC5C4B1, 0x888B88),
    CULT(0x612729, 0x733034, 0x3B151C, 0x8D423B, 0xB6AE96, 0x8E7C6A),
    DEATH(0x38363B, 0x514B57, 0x2B262E, 0x823B43, 0xCFC5B5, 0xA79B89),
    FAMILY(0x70323E, 0x8A4550, 0x49252E, 0xB6864E, 0xD8CCB5, 0xA99B87),
    INFECTION(0x586333, 0x6B7341, 0x363E26, 0x8E7848, 0xC7C3A4, 0x9D9B7B),
    ROMANCE(0x793D53, 0x96546E, 0x502A3C, 0xB66C83, 0xD7BDBA, 0xAA908E),
    ROSE_GOLD(0xAA5747, 0xC06F50, 0x753D41, 0xDDA775, 0xE4CDAA, 0xB59B7B),
    SUPPORTERS(0x5C355B, 0x764B74, 0x432441, 0xAE7283, 0xD8C2A8, 0xA99885),
    REGISTRY(0x2B405F, 0x435575, 0x1B293E, 0xB36C46, 0xCAC8BD, 0x989A92);

    final int leather;
    final int edge;
    final int spine;
    final int band;
    final int pages;
    final int pageEdge;

    Cover(int leather, int edge, int spine, int band, int pages, int pageEdge) {
      this.leather = leather;
      this.edge = edge;
      this.spine = spine;
      this.band = band;
      this.pages = pages;
      this.pageEdge = pageEdge;
    }

    String material(String part) {
      return name() + "_" + part;
    }

    static Cover of(String icon) {
      return switch (icon) {
        case "book_blueprint" -> BLUEPRINT;
        case "book_cult" -> CULT;
        case "book_death" -> DEATH;
        case "book_family", "family_tree" -> FAMILY;
        case "book_infection" -> INFECTION;
        case "book_romance" -> ROMANCE;
        case "book_rose_gold" -> ROSE_GOLD;
        case "book_supporters" -> SUPPORTERS;
        case "civil_registry" -> REGISTRY;
        default -> throw new IllegalArgumentException("Unknown MCA book cover " + icon);
      };
    }
  }

  McaUtilityArtwork() {
    for (Cover cover : Cover.values()) {
      cover(cover);
      swatch(cover.material("leather"), cover.leather);
      swatch(cover.material("edge"), cover.edge);
      swatch(cover.material("spine"), cover.spine);
      swatch(cover.material("band"), cover.band);
      swatch(cover.material("pages"), cover.pages);
      swatch(cover.material("page_edge"), cover.pageEdge);
    }
    blueprint();
    swatch("board", 0x3C303A);
    swatch("board_edge", 0x4C3D40);
    swatch("clamp", 0x8B7159);
    swatch("paper", 0x8BAEDF);
    swatch("stem", 0x45643B);
    swatch("leaf", 0x4D773F);
    swatch("leaf_shade", 0x354D31);
    swatch("leaf_tip", 0x5B8349);
    swatch("wrap", 0xB7986D);
    swatch("wrap_seam", 0x876C4B);
    swatch("red", 0xBD3738);
    swatch("red_dark", 0x842737);
    swatch("white", 0xEEEADD);
    swatch("pollen", 0xEFB641);
    swatch("yellow", 0xECB92F);
    swatch("amber", 0xDF8835);
    swatch("orange", 0xD06B33);
    swatch("violet", 0x9F6DBA);
    swatch("violet_light", 0xC09ADB);
  }

  BufferedImage image() {
    return image;
  }

  double[] uv(String part) {
    double[] area = coordinates.get(part);
    if (area == null) throw new IllegalArgumentException("Unknown MCA texture part " + part);
    return area;
  }

  private void area(String name, int x, int y, int width, int height) {
    coordinates.put(name, new double[] {x / 8d, y / 8d, (x + width) / 8d, (y + height) / 8d});
  }

  private void swatch(String name, int color) {
    int x = 4 * (swatches % 32);
    int y = 104 + 4 * (swatches / 32);
    swatches++;
    var ink = image.createGraphics();
    fill(ink, color, x, y, 4, 4);
    ink.dispose();
    area(name, x + 1, y + 1, 2, 2);
  }

  private void cover(Cover cover) {
    int x = 32 * (cover.ordinal() % 3);
    int y = 34 * (cover.ordinal() / 3);
    var ink = image.getSubimage(x, y, 32, 34).createGraphics();
    fill(ink, cover.leather, 0, 0, 32, 34);
    ink.setColor(new Color(cover.edge));
    ink.drawRect(1, 1, 29, 31);
    ink.setColor(new Color(cover.spine));
    ink.drawRect(3, 3, 25, 27);
    switch (cover) {
      case BLUEPRINT -> {
        fill(ink, 0x2B3D6C, 6, 18, 20, 9);
        line(ink, 0x7195CA, 7, 25, 7, 20, 12, 20, 12, 21, 17, 21, 17, 19, 24, 19, 24, 25);
        emblem(ink, 0xB4C3DB, 12, 11, 16, 7, 20, 11, 16, 14);
        fill(ink, 0x7F94B9, 9, 12, 3, 3);
        fill(ink, 0xDBD2B4, 21, 8, 3, 3);
      }
      case CULT -> {
        emblem(ink, 0x73302F, 6, 14, 11, 8, 21, 8, 26, 14, 24, 24, 16, 28, 8, 24);
        line(ink, 0x3B141A, 9, 11, 12, 17, 16, 20, 18, 19, 18, 11);
        line(ink, 0x3B141A, 22, 14, 20, 18, 16, 20, 16, 25);
      }
      case DEATH -> {
        emblem(ink, 0x252329, 16, 6, 22, 9, 26, 16, 23, 25, 16, 28, 9, 25, 6, 17, 10, 9);
        line(ink, 0x645965, 16, 6, 22, 9, 26, 16, 23, 25, 16, 28, 9, 25, 6, 17, 10, 9, 16, 6);
        line(ink, 0x9F4B52, 10, 22, 13, 24, 16, 21, 19, 22, 22, 19);
        line(ink, 0x79353B, 12, 25, 14, 25, 17, 23, 20, 23);
      }
      case FAMILY -> {
        emblem(ink, 0x542833, 8, 11, 14, 9, 22, 11, 24, 24, 9, 26);
        emblem(ink, 0xBD8C44, 14, 8, 18, 9, 18, 12, 20, 15, 19, 22, 16, 21, 14, 18, 15, 14, 13, 11);
        line(ink, 0xE4BA5A, 15, 9, 16, 13, 17, 16, 18, 18);
      }
      case INFECTION -> {
        emblem(ink, 0x796C38, 7, 10, 11, 8, 14, 10, 15, 14, 12, 18, 8, 18);
        emblem(
            ink, 0x475128, 19, 12, 24, 11, 26, 16, 23, 19, 24, 25, 19, 27, 16, 23, 18, 18, 17, 15);
        fill(ink, 0x817449, 8, 22, 5, 3);
        fill(ink, 0x353F26, 20, 16, 3, 3);
        fill(ink, 0x454E29, 24, 9, 2, 2);
      }
      case ROMANCE -> {
        emblem(
            ink, 0x593040, 7, 12, 12, 9, 16, 12, 20, 9, 25, 12, 25, 17, 22, 21, 16, 26, 10, 21, 7,
            17);
        line(ink, 0xB86C80, 8, 14, 8, 17, 12, 21, 16, 24);
        line(ink, 0xA36277, 18, 14, 20, 12, 23, 13);
      }
      case ROSE_GOLD -> {
        emblem(
            ink, 0xD68B61, 5, 14, 10, 10, 15, 11, 18, 7, 24, 10, 27, 16, 24, 22, 19, 25, 12, 25, 7,
            21);
        line(
            ink, 0xF0BB7E, 7, 15, 13, 12, 19, 13, 21, 8, 25, 12, 25, 16, 21, 20, 17, 20, 16, 17, 12,
            18, 13, 22, 19, 24);
        fill(ink, 0x934436, 20, 11, 3, 3);
        fill(ink, 0x9D513D, 10, 16, 3, 3);
      }
      case SUPPORTERS -> {
        emblem(ink, 0x925576, 9, 10, 16, 7, 23, 10, 24, 21, 16, 27, 8, 21);
        emblem(ink, 0xC28971, 13, 10, 18, 12, 20, 18, 18, 21, 13, 18, 11, 14);
        line(ink, 0xE2AE81, 12, 13, 14, 11, 18, 15, 18, 18);
      }
      case REGISTRY -> {
        fill(ink, 0x3C5273, 5, 17, 22, 6);
        line(ink, 0x7C674F, 7, 23, 10, 21, 15, 21, 16, 16, 19, 16);
        emblem(ink, 0xC78E5F, 16, 12, 19, 7, 24, 8, 26, 11, 23, 16, 19, 16);
        fill(ink, 0x7A523B, 21, 10, 2, 3);
        fill(ink, 0xD7A774, 12, 19, 2, 2);
      }
    }
    ink.dispose();
    area(cover.material("front"), x, y, 32, 34);
  }

  private void blueprint() {
    var ink = image.getSubimage(96, 0, 32, 32).createGraphics();
    fill(ink, 0x416EB0, 0, 0, 32, 32);
    for (int grid = 3; grid < 31; grid += 4) {
      line(ink, 0x567DB7, grid, 1, grid, 30);
      line(ink, 0x567DB7, 1, grid, 30, grid);
    }
    ink.setColor(new Color(0x7298CD));
    ink.drawRect(2, 2, 27, 27);
    line(
        ink, 0xA4C6EE, 6, 22, 6, 11, 11, 11, 16, 6, 24, 14, 24, 21, 27, 21, 27, 26, 15, 26, 15, 22,
        6, 22);
    line(ink, 0xA4C6EE, 15, 7, 15, 16, 20, 16, 20, 25);
    line(ink, 0x8CB7E5, 8, 19, 12, 19, 12, 16);
    line(ink, 0xA4C6EE, 21, 11, 21, 6, 23, 6);
    line(ink, 0x9FC4EC, 6, 26, 11, 26);
    ink.dispose();
    area("plan", 96, 0, 32, 32);

    ink = image.getSubimage(96, 34, 32, 20).createGraphics();
    fill(ink, 0x3D394A, 0, 0, 32, 20);
    line(ink, 0x484355, 1, 3, 4, 3, 11, 2, 20, 3, 31, 2);
    line(ink, 0x363241, 0, 9, 10, 8, 21, 10, 30, 9);
    line(ink, 0x494355, 1, 16, 11, 17, 17, 16, 23, 17, 31, 16);
    ink.dispose();
    area("backing", 96, 34, 32, 20);
  }

  private static void fill(Graphics2D ink, int color, int x, int y, int w, int h) {
    ink.setColor(new Color(color));
    ink.fillRect(x, y, w, h);
  }

  private static void line(Graphics2D ink, int color, int... points) {
    ink.setColor(new Color(color));
    for (int i = 2; i < points.length; i += 2) {
      ink.drawLine(points[i - 2], points[i - 1], points[i], points[i + 1]);
    }
  }

  private static void emblem(Graphics2D ink, int color, int... points) {
    int[] x = new int[points.length / 2];
    int[] y = new int[x.length];
    for (int i = 0; i < x.length; i++) {
      x[i] = points[2 * i];
      y[i] = points[2 * i + 1];
    }
    ink.setColor(new Color(color));
    ink.fillPolygon(x, y, x.length);
  }
}
