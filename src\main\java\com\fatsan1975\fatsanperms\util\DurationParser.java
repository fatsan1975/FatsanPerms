package com.fatsan1975.fatsanperms.util;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DurationParser {
  private static final Pattern TOKEN_PATTERN = Pattern.compile("(\\d+)([smhdw])", Pattern.CASE_INSENSITIVE);

  private DurationParser() {}

  public static Optional<Duration> parse(final String input) {
    if (input == null || input.isBlank()) {
      return Optional.empty();
    }

    final String normalized = input.trim().toLowerCase(Locale.ROOT);
    final Matcher matcher = TOKEN_PATTERN.matcher(normalized);
    Duration duration = Duration.ZERO;
    int consumed = 0;

    while (matcher.find()) {
      if (matcher.start() != consumed) {
        return Optional.empty();
      }

      final long value;
      try {
        value = Long.parseLong(matcher.group(1));
      } catch (final NumberFormatException ex) {
        return Optional.empty();
      }

      duration =
          switch (matcher.group(2)) {
            case "s" -> duration.plusSeconds(value);
            case "m" -> duration.plusMinutes(value);
            case "h" -> duration.plusHours(value);
            case "d" -> duration.plusDays(value);
            case "w" -> duration.plusDays(value * 7L);
            default -> duration;
          };
      consumed = matcher.end();
    }

    if (consumed != normalized.length() || duration.isZero() || duration.isNegative()) {
      return Optional.empty();
    }

    return Optional.of(duration);
  }

  public static boolean looksLikeDuration(final String input) {
    return parse(input).isPresent();
  }
}
