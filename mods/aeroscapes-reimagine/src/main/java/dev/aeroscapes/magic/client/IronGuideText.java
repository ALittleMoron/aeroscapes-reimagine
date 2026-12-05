package dev.aeroscapes.magic.client;

import com.google.common.hash.Hashing;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.resources.ResourceLocation;

public final class IronGuideText {
  private static final String SOURCE_PATH = "patchouli_books/iss_guide_book/en_us/";
  private static final String RESOURCE =
      "/assets/aeroscapes_reimagine_guide_translations/iron_guide_text.json";
  private static final JsonObject TEXT = load();

  private IronGuideText() {}

  public static JsonObject apply(JsonObject source, ResourceLocation path, String locale) {
    if (!path.getNamespace().equals("irons_spellbooks") || !path.getPath().startsWith(SOURCE_PATH))
      return source;
    var entry =
        TEXT.getAsJsonObject("entries")
            .getAsJsonObject(path.getPath().substring(SOURCE_PATH.length()));
    if (entry == null || !entry.has(locale)) return source;
    if (!fingerprint(source.toString()).equals(entry.get("source_sha256").getAsString()))
      return source;

    // Patchouli caches its resource tree. Leave the cached value intact on language changes.
    var result = source.deepCopy();
    var changes = entry.getAsJsonObject(locale);
    copyFields(changes, result);
    var pages = changes.getAsJsonObject("pages");
    if (pages != null) {
      var nativePages = result.getAsJsonArray("pages");
      for (var change : pages.entrySet()) {
        copyFields(
            change.getValue().getAsJsonObject(),
            nativePages.get(Integer.parseInt(change.getKey())).getAsJsonObject());
      }
    }
    return result;
  }

  public static String landing(String source, String locale) {
    if (!(locale.equals("en_us") || locale.equals("ru_ru"))) return source;
    return fingerprint(source).equals(TEXT.get("landing_sha256").getAsString())
        ? "aeroscapes_reimagine.guide.iron.landing"
        : source;
  }

  private static void copyFields(JsonObject changes, JsonObject target) {
    for (var change : changes.entrySet()) {
      if (!change.getKey().equals("pages")) target.add(change.getKey(), change.getValue());
    }
  }

  private static String fingerprint(String source) {
    return Hashing.sha256().hashString(source, StandardCharsets.UTF_8).toString();
  }

  private static JsonObject load() {
    var stream = IronGuideText.class.getResourceAsStream(RESOURCE);
    if (stream == null) throw new IllegalStateException("Missing Iron guide text: " + RESOURCE);
    try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    } catch (IOException exception) {
      throw new IllegalStateException("Read Iron guide text", exception);
    }
  }
}
