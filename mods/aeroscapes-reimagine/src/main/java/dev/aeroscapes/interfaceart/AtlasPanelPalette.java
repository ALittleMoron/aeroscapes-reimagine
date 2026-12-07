package dev.aeroscapes.interfaceart;

import com.google.common.hash.Hashing;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

public final class AtlasPanelPalette {
  private static final Logger LOGGER = LogUtils.getLogger();
  private static final ResourceLocation INDEX =
      ResourceLocation.fromNamespaceAndPath("aeroscapes_reimagine", "atlas/panels.json");
  private static final Codec<Map<ResourceLocation, String>> CODEC =
      Codec.unboundedMap(ResourceLocation.CODEC, Codec.STRING);
  private static final ResourceLocation CHALK_BOX =
      ResourceLocation.parse("chalk:textures/gui/container/chalk_box.png");
  private static final ResourceLocation CHIPPED_WORKBENCH =
      ResourceLocation.parse("chipped:textures/gui/container/workbench.png");
  private static final ResourceLocation TRANSMOG_TABLE =
      ResourceLocation.parse("irons_lib:textures/gui/transmog_table.png");
  private static final ResourceLocation NUTRIENT_BUTTON =
      ResourceLocation.parse("nutritionalbalance:textures/gui/nutrient_button.png");
  private static final ResourceLocation NUTRIENT_BUTTON_HOVER =
      ResourceLocation.parse("nutritionalbalance:textures/gui/nutrient_button_hover.png");
  private static final ResourceLocation SKILLS_PANEL =
      ResourceLocation.parse("pmmo:textures/gui/player_stats.png");
  private static final ResourceLocation HEX_NOTEBOOK =
      ResourceLocation.parse("hexcasting:textures/gui/patchi_book.png");
  private static final ResourceLocation BODY_HEALTH =
      ResourceLocation.parse("legendarysurvivaloverhaul:textures/gui/body_health_screen.png");
  private static final ResourceLocation BODY_HEALTH_TUTORIAL =
      ResourceLocation.parse("legendarysurvivaloverhaul:textures/gui/tutorial_pages.png");
  // Page-local text bounds in the guarded 118 × 177 atlas cells.
  private static final int[][][] TUTORIAL_TEXT_AREAS = {
    {{9, 8, 109, 37}, {9, 44, 109, 73}, {9, 111, 110, 141}},
    {
      {40, 19, 110, 30}, {8, 38, 112, 67}, {40, 77, 110, 88},
      {8, 95, 112, 115}, {40, 124, 110, 134}, {8, 141, 112, 152}
    },
    {{9, 15, 109, 54}, {9, 74, 109, 104}, {9, 134, 110, 155}},
    {{9, 28, 109, 66}, {9, 102, 109, 150}},
    {{5, 37, 111, 48}, {4, 60, 111, 80}, {32, 81, 111, 90}, {4, 91, 111, 151}}
  };
  private static final ResourceLocation EXPOSURE_ALBUM =
      ResourceLocation.parse("exposure:textures/gui/album.png");
  private static final ResourceLocation POTTERGEIST_INVENTORY =
      ResourceLocation.parse("luminous_nether:textures/screens/inventorygui.png");
  private static final ResourceLocation RITUAL_PANEL =
      ResourceLocation.parse("luminous_nether:textures/screens/ritual_gui.png");
  private static final Map<Integer, Integer> INSET_CHROME_COLORS =
      Map.of(
          0xff000000, 0xff291b11,
          0xff373737, 0xff453223,
          0xff555555, 0xff6d533d,
          0xff8b8b8b, 0xffaa9480,
          0xff8c8c8c, 0xffaa9480,
          0xffc5c6c6, 0xffe0d1c0,
          0xffc6c6c6, 0xffd7c3b0,
          0xffffffff, 0xfff1e7d9);
  private static final Map<Integer, Integer> HEX_PATTERN_COLORS =
      Map.ofEntries(
          Map.entry(0xfff2fcfc, 0xffe0edf1),
          Map.entry(0xffebeae9, 0xffcfdde3),
          Map.entry(0xffaeaeae, 0xffad9885),
          Map.entry(0xff878787, 0xff81694f),
          Map.entry(0xffc2f2ff, 0xffbde0ef),
          Map.entry(0xff8ed7f5, 0xff88bdd2),
          Map.entry(0xff4e97d0, 0xff538cad),
          Map.entry(0xff2061a8, 0xff3d6385),
          Map.entry(0xff442b38, 0xff453223),
          Map.entry(0xff4e3544, 0xff503c2c),
          Map.entry(0xff362028, 0xff362517),
          Map.entry(0xff5e4555, 0xff624934),
          Map.entry(0xff251419, 0xff291b11));
  // Keep the notebook paper light for Patchouli's dark type and retain the ink and diagrams.
  private static final Map<Integer, Integer> HEX_NOTEBOOK_COLORS =
      Map.of(
          0xffedfafe, 0xffd9e6ec,
          0xffd5fdff, 0xffdeebf2,
          0xfff3a0cf, 0xff8d7659,
          0xffe6cbfe, 0xff84c0e9,
          0xffcc6a8d, 0xff624934,
          0xff750f5b, 0xff362517,
          0xfff38eb3, 0xff70563c);
  private static final Map<Integer, Integer> WORKBENCH_COLORS =
      Map.of(
          0xff335469, 0xff695342,
          0xff6298bc, 0xffd0bdb0,
          0xff7caacc, 0xffdaccbf,
          0xff234256, 0xff584130);
  private static final Map<Integer, Integer> TRANSMOG_COLORS =
      Map.of(
          0xff695d5e, 0xff8d7762,
          0xff504245, 0xff5e4531,
          0xffae9a87, 0xffc1ac99);
  // NativeImage pixels are ABGR: the dark Project MMO grays become the Atlas navy surfaces.
  private static final Map<Integer, Integer> SKILLS_PANEL_COLORS =
      Map.ofEntries(
          // The frame matches the Atlas inventory frame it sits against.
          Map.entry(0xff000000, 0xff291b11),
          Map.entry(0xffffffff, 0xff6d533d),
          Map.entry(0xffc6c6c6, 0xff453223),
          Map.entry(0xff555555, 0xff291b11),
          Map.entry(0xff373737, 0xff362517),
          Map.entry(0xff323232, 0xff362517),
          Map.entry(0xff2f2f2f, 0xff362517),
          Map.entry(0xff2c2c2c, 0xff453223),
          Map.entry(0xff212121, 0xff37271b),
          Map.entry(0xff5e5e5e, 0xff7e654b),
          Map.entry(0xff0f0f0f, 0xff221710),
          Map.entry(0xff0d0d0d, 0xff221710));
  // The nutrient button takes the Atlas recipe-book button frame: steel rim, gold when hovered.
  private static final Map<Integer, Integer> NUTRIENT_BUTTON_COLORS =
      Map.of(
          0xff000000, 0xff291b11,
          0xffffffff, 0xff836955,
          0xffc6c6c6, 0xff6d533d,
          0xff555555, 0xff4e3929);
  private static final Map<Integer, Integer> NUTRIENT_HOVER_COLORS =
      Map.of(
          0xff000000, 0xff291b11,
          0xffffffff, 0xff84c0e9,
          0xffc99288, 0xff7e654b,
          0xff753e34, 0xff4e3929);
  private static final Map<Integer, Integer> OVERGEARED_COLORS =
      Map.of(
          0xff000000, 0xff291b11,
          0xff373737, 0xff453223,
          0xff555555, 0xff584332,
          0xff686868, 0xff78604a,
          0xff8c8c8c, 0xffaa9480,
          0xffffffff, 0xfff1e7d9);
  private static final Map<Integer, Integer> ENCHANTING_COLORS =
      Map.ofEntries(
          Map.entry(0xff000000, 0xff291b11),
          Map.entry(0xff141414, 0xff291b11),
          Map.entry(0xff212121, 0xff453223),
          Map.entry(0xff373737, 0xff362517),
          Map.entry(0xff555555, 0xff6d533d),
          Map.entry(0xff8b8b8b, 0xffaa9480),
          Map.entry(0xff949494, 0xffb9a995),
          Map.entry(0xffa0a0a0, 0xffb9a995),
          Map.entry(0xffc6c6c6, 0xffd7c3b0),
          Map.entry(0xffffffff, 0xfff1e7d9),
          Map.entry(0xff49062d, 0xff362517),
          Map.entry(0xffb92c7c, 0xff70563c),
          Map.entry(0xffdb1387, 0xff9f7853));
  private static volatile Map<ResourceLocation, String> auditedTextures = Map.of();
  private static volatile boolean bodyHealthLabelsReplaced;
  private static volatile boolean bodyHealthTutorialReplaced;
  private static volatile boolean pottergeistInventoryLabelReplaced;

  private AtlasPanelPalette() {}

  static void refresh(ResourceManager resources) {
    auditedTextures = Map.of();
    bodyHealthLabelsReplaced = false;
    bodyHealthTutorialReplaced = false;
    pottergeistInventoryLabelReplaced = false;
    var artwork = resources.getResource(InterfaceArt.ATLAS);
    var index = resources.getResource(INDEX);
    if (artwork.isEmpty()
        || index
            .map(Resource::sourcePackId)
            .filter(artwork.get().sourcePackId()::equals)
            .isEmpty()) {
      return;
    }

    try (var reader = index.get().openAsReader()) {
      var parsed = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
      if (parsed.values().stream().anyMatch(digest -> !digest.matches("[a-f0-9]{64}"))) {
        throw new IllegalArgumentException("Invalid SHA-256 in Island Atlas panel index");
      }
      auditedTextures = Map.copyOf(parsed);
    } catch (IOException | RuntimeException exception) {
      LOGGER.warn("Cannot read the Island Atlas panel index", exception);
    }
  }

  public static NativeImage read(ResourceLocation texture, InputStream stream) throws IOException {
    boolean bodyHealth = texture.equals(BODY_HEALTH);
    boolean bodyHealthTutorial = texture.equals(BODY_HEALTH_TUTORIAL);
    boolean pottergeistInventory = texture.equals(POTTERGEIST_INVENTORY);
    if (pottergeistInventory) pottergeistInventoryLabelReplaced = false;
    if (bodyHealth) bodyHealthLabelsReplaced = false;
    if (bodyHealthTutorial) bodyHealthTutorialReplaced = false;
    String expected = auditedTextures.get(texture);
    if (expected == null) return NativeImage.read(stream);

    byte[] png = stream.readAllBytes();
    var image = NativeImage.read(new ByteArrayInputStream(png));
    // The provider can change the same path and a higher-priority pack can supply different art.
    if (Hashing.sha256().hashBytes(png).toString().equals(expected)) {
      recolor(texture, image);
      if (bodyHealth) bodyHealthLabelsReplaced = true;
      if (bodyHealthTutorial) bodyHealthTutorialReplaced = true;
      if (pottergeistInventory) pottergeistInventoryLabelReplaced = true;
    }
    return image;
  }

  public static boolean bodyHealthLabelsReplaced() {
    return bodyHealthLabelsReplaced;
  }

  public static boolean bodyHealthTutorialReplaced() {
    return bodyHealthTutorialReplaced;
  }

  public static boolean pottergeistInventoryLabelReplaced() {
    return pottergeistInventoryLabelReplaced;
  }

  private static void recolor(ResourceLocation texture, NativeImage image) {
    if (texture.equals(BODY_HEALTH_TUTORIAL)) {
      eraseTutorialText(image);
      return;
    }
    boolean photoAlbum = texture.equals(EXPOSURE_ALBUM);
    if (photoAlbum || texture.equals(BODY_HEALTH)) {
      if (!photoAlbum) eraseBodyHealthLabels(image);
      recolorInsetChrome(image, photoAlbum);
      return;
    }
    boolean terminal =
        texture.getNamespace().equals("toms_storage")
            && (texture.getPath().equals("textures/gui/storage_terminal.png")
                || texture.getPath().equals("textures/gui/crafting_terminal.png"));
    boolean barrel =
        texture.getNamespace().equals("sophisticatedstorage")
            && texture.getPath().equals("textures/gui/limited_barrels.png");
    boolean colonyContainer = texture.getNamespace().equals("minecolonies");
    boolean pottergeistInventory = texture.equals(POTTERGEIST_INVENTORY);
    if (pottergeistInventory) erasePottergeistInventoryLabel(image);
    boolean ritualPanel = texture.equals(RITUAL_PANEL);
    boolean workbench = texture.equals(CHIPPED_WORKBENCH);
    boolean transmog = texture.equals(TRANSMOG_TABLE);
    boolean skillsPanel = texture.equals(SKILLS_PANEL);
    boolean hexNotebook = texture.equals(HEX_NOTEBOOK);
    boolean hexPattern =
        texture.getNamespace().equals("hexcasting")
            && (texture.getPath().equals("textures/gui/scroll.png")
                || texture.getPath().equals("textures/gui/scroll_ancient.png")
                || texture.getPath().equals("textures/gui/slate.png"));
    boolean nutrientButton = texture.equals(NUTRIENT_BUTTON);
    boolean nutrientHover = texture.equals(NUTRIENT_BUTTON_HOVER);
    boolean overgeared = texture.getNamespace().equals("overgeared");
    boolean enchanting = texture.getNamespace().equals("immersiveenchanting");
    boolean enchantingCanvas = enchanting && texture.getPath().endsWith("background_tile.png");
    // The Chalk Box stores the toggle strips after its 176-pixel panel.
    int panelWidth = texture.equals(CHALK_BOX) ? 176 : image.getWidth();
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < panelWidth; x++) {
        int original = image.getPixelRGBA(x, y);
        int changed =
            switch (original) {
              case 0xffc4c4c4, 0xffc5c5c5, 0xffc6c6c6, 0xffc7c7c7 -> 0xffd7c3b0;
              // Tom's uses the slot gray for its white-text search input too.
              case 0xff898989, 0xff8a8a8a, 0xff8b8b8b ->
                  terminal && x >= 80 && x < 172 && y >= 4 && y < 17 ? 0xff513c2b : 0xffaa9480;
              case 0xffa4a4a4 -> barrel ? 0xffb9a995 : original;
              case 0xff969696 -> barrel ? 0xffab9883 : original;
              default -> original;
            };
        // Leave the painted tool rack and the transmog preview windows alone.
        if (pottergeistInventory || ritualPanel || colonyContainer) {
          changed = INSET_CHROME_COLORS.getOrDefault(original, original);
        } else if (workbench && (x >= 80 || y < 146)) {
          changed = WORKBENCH_COLORS.getOrDefault(original, changed);
        } else if (transmog) {
          changed = TRANSMOG_COLORS.getOrDefault(original, changed);
        } else if (skillsPanel) {
          changed = SKILLS_PANEL_COLORS.getOrDefault(original, changed);
        } else if (hexNotebook) {
          changed = HEX_NOTEBOOK_COLORS.getOrDefault(original, changed);
        } else if (hexPattern) {
          changed = HEX_PATTERN_COLORS.getOrDefault(original, changed);
        } else if (nutrientButton) {
          changed = NUTRIENT_BUTTON_COLORS.getOrDefault(original, changed);
        } else if (nutrientHover) {
          changed = NUTRIENT_HOVER_COLORS.getOrDefault(original, changed);
        } else if (overgeared) {
          changed = OVERGEARED_COLORS.getOrDefault(original, changed);
        } else if (enchantingCanvas) {
          int luminance =
              (54 * (original & 255) + 183 * (original >> 8 & 255) + 19 * (original >> 16 & 255))
                  >> 8;
          changed =
              (original & 0xff000000)
                  | ((36 + luminance / 3) << 16)
                  | ((25 + luminance / 4) << 8)
                  | (16 + luminance / 5);
        } else if (enchanting) {
          changed = ENCHANTING_COLORS.getOrDefault(original, changed);
        }
        if (changed != original) image.setPixelRGBA(x, y, changed);
      }
    }
  }

  // These two colors form the original lettering and shadow in the pinned title strip.
  private static void erasePottergeistInventoryLabel(NativeImage image) {
    for (int y = 6; y < 15; y++) {
      for (int x = 8; x < 58; x++) {
        int original = image.getPixelRGBA(x, y);
        if (original == 0xffffffff || original == 0xff404040) {
          image.setPixelRGBA(x, y, 0xffc6c6c6);
        }
      }
    }
  }

  private static void eraseBodyHealthLabels(NativeImage image) {
    replaceInk(image, 53, 13, 118, 18, Map.of(0xff2b2b2b, 0xffc5c6c6));
    replaceInk(image, 75, 38, 98, 45, Map.of(0xffaec4d2, 0xffe8f7fd));
    var arm = Map.of(0xffadc4d2, 0xffe7f7fd);
    replaceInk(image, 33, 73, 50, 79, arm);
    replaceInk(image, 123, 73, 140, 79, arm);
    var leg = Map.of(0xffacc4d2, 0xffe5f6fd);
    replaceInk(image, 45, 125, 62, 133, leg);
    replaceInk(image, 112, 125, 129, 133, leg);
    var foot = Map.of(0xffacc4d2, 0xffe4f6fd, 0xffacc3d2, 0xffe4f5fd, 0xffabc3d2, 0xffe3f5fd);
    replaceInk(image, 43, 148, 64, 155, foot);
    replaceInk(image, 110, 148, 131, 155, foot);
  }

  private static void eraseTutorialText(NativeImage image) {
    for (int page = 0; page < TUTORIAL_TEXT_AREAS.length; page++) {
      int u = page % 4 * 118;
      int v = page / 4 * 177;
      for (var rectangle : TUTORIAL_TEXT_AREAS[page]) {
        image.fillRect(
            u + rectangle[0],
            v + rectangle[1],
            rectangle[2] - rectangle[0],
            rectangle[3] - rectangle[1],
            0xff212121);
      }
    }
  }

  private static void replaceInk(
      NativeImage image, int x0, int y0, int x1, int y1, Map<Integer, Integer> ink) {
    for (int y = y0; y < y1; y++) {
      for (int x = x0; x < x1; x++) {
        var paper = ink.get(image.getPixelRGBA(x, y));
        if (paper != null) image.setPixelRGBA(x, y, paper);
      }
    }
  }

  private static void recolorInsetChrome(NativeImage image, boolean photoAlbum) {
    // The album takes its inventory from (0, 188). Body health uses the top-left frame.
    int top = photoAlbum ? 188 : 0;
    int bottom = photoAlbum ? 288 : 183;
    for (int y = top; y < bottom; y++) {
      for (int x = 0; x < 176; x++) {
        if (!photoAlbum && x >= 8 && x < 167 && y >= 29 && y < 173) continue;
        int original = image.getPixelRGBA(x, y);
        int changed = INSET_CHROME_COLORS.getOrDefault(original, original);
        if (changed != original) image.setPixelRGBA(x, y, changed);
      }
    }
  }
}
