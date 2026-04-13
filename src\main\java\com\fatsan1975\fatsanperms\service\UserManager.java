package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.GroupMembership;
import com.fatsan1975.fatsanperms.domain.MetadataAssignment;
import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Player;

public final class UserManager {
  private final Server server;
  private final PermissionRepository repository;
  private final PersistenceCoordinator persistenceCoordinator;
  private final ResolutionCacheManager cacheManager;
  private final PlayerAttachmentManager attachmentManager;
  private final Supplier<String> defaultGroupSupplier;

  public UserManager(
      final Server server,
      final PermissionRepository repository,
      final PersistenceCoordinator persistenceCoordinator,
      final ResolutionCacheManager cacheManager,
      final PlayerAttachmentManager attachmentManager,
      final Supplier<String> defaultGroupSupplier) {
    this.server = server;
    this.repository = repository;
    this.persistenceCoordinator = persistenceCoordinator;
    this.cacheManager = cacheManager;
    this.attachmentManager = attachmentManager;
    this.defaultGroupSupplier = defaultGroupSupplier;
  }

  public Optional<UserTarget> resolveTarget(final String rawName) {
    final String name = rawName == null ? "" : rawName.trim();
    if (name.isBlank()) {
      return Optional.empty();
    }

    final Player onlinePlayer = server.getPlayerExact(name);
    if (onlinePlayer != null) {
      final UserRecord userRecord = ensureUser(onlinePlayer.getUniqueId(), onlinePlayer.getName());
      return Optional.of(new UserTarget(userRecord.uuid(), onlinePlayer.getName(), userRecord));
    }

    final Optional<UserRecord> storedUser = repository.userByName(name);
    if (storedUser.isPresent()) {
      final UserRecord userRecord = storedUser.orElseThrow();
      final String displayName = userRecord.lastKnownName() == null ? name : userRecord.lastKnownName();
      return Optional.of(new UserTarget(userRecord.uuid(), displayName, userRecord));
    }

    for (final OfflinePlayer offlinePlayer : server.getOfflinePlayers()) {
      if (offlinePlayer.getName() != null && offlinePlayer.getName().equalsIgnoreCase(name)) {
        final UserRecord userRecord = ensureUser(offlinePlayer.getUniqueId(), offlinePlayer.getName());
        return Optional.of(new UserTarget(userRecord.uuid(), offlinePlayer.getName(), userRecord));
      }
    }

    return Optional.empty();
  }

  public UserRecord ensureUser(final UUID uuid, final String lastKnownName) {
    final UserRecord current = repository.user(uuid).orElse(UserRecord.create(uuid, lastKnownName));
    if (!Objects.equals(current.lastKnownName(), lastKnownName)) {
      final UserRecord updated =
          new UserRecord(
              uuid,
              lastKnownName,
              current.primaryGroup(),
              current.groups(),
              current.permissions(),
              current.metadata());
      repository.saveUser(updated);
      persistenceCoordinator.markUserDirty(updated);
      cacheManager.invalidateUser(uuid);
      return updated;
    }

    if (repository.user(uuid).isEmpty()) {
      repository.saveUser(current);
      persistenceCoordinator.markUserDirty(current);
    }
    return current;
  }

  public UserRecord setPermission(
      final UUID uuid,
      final String lastKnownName,
      final String node,
      final boolean value,
      final String world,
      final Instant expiresAt) {
    final String normalizedNode = PermissionNodes.normalizeNode(node);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>(current.permissions());
    permissions.removeIf(
        permission ->
            permission.node().equals(normalizedNode) && Objects.equals(permission.world(), normalizedWorld));
    permissions.add(new PermissionAssignment(normalizedNode, value, normalizedWorld, expiresAt));

    final UserRecord updated =
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            current.primaryGroup(),
            current.groups(),
            permissions,
            current.metadata());
    return saveUser(updated, true);
  }

  public boolean unsetPermission(final UUID uuid, final String lastKnownName, final String node, final String world) {
    final String normalizedNode = PermissionNodes.normalizeNode(node);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>(current.permissions());
    final boolean removed =
        permissions.removeIf(
            permission ->
                permission.node().equals(normalizedNode) && Objects.equals(permission.world(), normalizedWorld));
    if (!removed) {
      return false;
    }

    saveUser(
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            current.primaryGroup(),
            current.groups(),
            permissions,
            current.metadata()),
        true);
    return true;
  }

  public UserRecord setMetadata(
      final UUID uuid,
      final String lastKnownName,
      final String key,
      final String value,
      final String world,
      final Instant expiresAt) {
    final String normalizedKey = MetadataKeys.normalizeKey(key);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>(current.metadata());
    metadata.removeIf(
        assignment ->
            assignment.key().equals(normalizedKey) && Objects.equals(assignment.world(), normalizedWorld));
    metadata.add(new MetadataAssignment(normalizedKey, value, normalizedWorld, expiresAt));

    final UserRecord updated =
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            current.primaryGroup(),
            current.groups(),
            current.permissions(),
            metadata);
    return saveUser(updated, true);
  }

  public boolean unsetMetadata(final UUID uuid, final String lastKnownName, final String key, final String world) {
    final String normalizedKey = MetadataKeys.normalizeKey(key);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>(current.metadata());
    final boolean removed =
        metadata.removeIf(
            assignment ->
                assignment.key().equals(normalizedKey) && Objects.equals(assignment.world(), normalizedWorld));
    if (!removed) {
      return false;
    }

    saveUser(
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            current.primaryGroup(),
            current.groups(),
            current.permissions(),
            metadata),
        true);
    return true;
  }

  public UserRecord addGroup(
      final UUID uuid, final String lastKnownName, final String groupName, final Instant expiresAt) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<GroupMembership> groups = new LinkedHashSet<>(current.groups());
    groups.removeIf(membership -> membership.groupName().equals(normalizedGroup));
    groups.add(new GroupMembership(normalizedGroup, expiresAt));

    final UserRecord updated =
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            current.primaryGroup(),
            groups,
            current.permissions(),
            current.metadata());
    return saveUser(updated, true);
  }

  public boolean removeGroup(final UUID uuid, final String lastKnownName, final String groupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<GroupMembership> groups = new LinkedHashSet<>(current.groups());
    final boolean removed = groups.removeIf(membership -> membership.groupName().equals(normalizedGroup));
    if (!removed) {
      return false;
    }

    final String primaryGroup =
        normalizedGroup.equals(current.primaryGroup()) ? defaultGroupSupplier.get() : current.primaryGroup();
    saveUser(
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            primaryGroup,
            groups,
            current.permissions(),
            current.metadata()),
        true);
    return true;
  }

  public UserRecord setPrimaryGroup(final UUID uuid, final String lastKnownName, final String groupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    final UserRecord current = ensureUser(uuid, lastKnownName);
    final LinkedHashSet<GroupMembership> groups = new LinkedHashSet<>(current.groups());

    if (!normalizedGroup.equals(defaultGroupSupplier.get())
        && groups.stream().noneMatch(membership -> membership.groupName().equals(normalizedGroup))) {
      groups.add(new GroupMembership(normalizedGroup, null));
    }

    final UserRecord updated =
        new UserRecord(
            current.uuid(),
            current.lastKnownName(),
            normalizedGroup,
            groups,
            current.permissions(),
            current.metadata());
    return saveUser(updated, true);
  }

  public void recordSeenPlayer(final Player player) {
    ensureUser(player.getUniqueId(), player.getName());
  }

  public void pruneExpiredEntries() {
    final Instant now = Instant.now();
    for (final UserRecord userRecord : repository.allUsers()) {
      final LinkedHashSet<GroupMembership> groups = new LinkedHashSet<>();
      final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>();
      final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>();

      for (final GroupMembership membership : userRecord.groups()) {
        if (!membership.isExpired(now)) {
          groups.add(membership);
        }
      }

      for (final PermissionAssignment permissionAssignment : userRecord.permissions()) {
        if (!permissionAssignment.isExpired(now)) {
          permissions.add(permissionAssignment);
        }
      }

      for (final MetadataAssignment metadataAssignment : userRecord.metadata()) {
        if (!metadataAssignment.isExpired(now)) {
          metadata.add(metadataAssignment);
        }
      }

      if (groups.size() != userRecord.groups().size()
          || permissions.size() != userRecord.permissions().size()
          || metadata.size() != userRecord.metadata().size()) {
        final String primaryGroup =
            userRecord.primaryGroup() != null
                    && groups.stream().noneMatch(membership -> membership.groupName().equals(userRecord.primaryGroup()))
                    && !userRecord.primaryGroup().equals(defaultGroupSupplier.get())
                ? defaultGroupSupplier.get()
                : userRecord.primaryGroup();
        saveUser(
            new UserRecord(
                userRecord.uuid(),
                userRecord.lastKnownName(),
                primaryGroup,
                groups,
                permissions,
                metadata),
            true);
      }
    }
  }

  private UserRecord saveUser(final UserRecord userRecord, final boolean refreshPlayer) {
    repository.saveUser(userRecord);
    persistenceCoordinator.markUserDirty(userRecord);
    cacheManager.invalidateUser(userRecord.uuid());
    if (refreshPlayer) {
      attachmentManager.refreshPlayer(userRecord.uuid());
    }
    return userRecord;
  }

  public String displayName(final UserRecord userRecord) {
    return userRecord.lastKnownName() == null
        ? userRecord.uuid().toString()
        : userRecord.lastKnownName();
  }

  public String normalizedName(final String playerName) {
    return playerName == null ? "" : playerName.trim().toLowerCase(Locale.ROOT);
  }
}
