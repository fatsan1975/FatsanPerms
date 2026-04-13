package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.config.PluginSettings;
import com.fatsan1975.fatsanperms.platform.SchedulerFacade;
import com.fatsan1975.fatsanperms.platform.TaskHandle;
import java.time.Duration;

public final class ExpirationManager {
  private final SchedulerFacade scheduler;
  private final UserManager userManager;
  private final GroupManager groupManager;
  private TaskHandle cleanupTask = TaskHandle.NO_OP;

  public ExpirationManager(
      final SchedulerFacade scheduler,
      final UserManager userManager,
      final GroupManager groupManager) {
    this.scheduler = scheduler;
    this.userManager = userManager;
    this.groupManager = groupManager;
  }

  public void start(final PluginSettings settings) {
    stop();
    final Duration period = Duration.ofSeconds(settings.expirationCleanupSeconds());
    cleanupTask = scheduler.runAsyncRepeating(period, period, this::runCleanup);
  }

  public void stop() {
    cleanupTask.cancel();
    cleanupTask = TaskHandle.NO_OP;
  }

  private void runCleanup() {
    userManager.pruneExpiredEntries();
    groupManager.pruneExpiredPermissions();
  }
}
