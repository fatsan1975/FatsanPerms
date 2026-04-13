package com.fatsan1975.fatsanperms.vault;

import com.fatsan1975.fatsanperms.domain.ResolvedPermissions;
import com.fatsan1975.fatsanperms.service.GroupManager;
import com.fatsan1975.fatsanperms.service.PermissionResolver;
import com.fatsan1975.fatsanperms.service.UserManager;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.Text;
import net.milkbowl.vault.chat.Chat;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.plugin.Plugin;

public final class VaultChatProvider extends Chat {
  private final Plugin plugin;
  private final UserManager userManager;
  private final GroupManager groupManager;
  private final PermissionResolver permissionResolver;

  public VaultChatProvider(
      final Plugin plugin,
      final Permission permissionProvider,
      final UserManager userManager,
      final GroupManager groupManager,
      final PermissionResolver permissionResolver) {
    super(permissionProvider);
    this.plugin = plugin;
    this.userManager = userManager;
    this.groupManager = groupManager;
    this.permissionResolver = permissionResolver;
  }

  @Override
  public String getName() {
    return "FatsanPerms";
  }

  @Override
  public boolean isEnabled() {
    return plugin.isEnabled();
  }

  @Override
  public String getPlayerPrefix(final String world, final String player) {
    return playerStringMetadata(world, player, MetadataKeys.PREFIX, "");
  }

  @Override
  public void setPlayerPrefix(final String world, final String player, final String prefix) {
    userManager
        .resolveTarget(player)
        .ifPresent(target -> userManager.setMetadata(target.uuid(), target.displayName(), MetadataKeys.PREFIX, prefix, world, null));
  }

  @Override
  public String getPlayerSuffix(final String world, final String player) {
    return playerStringMetadata(world, player, MetadataKeys.SUFFIX, "");
  }

  @Override
  public void setPlayerSuffix(final String world, final String player, final String suffix) {
    userManager
        .resolveTarget(player)
        .ifPresent(target -> userManager.setMetadata(target.uuid(), target.displayName(), MetadataKeys.SUFFIX, suffix, world, null));
  }

  @Override
  public String getGroupPrefix(final String world, final String group) {
    return Text.colorize(permissionResolver.groupMetadata(group, world, MetadataKeys.PREFIX).orElse(""));
  }

  @Override
  public void setGroupPrefix(final String world, final String group, final String prefix) {
    if (groupManager.group(group) != null) {
      groupManager.setMetadata(group, MetadataKeys.PREFIX, prefix, world, null);
    }
  }

  @Override
  public String getGroupSuffix(final String world, final String group) {
    return Text.colorize(permissionResolver.groupMetadata(group, world, MetadataKeys.SUFFIX).orElse(""));
  }

  @Override
  public void setGroupSuffix(final String world, final String group, final String suffix) {
    if (groupManager.group(group) != null) {
      groupManager.setMetadata(group, MetadataKeys.SUFFIX, suffix, world, null);
    }
  }

  @Override
  public int getPlayerInfoInteger(final String world, final String player, final String node, final int defaultValue) {
    final String value = playerRawMetadata(world, player, node, null);
    if (value == null) {
      return defaultValue;
    }
    try {
      return Integer.parseInt(value);
    } catch (final NumberFormatException ignored) {
      return defaultValue;
    }
  }

  @Override
  public void setPlayerInfoInteger(final String world, final String player, final String node, final int value) {
    setPlayerInfoString(world, player, node, Integer.toString(value));
  }

  @Override
  public int getGroupInfoInteger(final String world, final String group, final String node, final int defaultValue) {
    final String value = permissionResolver.groupMetadata(group, world, node).orElse(null);
    if (value == null) {
      return defaultValue;
    }
    try {
      return Integer.parseInt(value);
    } catch (final NumberFormatException ignored) {
      return defaultValue;
    }
  }

  @Override
  public void setGroupInfoInteger(final String world, final String group, final String node, final int value) {
    setGroupInfoString(world, group, node, Integer.toString(value));
  }

  @Override
  public double getPlayerInfoDouble(
      final String world, final String player, final String node, final double defaultValue) {
    final String value = playerRawMetadata(world, player, node, null);
    if (value == null) {
      return defaultValue;
    }
    try {
      return Double.parseDouble(value);
    } catch (final NumberFormatException ignored) {
      return defaultValue;
    }
  }

  @Override
  public void setPlayerInfoDouble(final String world, final String player, final String node, final double value) {
    setPlayerInfoString(world, player, node, Double.toString(value));
  }

  @Override
  public double getGroupInfoDouble(
      final String world, final String group, final String node, final double defaultValue) {
    final String value = permissionResolver.groupMetadata(group, world, node).orElse(null);
    if (value == null) {
      return defaultValue;
    }
    try {
      return Double.parseDouble(value);
    } catch (final NumberFormatException ignored) {
      return defaultValue;
    }
  }

  @Override
  public void setGroupInfoDouble(final String world, final String group, final String node, final double value) {
    setGroupInfoString(world, group, node, Double.toString(value));
  }

  @Override
  public boolean getPlayerInfoBoolean(
      final String world, final String player, final String node, final boolean defaultValue) {
    final String value = playerRawMetadata(world, player, node, null);
    return value == null ? defaultValue : Boolean.parseBoolean(value);
  }

  @Override
  public void setPlayerInfoBoolean(final String world, final String player, final String node, final boolean value) {
    setPlayerInfoString(world, player, node, Boolean.toString(value));
  }

  @Override
  public boolean getGroupInfoBoolean(
      final String world, final String group, final String node, final boolean defaultValue) {
    final String value = permissionResolver.groupMetadata(group, world, node).orElse(null);
    return value == null ? defaultValue : Boolean.parseBoolean(value);
  }

  @Override
  public void setGroupInfoBoolean(final String world, final String group, final String node, final boolean value) {
    setGroupInfoString(world, group, node, Boolean.toString(value));
  }

  @Override
  public String getPlayerInfoString(
      final String world, final String player, final String node, final String defaultValue) {
    return playerStringMetadata(world, player, node, defaultValue);
  }

  @Override
  public void setPlayerInfoString(final String world, final String player, final String node, final String value) {
    userManager
        .resolveTarget(player)
        .ifPresent(target -> userManager.setMetadata(target.uuid(), target.displayName(), node, value, world, null));
  }

  @Override
  public String getGroupInfoString(
      final String world, final String group, final String node, final String defaultValue) {
    return Text.colorize(permissionResolver.groupMetadata(group, world, node).orElse(defaultValue));
  }

  @Override
  public void setGroupInfoString(final String world, final String group, final String node, final String value) {
    if (groupManager.group(group) != null) {
      groupManager.setMetadata(group, node, value, world, null);
    }
  }

  private String playerStringMetadata(
      final String world, final String player, final String key, final String defaultValue) {
    return Text.colorize(playerRawMetadata(world, player, key, defaultValue));
  }

  private String playerRawMetadata(
      final String world, final String player, final String key, final String defaultValue) {
    return userManager
        .resolveTarget(player)
        .map(
            target -> {
              final ResolvedPermissions resolvedPermissions =
                  permissionResolver.resolveUser(target.uuid(), world);
              if (MetadataKeys.ROLE.equals(MetadataKeys.normalizeKey(key))) {
                return resolvedPermissions.metadata(key).orElse(resolvedPermissions.primaryGroup());
              }
              return resolvedPermissions.metadata(key).orElse(defaultValue);
            })
        .orElse(defaultValue);
  }
}
