package com.fatsan1975.fatsanperms.placeholder;

import com.fatsan1975.fatsanperms.FatsanPermsPlugin;
import com.fatsan1975.fatsanperms.domain.ResolvedPermissions;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.Text;
import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class FatsanPermsPlaceholderExpansion extends PlaceholderExpansion {
  private final FatsanPermsPlugin plugin;

  public FatsanPermsPlaceholderExpansion(final FatsanPermsPlugin plugin) {
    this.plugin = plugin;
  }

  @Override
  public @NotNull String getIdentifier() {
    return "fatsanperms";
  }

  @Override
  public @NotNull String getAuthor() {
    return "Fatsan1975";
  }

  @Override
  public @NotNull String getVersion() {
    return plugin.getPluginMeta().getVersion();
  }

  @Override
  public boolean persist() {
    return true;
  }

  @Override
  public @Nullable String onRequest(final OfflinePlayer offlinePlayer, final @NotNull String params) {
    if (offlinePlayer == null) {
      return "";
    }

    final Player player = offlinePlayer.getPlayer();
    final String worldName = player == null ? null : player.getWorld().getName();
    final ResolvedPermissions resolvedPermissions =
        plugin.resolver().resolveUser(offlinePlayer.getUniqueId(), worldName);
    final String normalized = params.toLowerCase(Locale.ROOT);

    return switch (normalized) {
      case "prefix" -> renderMetadata(resolvedPermissions, MetadataKeys.PREFIX, "");
      case "suffix" -> renderMetadata(resolvedPermissions, MetadataKeys.SUFFIX, "");
      case "role" -> renderMetadata(resolvedPermissions, MetadataKeys.ROLE, resolvedPermissions.primaryGroup());
      case "primary_group" -> resolvedPermissions.primaryGroup();
      case "weight" -> Integer.toString(resolvedPermissions.primaryGroupWeight());
      default -> {
        if (!normalized.startsWith("meta_")) {
          yield null;
        }
        final String key = MetadataKeys.normalizeKey(normalized.substring("meta_".length()));
        if (!MetadataKeys.isValidKey(key)) {
          yield "";
        }
        final String fallback = MetadataKeys.ROLE.equals(key) ? resolvedPermissions.primaryGroup() : "";
        yield renderMetadata(resolvedPermissions, key, fallback);
      }
    };
  }

  private String renderMetadata(
      final ResolvedPermissions resolvedPermissions, final String key, final String fallback) {
    return Text.colorize(resolvedPermissions.metadata(key).orElse(fallback));
  }
}
