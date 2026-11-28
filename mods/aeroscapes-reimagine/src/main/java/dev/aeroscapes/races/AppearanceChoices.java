package dev.aeroscapes.races;

import java.util.Locale;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Independent cosmetic layers. A missing saved value means the original skin and racial style. */
public record AppearanceChoices(
    int layers, int hairTint, int jewelryTint, int markingsTint, int shoulderTint) {
  public static final AppearanceChoices NONE =
      new AppearanceChoices(
          0, Race.DEFAULT_TINT, Race.DEFAULT_TINT, Race.DEFAULT_TINT, Race.DEFAULT_TINT);
  public static final StreamCodec<RegistryFriendlyByteBuf, AppearanceChoices> CODEC =
      StreamCodec.of(
          (buffer, appearance) -> {
            buffer.writeVarInt(appearance.layers);
            buffer.writeInt(appearance.hairTint);
            buffer.writeInt(appearance.jewelryTint);
            buffer.writeInt(appearance.markingsTint);
            buffer.writeInt(appearance.shoulderTint);
          },
          buffer ->
              new AppearanceChoices(
                  buffer.readVarInt(),
                  buffer.readInt(),
                  buffer.readInt(),
                  buffer.readInt(),
                  buffer.readInt()));

  public enum Part {
    HAIR(0x493429),
    JEWELRY(0xe5b95c),
    MARKINGS(0x465d91),
    SHOULDER(0x753b4f);

    private final int defaultColor;

    Part(int defaultColor) {
      this.defaultColor = defaultColor;
    }

    public String id() {
      return name().toLowerCase(Locale.ROOT);
    }

    public int defaultColor() {
      return defaultColor;
    }
  }

  public boolean valid() {
    if ((layers & ~0xff) != 0) return false;
    for (Part part : Part.values()) {
      if (choice(part) > 2 || tint(part) < Race.DEFAULT_TINT || tint(part) > 0xffffff) return false;
    }
    return true;
  }

  public int choice(Part part) {
    return layers >>> (2 * part.ordinal()) & 3;
  }

  public AppearanceChoices withChoice(Part part, int choice) {
    int shift = 2 * part.ordinal();
    int updated = (layers & ~(3 << shift)) | (choice << shift);
    return new AppearanceChoices(updated, hairTint, jewelryTint, markingsTint, shoulderTint);
  }

  public int tint(Part part) {
    return switch (part) {
      case HAIR -> hairTint;
      case JEWELRY -> jewelryTint;
      case MARKINGS -> markingsTint;
      case SHOULDER -> shoulderTint;
    };
  }

  public int color(Part part) {
    int tint = tint(part);
    return tint == Race.DEFAULT_TINT ? part.defaultColor() : tint;
  }

  public AppearanceChoices withTint(Part part, int tint) {
    return switch (part) {
      case HAIR -> new AppearanceChoices(layers, tint, jewelryTint, markingsTint, shoulderTint);
      case JEWELRY -> new AppearanceChoices(layers, hairTint, tint, markingsTint, shoulderTint);
      case MARKINGS -> new AppearanceChoices(layers, hairTint, jewelryTint, tint, shoulderTint);
      case SHOULDER -> new AppearanceChoices(layers, hairTint, jewelryTint, markingsTint, tint);
    };
  }

  public int[] save() {
    return new int[] {layers, hairTint, jewelryTint, markingsTint, shoulderTint};
  }

  public static AppearanceChoices read(int[] values) {
    if (values.length != 5) return NONE;
    var appearance = new AppearanceChoices(values[0], values[1], values[2], values[3], values[4]);
    return appearance.valid() ? appearance : NONE;
  }
}
