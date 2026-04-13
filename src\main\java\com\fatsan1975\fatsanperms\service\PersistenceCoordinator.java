package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.config.PluginSettings;
import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.platform.SchedulerFacade;
import com.fatsan1975.fatsanperms.platform.TaskHandle;
import com.fatsan1975.fatsanperms.storage.YamlDataStore;
import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class PersistenceCoordinator {
  private final SchedulerFacade scheduler;
  private final YamlDataStore dataStore;
  private final Logger logger;
  private final Object flushLock = new Object();
  private final Map<String, GroupRecord> dirtyGroups = new ConcurrentHashMap<>();
  private final Map<UUID, UserRecord> dirtyUsers = new ConcurrentHashMap<>();
  private final Set<String> deletedGroups = ConcurrentHashMap.newKeySet();
  private volatile PluginSettings settings;
  private volatile TaskHandle scheduledFlush = TaskHandle.NO_OP;
  private volatile boolean flushScheduled;

  public PersistenceCoordinator(
      final SchedulerFacade scheduler,
      final YamlDataStore dataStore,
      final PluginSettings settings,
      final Logger logger) {
    this.scheduler = scheduler;
    this.dataStore = dataStore;
    this.settings = settings;
    this.logger = logger;
  }

  public void updateSettings(final PluginSettings settings) {
    this.settings = settings;
  }

  public void markGroupDirty(final GroupRecord groupRecord) {
    dirtyGroups.put(groupRecord.name(), groupRecord);
    deletedGroups.remove(groupRecord.name());
    scheduleFlush();
  }

  public void markGroupDeleted(final String groupName) {
    dirtyGroups.remove(groupName);
    deletedGroups.add(groupName);
    scheduleFlush();
  }

  public void markUserDirty(final UserRecord userRecord) {
    dirtyUsers.put(userRecord.uuid(), userRecord);
    scheduleFlush();
  }

  public void flushSync() {
    synchronized (flushLock) {
      scheduledFlush.cancel();
      flushScheduled = false;
      flushPending();
    }
  }

  private void scheduleFlush() {
    synchronized (flushLock) {
      if (flushScheduled) {
        return;
      }
      flushScheduled = true;
      scheduledFlush =
          scheduler.runAsyncLater(Duration.ofMillis(settings.saveDebounceMillis()), this::flushAsync);
    }
  }

  private void flushAsync() {
    synchronized (flushLock) {
      flushScheduled = false;
      flushPending();
    }
  }

  private void flushPending() {
    final Map<String, GroupRecord> groupsToSave = new LinkedHashMap<>(dirtyGroups);
    final Map<UUID, UserRecord> usersToSave = new LinkedHashMap<>(dirtyUsers);
    final Set<String> groupsToDelete = new LinkedHashSet<>(deletedGroups);
    dirtyGroups.keySet().removeAll(groupsToSave.keySet());
    dirtyUsers.keySet().removeAll(usersToSave.keySet());
    deletedGroups.removeAll(groupsToDelete);

    for (final String groupName : groupsToDelete) {
      try {
        dataStore.deleteGroup(groupName);
      } catch (final IOException ex) {
        logger.log(Level.SEVERE, "Failed to delete group file for " + groupName, ex);
      }
    }

    for (final GroupRecord groupRecord : groupsToSave.values()) {
      try {
        dataStore.saveGroup(groupRecord);
      } catch (final IOException ex) {
        logger.log(Level.SEVERE, "Failed to save group " + groupRecord.name(), ex);
      }
    }

    for (final UserRecord userRecord : usersToSave.values()) {
      try {
        dataStore.saveUser(userRecord);
      } catch (final IOException ex) {
        logger.log(Level.SEVERE, "Failed to save user " + userRecord.uuid(), ex);
      }
    }

    if (!dirtyGroups.isEmpty() || !dirtyUsers.isEmpty() || !deletedGroups.isEmpty()) {
      scheduleFlush();
    }
  }
}
