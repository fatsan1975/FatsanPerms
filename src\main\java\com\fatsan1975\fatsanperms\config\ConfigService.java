package com.fatsan1975.fatsanperms.config;

import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.io.File;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigService {
  private final JavaPlugin plugin;

  public ConfigService(final JavaPlugin plugin) {
    this.plugin = plugin;
  }

  public PluginSettings loadSettings() {
    ensureResourceExists("messages_en.yml");
    ensureResourceExists("messages_tr.yml");
    plugin.saveDefaultConfig();
    plugin.reloadConfig();

    final FileConfiguration config = plugin.getConfig();
    final ZoneId zoneId = ZoneId.systemDefault();
    final String language = config.getString("default-language", "en").toLowerCase(Locale.ROOT);
    final String defaultGroup =
        PermissionNodes.normalizeNode(config.getString("default-group", "default"));
    final boolean debugLogging = config.getBoolean("debug-logging", false);
    final long saveDebounceMillis = Math.max(100L, config.getLong("persistence.save-debounce-millis", 750L));
    final long expirationCleanupSeconds =
        Math.max(5L, config.getLong("persistence.expiration-cleanup-seconds", 30L));
    final String exportDirectory = config.getString("persistence.export-directory", "exports");
    final String dateFormat =
        config.getString("display.datetime-format", "yyyy-MM-dd HH:mm:ss z");

    return new PluginSettings(
        language,
        defaultGroup.isBlank() ? "default" : defaultGroup,
        debugLogging,
        saveDebounceMillis,
        expirationCleanupSeconds,
        exportDirectory == null || exportDirectory.isBlank() ? "exports" : exportDirectory.trim(),
        DateTimeFormatter.ofPattern(dateFormat),
        zoneId);
  }

  private void ensureResourceExists(final String resourcePath) {
    final File targetFile = new File(plugin.getDataFolder(), resourcePath);
    if (!targetFile.exists()) {
      plugin.saveResource(resourcePath, false);
    }
  }
}
