package com.fatsan1975.fatsanperms.vault;

import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import com.fatsan1975.fatsanperms.service.GroupManager;
import com.fatsan1975.fatsanperms.service.PermissionResolver;
import com.fatsan1975.fatsanperms.service.PlayerAttachmentManager;
import com.fatsan1975.fatsanperms.service.TransientPermissionStore;
import com.fatsan1975.fatsanperms.service.UserManager;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import net.milkbowl.vault.permission.Permission;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

public final class VaultPermissionProvider extends Permission {
  private final Plugin plugin;
  private final UserManager userManager;
  private final GroupManager groupManager;
  private final PermissionResolver permissionResolver;
  private final TransientPermissionStore transientPermissionStore;
  private final PlayerAttachmentManager attachmentManager;

  public VaultPermissionProvider(
      final Plugin plugin,
      final UserManager userManager,
      final GroupManager groupManager,
      final PermissionResolver permissionResolver,
      final TransientPermissionStore transientPermissionStore,
      final PlayerAttachmentManager attachmentManager) {
    this.plugin = plugin;
    this.userManager = userManager;
    this.groupManager = groupManager;
    this.permissionResolver = permissionResolver;
    this.transientPermissionStore = transientPermissionStore;
    this.attachmentManager = attachmentManager;
    super.plugin = plugin;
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
  public boolean hasSuperPermsCompat() {
    return true;
  }

  @Override
  public boolean playerHas(final String world, final String player, final String permission) {
    return userManager
        .resolveTarget(player)
        .flatMap(target -> permissionResolver.userHas(target.uuid(), world, permission))
        .orElse(false);
  }

  @Override
  public boolean playerAdd(final String world, final String player, final String permission) {
    return userManager
        .resolveTarget(player)
        .map(target -> userManager.setPermission(target.uuid(), target.displayName(), permission, true, world, null))
        .isPresent();
  }

  @Override
  public boolean playerRemove(final String world, final String player, final String permission) {
    return userManager
        .resolveTarget(player)
        .map(target -> userManager.unsetPermission(target.uuid(), target.displayName(), permission, world))
        .orElse(false);
  }

  @Override
  public boolean groupHas(final String world, final String group, final String permission) {
    return groupManager.group(group) != null && permissionResolver.groupHas(group, world, permission);
  }

  @Override
  public boolean groupAdd(final String world, final String group, final String permission) {
    if (groupManager.group(group) == null) {
      return false;
    }
    groupManager.setPermission(group, permission, true, world, null);
    return true;
  }

  @Override
  public boolean groupRemove(final String world, final String group, final String permission) {
    return groupManager.group(group) != null && groupManager.unsetPermission(group, permission, world);
  }

  @Override
  public boolean playerInGroup(final String world, final String player, final String group) {
    return userManager
        .resolveTarget(player)
        .map(target -> permissionResolver.resolveUser(target.uuid(), world).effectiveGroups().contains(PermissionNodes.normalizeNode(group)))
        .orElse(false);
  }

  @Override
  public boolean playerAddGroup(final String world, final String player, final String group) {
    if (groupManager.group(group) == null) {
      return false;
    }
    return userManager
        .resolveTarget(player)
        .map(target -> userManager.addGroup(target.uuid(), target.displayName(), group, null))
        .isPresent();
  }

  @Override
  public boolean playerRemoveGroup(final String world, final String player, final String group) {
    return userManager
        .resolveTarget(player)
        .map(target -> userManager.removeGroup(target.uuid(), target.displayName(), group))
        .orElse(false);
  }

  @Override
  public String[] getPlayerGroups(final String world, final String player) {
    return userManager
        .resolveTarget(player)
        .map(target -> permissionResolver.resolveUser(target.uuid(), world).effectiveGroups().toArray(String[]::new))
        .orElseGet(() -> new String[0]);
  }

  @Override
  public String getPrimaryGroup(final String world, final String player) {
    return userManager
        .resolveTarget(player)
        .map(target -> permissionResolver.resolveUser(target.uuid(), world).primaryGroup())
        .orElse("");
  }

  @Override
  public String[] getGroups() {
    return groupManager.groupNames().toArray(String[]::new);
  }

  @Override
  public boolean hasGroupSupport() {
    return true;
  }

  @Override
  public boolean playerAddTransient(final OfflinePlayer player, final String permission) {
    transientPermissionStore.add(player.getUniqueId(), new PermissionAssignment(permission, true, null, null));
    attachmentManager.refreshPlayer(player.getUniqueId());
    return true;
  }

  @Override
  public boolean playerAddTransient(final String worldName, final OfflinePlayer player, final String permission) {
    transientPermissionStore.add(player.getUniqueId(), new PermissionAssignment(permission, true, worldName, null));
    attachmentManager.refreshPlayer(player.getUniqueId());
    return true;
  }

  @Override
  public boolean playerRemoveTransient(final OfflinePlayer player, final String permission) {
    final boolean removed =
        transientPermissionStore.remove(player.getUniqueId(), PermissionNodes.normalizeNode(permission), null);
    if (removed) {
      attachmentManager.refreshPlayer(player.getUniqueId());
    }
    return removed;
  }

  @Override
  public boolean playerRemoveTransient(final String worldName, final OfflinePlayer player, final String permission) {
    final boolean removed =
        transientPermissionStore.remove(
        player.getUniqueId(), PermissionNodes.normalizeNode(permission), PermissionNodes.normalizeWorld(worldName));
    if (removed) {
      attachmentManager.refreshPlayer(player.getUniqueId());
    }
    return removed;
  }
}
