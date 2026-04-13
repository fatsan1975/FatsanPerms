package com.fatsan1975.fatsanperms.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;

public final class Text {
  private static final Pattern HEX_PATTERN = Pattern.compile("(?i)&?#([0-9a-f]{6})");

  private Text() {}

  public static String colorize(final String input) {
    if (input == null || input.isEmpty()) {
      return "";
    }
    return ChatColor.translateAlternateColorCodes('&', translateHexColorCodes(input));
  }

  public static String replace(final String template, final Map<String, String> placeholders) {
    String rendered = template;
    for (final Map.Entry<String, String> entry : placeholders.entrySet()) {
      rendered = rendered.replace("{" + entry.getKey() + "}", entry.getValue());
    }
    return rendered;
  }

  public static String formatCollection(final Collection<String> values) {
    if (values.isEmpty()) {
      return "-";
    }
    return String.join(", ", new TreeSet<>(values));
  }

  public static String formatInstant(
      final Instant instant, final DateTimeFormatter formatter, final ZoneId zoneId) {
    return formatter.withZone(zoneId).format(instant);
  }

  private static String translateHexColorCodes(final String input) {
    final Matcher matcher = HEX_PATTERN.matcher(input);
    final StringBuffer output = new StringBuffer();
    while (matcher.find()) {
      final String hex = matcher.group(1);
      final StringBuilder replacement = new StringBuilder("§x");
      for (final char character : hex.toCharArray()) {
        replacement.append('§').append(character);
      }
      matcher.appendReplacement(output, Matcher.quoteReplacement(replacement.toString()));
    }
    matcher.appendTail(output);
    return output.toString();
  }
}
