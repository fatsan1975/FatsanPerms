package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.storage.LoadedData;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class PermissionRepository {
  private final ReadWriteLock lock = new ReentrantReadWriteLock();
  private final Map<String, GroupRecord> groups = new LinkedHashMap<>();
  private final Map<UUID, UserRecord> users = new LinkedHashMap<>();
  private final Map<String, UUID> userNameIndex = new LinkedHashMap<>();

  public void load(final LoadedData loadedData) {
    lock.writeLock().lock();
    try {
      groups.clear();
      users.clear();
      userNameIndex.clear();
      groups.putAll(loadedData.groups());
      users.putAll(loadedData.users());
      rebuildUserIndex();
    } finally {
      lock.writeLock().unlock();
    }
  }

  public Optional<GroupRecord> group(final String groupName) {
    lock.readLock().lock();
    try {
      return Optional.ofNullable(groups.get(PermissionNodes.normalizeNode(groupName)));
    } finally {
      lock.readLock().unlock();
    }
  }

  public Optional<UserRecord> user(final UUID uuid) {
    lock.readLock().lock();
    try {
      return Optional.ofNullable(users.get(uuid));
    } finally {
      lock.readLock().unlock();
    }
  }

  public Optional<UserRecord> userByName(final String playerName) {
    final String normalizedName = normalizePlayerName(playerName);
    lock.readLock().lock();
    try {
      final UUID uuid = userNameIndex.get(normalizedName);
      return uuid == null ? Optional.empty() : Optional.ofNullable(users.get(uuid));
    } finally {
      lock.readLock().unlock();
    }
  }

  public GroupRecord saveGroup(final GroupRecord groupRecord) {
    lock.writeLock().lock();
    try {
      groups.put(groupRecord.name(), groupRecord);
      return groupRecord;
    } finally {
      lock.writeLock().unlock();
    }
  }

  public Optional<GroupRecord> removeGroup(final String groupName) {
    lock.writeLock().lock();
    try {
      return Optional.ofNullable(groups.remove(PermissionNodes.normalizeNode(groupName)));
    } finally {
      lock.writeLock().unlock();
    }
  }

  public UserRecord saveUser(final UserRecord userRecord) {
    lock.writeLock().lock();
    try {
      users.put(userRecord.uuid(), userRecord);
      rebuildUserIndex();
      return userRecord;
    } finally {
      lock.writeLock().unlock();
    }
  }

  public List<GroupRecord> allGroups() {
    lock.readLock().lock();
    try {
      return List.copyOf(groups.values());
    } finally {
      lock.readLock().unlock();
    }
  }

  public List<UserRecord> allUsers() {
    lock.readLock().lock();
    try {
      return List.copyOf(users.values());
    } finally {
      lock.readLock().unlock();
    }
  }

  public Set<String> groupNames() {
    lock.readLock().lock();
    try {
      return Set.copyOf(groups.keySet());
    } finally {
      lock.readLock().unlock();
    }
  }

  private void rebuildUserIndex() {
    userNameIndex.clear();
    for (final UserRecord userRecord : users.values()) {
      if (userRecord.lastKnownName() != null) {
        userNameIndex.put(userRecord.lastKnownName().toLowerCase(Locale.ROOT), userRecord.uuid());
      }
    }
  }

  private String normalizePlayerName(final String playerName) {
    return playerName == null ? "" : playerName.trim().toLowerCase(Locale.ROOT);
  }
}
