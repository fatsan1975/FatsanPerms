package com.fatsan1975.fatsanperms.platform;

import java.time.Duration;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public interface SchedulerFacade {
  PlatformType platformType();

  TaskHandle runAsync(Runnable task);

  TaskHandle runAsyncLater(Duration delay, Runnable task);

  TaskHandle runAsyncRepeating(Duration initialDelay, Duration period, Runnable task);

  TaskHandle runGlobal(Runnable task);

  TaskHandle runGlobalLater(long delayTicks, Runnable task);

  TaskHandle runGlobalRepeating(long initialDelayTicks, long periodTicks, Runnable task);

  boolean runForPlayer(Player player, Runnable task);

  boolean runForPlayerLater(Player player, long delayTicks, Runnable task, Runnable retiredTask);

  default void runForSender(final CommandSender sender, final Runnable task) {
    if (sender instanceof Player player) {
      runForPlayer(player, task);
      return;
    }
    runGlobal(task);
  }
}
