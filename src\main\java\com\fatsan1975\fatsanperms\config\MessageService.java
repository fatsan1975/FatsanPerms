package com.fatsan1975.fatsanperms.config;

import com.fatsan1975.fatsanperms.util.Text;
import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class MessageService {
  private final JavaPlugin plugin;
  private YamlConfiguration englishMessages;
  private YamlConfiguration activeMessages;

  public MessageService(final JavaPlugin plugin) {
    this.plugin = plugin;
    this.englishMessages = new YamlConfiguration();
    this.activeMessages = new YamlConfiguration();
  }

  public void reload(final PluginSettings settings) {
    this.englishMessages = load("messages_en.yml");
    this.activeMessages =
        settings.defaultLanguage().equalsIgnoreCase("tr")
            ? load("messages_tr.yml")
            : this.englishMessages;
  }

  public void send(final CommandSender sender, final String path) {
    send(sender, path, Collections.emptyMap());
  }

  public void send(final CommandSender sender, final String path, final Map<String, String> placeholders) {
    sender.sendMessage(render(path, placeholders));
  }

  public void sendLines(
      final CommandSender sender, final String path, final Map<String, String> placeholders) {
    for (final String line : getStringList(path)) {
      sender.sendMessage(renderRaw(line, placeholders));
    }
  }

  public String render(final String path, final Map<String, String> placeholders) {
    final String raw = activeMessages.getString(path, englishMessages.getString(path, path));
    return renderRaw(raw, placeholders);
  }

  public String renderRaw(final String raw, final Map<String, String> placeholders) {
    final Map<String, String> values = new HashMap<>(placeholders);
    values.putIfAbsent("prefix", Text.colorize(getPrefix()));
    return Text.colorize(Text.replace(raw, values));
  }

  public List<String> getStringList(final String path) {
    final List<String> values = activeMessages.getStringList(path);
    if (!values.isEmpty()) {
      return values;
    }
    return englishMessages.getStringList(path);
  }

  public String getPrefix() {
    return activeMessages.getString("prefix", englishMessages.getString("prefix", "&6[FP]&r "));
  }

  private YamlConfiguration load(final String fileName) {
    return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), fileName));
  }
}
