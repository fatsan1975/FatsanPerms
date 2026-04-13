package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.ResolvedPermissions;
import com.fatsan1975.fatsanperms.platform.SchedulerFacade;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.Plugin;

public final class PlayerAttachmentManager {
  private final Plugin plugin;
  private final Server server;
  private final SchedulerFacade scheduler;
  private final PermissionResolver permissionResolver;
  private final PermissionUniverse permissionUniverse;
  private final Map<UUID, PermissionAttachment> attachments = new ConcurrentHashMap<>();

  public PlayerAttachmentManager(
      final Plugin plugin,
      final SchedulerFacade scheduler,
      final PermissionResolver permissionResolver,
      final PermissionUniverse permissionUniverse) {
    this.plugin = plugin;
    this.server = plugin.getServer();
    this.scheduler = scheduler;
    this.permissionResolver = permissionResolver;
    this.permissionUniverse = permissionUniverse;
  }

  public void refreshPlayer(final Player player) {
    scheduler.runForPlayer(player, () -> applyToPlayer(player));
  }

  public void refreshPlayer(final UUID uuid) {
    scheduler.runGlobal(
        () -> {
          final Player player = server.getPlayer(uuid);
          if (player != null) {
            refreshPlayer(player);
          }
        });
  }

  public void refreshPlayers(final Collection<UUID> userIds) {
    if (userIds.isEmpty()) {
      return;
    }
    final Set<UUID> uniqueUserIds = new LinkedHashSet<>(userIds);
    scheduler.runGlobal(
        () -> {
          for (final UUID userId : uniqueUserIds) {
            final Player player = server.getPlayer(userId);
            if (player != null) {
              refreshPlayer(player);
            }
          }
        });
  }

  public void refreshAllOnline() {
    scheduler.runGlobal(() -> server.getOnlinePlayers().forEach(this::refreshPlayer));
  }

  public void removeAttachment(final Player player) {
    removeAttachmentDirect(player);
  }

  public void removeAllAttachmentsOnDisable() {
    if (server.isPrimaryThread()) {
      for (final Player player : server.getOnlinePlayers()) {
        removeAttachmentDirect(player);
      }
      return;
    }

    attachments.clear();
  }

  private void removeAttachmentDirect(final Player player) {
    final PermissionAttachment attachment = attachments.remove(player.getUniqueId());
    if (attachment != null) {
      player.removeAttachment(attachment);
      player.recalculatePermissions();
    }
  }

  public void removeAllAttachments() {
    scheduler.runGlobal(
        () -> {
          for (final Player player : server.getOnlinePlayers()) {
            removeAttachment(player);
          }
        });
  }

  private void applyToPlayer(final Player player) {
    final PermissionAttachment attachment =
        attachments.computeIfAbsent(player.getUniqueId(), ignored -> player.addAttachment(plugin));
    final ResolvedPermissions resolvedPermissions =
        permissionResolver.resolveUser(player.getUniqueId(), player.getWorld().getName());
    final Map<String, Boolean> appliedPermissions =
        resolvedPermissions.buildAttachmentPermissions(permissionUniverse.snapshot());
    final Set<String> currentPermissions = Set.copyOf(attachment.getPermissions().keySet());

    for (final String permission : currentPermissions) {
      if (!appliedPermissions.containsKey(permission)) {
        attachment.unsetPermission(permission);
      }
    }

    for (final Map.Entry<String, Boolean> entry : appliedPermissions.entrySet()) {
      attachment.setPermission(entry.getKey(), entry.getValue());
    }

    player.recalculatePermissions();
  }
}
