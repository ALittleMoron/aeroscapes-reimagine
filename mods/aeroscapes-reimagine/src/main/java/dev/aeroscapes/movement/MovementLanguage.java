package dev.aeroscapes.movement;

import net.minecraft.locale.Language;

/** Display-only aliases for literals in the pinned travel equipment screens. */
public final class MovementLanguage {
  private MovementLanguage() {}

  public static String hookCategory(String text) {
    String key =
        switch (text) {
          case "Common" -> "aeroscapes.travel.hook.common";
          case "Server" -> "aeroscapes.travel.hook.server";
          case "Client" -> "aeroscapes.travel.hook.client";
          case "Parameters" -> "aeroscapes.travel.hook.parameters";
          default -> null;
        };
    return key == null ? text : Language.getInstance().getOrDefault(key, text);
  }
}
