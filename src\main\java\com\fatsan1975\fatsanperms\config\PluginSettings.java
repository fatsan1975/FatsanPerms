package com.fatsan1975.fatsanperms.config;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record PluginSettings(
    String defaultLanguage,
    String defaultGroup,
    boolean debugLogging,
    long saveDebounceMillis,
    long expirationCleanupSeconds,
    String exportDirectory,
    DateTimeFormatter dateTimeFormatter,
    ZoneId zoneId) {}
