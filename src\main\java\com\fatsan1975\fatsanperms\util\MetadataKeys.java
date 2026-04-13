package com.fatsan1975.fatsanperms.util;

import java.util.Locale;
import java.util.regex.Pattern;

public final class MetadataKeys {
  public static final String PREFIX = "prefix";
  public static final String SUFFIX = "suffix";
  public static final String ROLE = "role";

  private static final Pattern VALID_KEY = Pattern.compile("^[a-z0-9._-]+$");

  private MetadataKeys() {}

  public static String normalizeKey(final String rawKey) {
    if (rawKey == null) {
      return "";
    }

    final String normalized = rawKey.trim().toLowerCase(Locale.ROOT);
    return switch (normalized) {
      case "endfix" -> SUFFIX;
      case "rank", "group", "group-name", "display", "display-name" -> ROLE;
      default -> normalized;
    };
  }

  public static boolean isValidKey(final String rawKey) {
    return VALID_KEY.matcher(normalizeKey(rawKey)).matches();
  }
}
