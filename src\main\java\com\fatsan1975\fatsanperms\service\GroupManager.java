package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.GroupMembership;
import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.MetadataAssignment;
import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Supplier;

public final class GroupManager {
  private final PermissionRepository repository;
  private final PersistenceCoordinator persistenceCoordinator;
  private final ResolutionCacheManager cacheManager;
  private final PlayerAttachmentManager attachmentManager;
  private final PermissionResolver permissionResolver;
  private final Supplier<String> defaultGroupSupplier;

  public GroupManager(
      final PermissionRepository repository,
      final PersistenceCoordinator persistenceCoordinator,
      final ResolutionCacheManager cacheManager,
      final PlayerAttachmentManager attachmentManager,
      final PermissionResolver permissionResolver,
      final Supplier<String> defaultGroupSupplier) {
    this.repository = repository;
    this.persistenceCoordinator = persistenceCoordinator;
    this.cacheManager = cacheManager;
    this.attachmentManager = attachmentManager;
    this.permissionResolver = permissionResolver;
    this.defaultGroupSupplier = defaultGroupSupplier;
  }

  public boolean ensureGroupExists(final String groupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    if (repository.group(normalizedGroup).isPresent()) {
      return false;
    }
    final GroupRecord groupRecord = GroupRecord.create(normalizedGroup);
    repository.saveGroup(groupRecord);
    persistenceCoordinator.markGroupDirty(groupRecord);
    return true;
  }

  public boolean createGroup(final String groupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    if (normalizedGroup.isBlank() || repository.group(normalizedGroup).isPresent()) {
      return false;
    }
    final GroupRecord groupRecord = GroupRecord.create(normalizedGroup);
    repository.saveGroup(groupRecord);
    persistenceCoordinator.markGroupDirty(groupRecord);
    return true;
  }

  public boolean deleteGroup(final String groupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    if (normalizedGroup.equals(defaultGroupSupplier.get())) {
      return false;
    }
    if (repository.group(normalizedGroup).isEmpty()) {
      return false;
    }

    final Set<UUID> affectedUsers = new LinkedHashSet<>(permissionResolver.usersAffectedByGroup(normalizedGroup));
    for (final GroupRecord groupRecord : repository.allGroups()) {
      if (groupRecord.parents().contains(normalizedGroup)) {
        affectedUsers.addAll(permissionResolver.usersAffectedByGroup(groupRecord.name()));
      }
    }

    repository.removeGroup(normalizedGroup);
    persistenceCoordinator.markGroupDeleted(normalizedGroup);

    for (final GroupRecord groupRecord : repository.allGroups()) {
      if (!groupRecord.parents().contains(normalizedGroup)) {
        continue;
      }
      final LinkedHashSet<String> parents = new LinkedHashSet<>(groupRecord.parents());
      parents.remove(normalizedGroup);
      saveGroup(
          new GroupRecord(
              groupRecord.name(),
              groupRecord.weight(),
              parents,
              groupRecord.permissions(),
              groupRecord.metadata()),
          false);
    }

    for (final UserRecord userRecord : repository.allUsers()) {
      final LinkedHashSet<GroupMembership> groups = new LinkedHashSet<>(userRecord.groups());
      final boolean membershipRemoved = groups.removeIf(membership -> membership.groupName().equals(normalizedGroup));
      final boolean primaryRemoved = normalizedGroup.equals(userRecord.primaryGroup());
      if (!membershipRemoved && !primaryRemoved) {
        continue;
      }
      final UserRecord updated =
          new UserRecord(
              userRecord.uuid(),
              userRecord.lastKnownName(),
              primaryRemoved ? defaultGroupSupplier.get() : userRecord.primaryGroup(),
              groups,
              userRecord.permissions(),
              userRecord.metadata());
      repository.saveUser(updated);
      persistenceCoordinator.markUserDirty(updated);
      affectedUsers.add(updated.uuid());
    }

    cacheManager.invalidateUsers(affectedUsers);
    attachmentManager.refreshPlayers(affectedUsers);
    return true;
  }

  public GroupRecord setWeight(final String groupName, final int weight) {
    final GroupRecord current = repository.group(groupName).orElseThrow();
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    return saveGroup(
        new GroupRecord(current.name(), weight, current.parents(), current.permissions(), current.metadata()),
        affectedUsers);
  }

  public GroupRecord setPermission(
      final String groupName,
      final String node,
      final boolean value,
      final String world,
      final Instant expiresAt) {
    final GroupRecord current = repository.group(groupName).orElseThrow();
    final String normalizedNode = PermissionNodes.normalizeNode(node);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>(current.permissions());
    permissions.removeIf(
        permission ->
            permission.node().equals(normalizedNode) && Objects.equals(permission.world(), normalizedWorld));
    permissions.add(new PermissionAssignment(normalizedNode, value, normalizedWorld, expiresAt));
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    return saveGroup(
        new GroupRecord(current.name(), current.weight(), current.parents(), permissions, current.metadata()),
        affectedUsers);
  }

  public boolean unsetPermission(final String groupName, final String node, final String world) {
    final GroupRecord current = repository.group(groupName).orElseThrow();
    final String normalizedNode = PermissionNodes.normalizeNode(node);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>(current.permissions());
    final boolean removed =
        permissions.removeIf(
            permission ->
                permission.node().equals(normalizedNode) && Objects.equals(permission.world(), normalizedWorld));
    if (!removed) {
      return false;
    }
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    saveGroup(
        new GroupRecord(current.name(), current.weight(), current.parents(), permissions, current.metadata()),
        affectedUsers);
    return true;
  }

  public GroupRecord setMetadata(
      final String groupName,
      final String key,
      final String value,
      final String world,
      final Instant expiresAt) {
    final GroupRecord current = repository.group(groupName).orElseThrow();
    final String normalizedKey = MetadataKeys.normalizeKey(key);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>(current.metadata());
    metadata.removeIf(
        assignment ->
            assignment.key().equals(normalizedKey) && Objects.equals(assignment.world(), normalizedWorld));
    metadata.add(new MetadataAssignment(normalizedKey, value, normalizedWorld, expiresAt));
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    return saveGroup(
        new GroupRecord(current.name(), current.weight(), current.parents(), current.permissions(), metadata),
        affectedUsers);
  }

  public boolean unsetMetadata(final String groupName, final String key, final String world) {
    final GroupRecord current = repository.group(groupName).orElseThrow();
    final String normalizedKey = MetadataKeys.normalizeKey(key);
    final String normalizedWorld = PermissionNodes.normalizeWorld(world);
    final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>(current.metadata());
    final boolean removed =
        metadata.removeIf(
            assignment ->
                assignment.key().equals(normalizedKey) && Objects.equals(assignment.world(), normalizedWorld));
    if (!removed) {
      return false;
    }
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    saveGroup(
        new GroupRecord(current.name(), current.weight(), current.parents(), current.permissions(), metadata),
        affectedUsers);
    return true;
  }

  public boolean addParent(final String groupName, final String parentGroupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    final String normalizedParent = PermissionNodes.normalizeNode(parentGroupName);
    if (permissionResolver.wouldCreateCycle(normalizedGroup, normalizedParent)) {
      return false;
    }
    final GroupRecord current = repository.group(normalizedGroup).orElseThrow();
    final LinkedHashSet<String> parents = new LinkedHashSet<>(current.parents());
    if (!parents.add(normalizedParent)) {
      return true;
    }
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    saveGroup(
        new GroupRecord(current.name(), current.weight(), parents, current.permissions(), current.metadata()),
        affectedUsers);
    return true;
  }

  public boolean removeParent(final String groupName, final String parentGroupName) {
    final GroupRecord current = repository.group(groupName).orElseThrow();
    final LinkedHashSet<String> parents = new LinkedHashSet<>(current.parents());
    final boolean removed = parents.remove(PermissionNodes.normalizeNode(parentGroupName));
    if (!removed) {
      return false;
    }
    final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(current.name());
    saveGroup(
        new GroupRecord(current.name(), current.weight(), parents, current.permissions(), current.metadata()),
        affectedUsers);
    return true;
  }

  public void pruneExpiredPermissions() {
    final Instant now = Instant.now();
    for (final GroupRecord groupRecord : repository.allGroups()) {
      final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>();
      final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>();
      for (final PermissionAssignment permissionAssignment : groupRecord.permissions()) {
        if (!permissionAssignment.isExpired(now)) {
          permissions.add(permissionAssignment);
        }
      }
      for (final MetadataAssignment metadataAssignment : groupRecord.metadata()) {
        if (!metadataAssignment.isExpired(now)) {
          metadata.add(metadataAssignment);
        }
      }
      if (permissions.size() != groupRecord.permissions().size()
          || metadata.size() != groupRecord.metadata().size()) {
        final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(groupRecord.name());
        saveGroup(
            new GroupRecord(groupRecord.name(), groupRecord.weight(), groupRecord.parents(), permissions, metadata),
            affectedUsers);
      }
    }
  }

  public List<String> groupNames() {
    return repository.groupNames().stream().sorted().toList();
  }

  public Set<String> tabCompleteGroupNames() {
    return new TreeSet<>(repository.groupNames());
  }

  public GroupRecord group(final String groupName) {
    return repository.group(groupName).orElse(null);
  }

  private GroupRecord saveGroup(final GroupRecord groupRecord, final Set<UUID> affectedUsers) {
    repository.saveGroup(groupRecord);
    persistenceCoordinator.markGroupDirty(groupRecord);
    cacheManager.invalidateUsers(affectedUsers);
    attachmentManager.refreshPlayers(affectedUsers);
    return groupRecord;
  }

  private GroupRecord saveGroup(final GroupRecord groupRecord, final boolean refreshUsers) {
    repository.saveGroup(groupRecord);
    persistenceCoordinator.markGroupDirty(groupRecord);
    if (refreshUsers) {
      final Set<UUID> affectedUsers = permissionResolver.usersAffectedByGroup(groupRecord.name());
      cacheManager.invalidateUsers(affectedUsers);
      attachmentManager.refreshPlayers(affectedUsers);
    }
    return groupRecord;
  }
}
