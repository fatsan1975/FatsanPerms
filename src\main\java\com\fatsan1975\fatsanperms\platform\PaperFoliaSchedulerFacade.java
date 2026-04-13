package com.fatsan1975.fatsanperms.platform;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class PaperFoliaSchedulerFacade implements SchedulerFacade {
  private final Plugin plugin;
  private final Server server;
  private final PlatformType platformType;

  public PaperFoliaSchedulerFacade(final Plugin plugin) {
    this.plugin = plugin;
    this.server = plugin.getServer();
    this.platformType = detectPlatform();
  }

  @Override
  public PlatformType platformType() {
    return platformType;
  }

  @Override
  public TaskHandle runAsync(final Runnable task) {
    final ScheduledTask scheduledTask = server.getAsyncScheduler().runNow(plugin, ignored -> task.run());
    return () -> scheduledTask.cancel();
  }

  @Override
  public TaskHandle runAsyncLater(final Duration delay, final Runnable task) {
    final ScheduledTask scheduledTask =
        server
            .getAsyncScheduler()
            .runDelayed(
                plugin, ignored -> task.run(), Math.max(1L, delay.toMillis()), TimeUnit.MILLISECONDS);
    return () -> scheduledTask.cancel();
  }

  @Override
  public TaskHandle runAsyncRepeating(
      final Duration initialDelay, final Duration period, final Runnable task) {
    final ScheduledTask scheduledTask =
        server
            .getAsyncScheduler()
            .runAtFixedRate(
                plugin,
                ignored -> task.run(),
                Math.max(1L, initialDelay.toMillis()),
                Math.max(1L, period.toMillis()),
                TimeUnit.MILLISECONDS);
    return () -> scheduledTask.cancel();
  }

  @Override
  public TaskHandle runGlobal(final Runnable task) {
    final ScheduledTask scheduledTask = server.getGlobalRegionScheduler().run(plugin, ignored -> task.run());
    return () -> scheduledTask.cancel();
  }

  @Override
  public TaskHandle runGlobalLater(final long delayTicks, final Runnable task) {
    final ScheduledTask scheduledTask =
        server
            .getGlobalRegionScheduler()
            .runDelayed(plugin, ignored -> task.run(), Math.max(1L, delayTicks));
    return () -> scheduledTask.cancel();
  }

  @Override
  public TaskHandle runGlobalRepeating(
      final long initialDelayTicks, final long periodTicks, final Runnable task) {
    final ScheduledTask scheduledTask =
        server
            .getGlobalRegionScheduler()
            .runAtFixedRate(
                plugin,
                ignored -> task.run(),
                Math.max(1L, initialDelayTicks),
                Math.max(1L, periodTicks));
    return () -> scheduledTask.cancel();
  }

  @Override
  public boolean runForPlayer(final Player player, final Runnable task) {
    return player.getScheduler().execute(plugin, task, null, 1L);
  }

  @Override
  public boolean runForPlayerLater(
      final Player player, final long delayTicks, final Runnable task, final Runnable retiredTask) {
    return player.getScheduler().runDelayed(plugin, ignored -> task.run(), retiredTask, delayTicks) != null;
  }

  private PlatformType detectPlatform() {
    try {
      Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
      return PlatformType.FOLIA;
    } catch (final ClassNotFoundException ignored) {
      return PlatformType.PAPER;
    }
  }
}
