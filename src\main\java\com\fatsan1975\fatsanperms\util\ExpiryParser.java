package com.fatsan1975.fatsanperms.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

public final class ExpiryParser {
  private static final List<DateTimeFormatter> LOCAL_FORMATS =
      List.of(
          DateTimeFormatter.ISO_LOCAL_DATE_TIME,
          DateTimeFormatter.ofPattern("yyyy-MM-dd_HH:mm"),
          DateTimeFormatter.ofPattern("yyyy-MM-dd_HH:mm:ss"));

  private ExpiryParser() {}

  public static Optional<Instant> parse(final String input, final ZoneId zoneId) {
    if (input == null || input.isBlank()) {
      return Optional.empty();
    }

    final String normalized = input.trim();
    final Optional<java.time.Duration> duration = DurationParser.parse(normalized);
    if (duration.isPresent()) {
      return Optional.of(Instant.now().plus(duration.orElseThrow()));
    }

    try {
      return Optional.of(Instant.parse(normalized));
    } catch (final DateTimeParseException ignored) {
      // Fall through to local datetime parsing.
    }

    for (final DateTimeFormatter formatter : LOCAL_FORMATS) {
      try {
        return Optional.of(LocalDateTime.parse(normalized, formatter).atZone(zoneId).toInstant());
      } catch (final DateTimeParseException ignored) {
        // Try next format.
      }
    }

    return Optional.empty();
  }
}
