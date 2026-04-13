package com.fatsan1975.fatsanperms.listener;

import com.fatsan1975.fatsanperms.FatsanPermsPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class PlayerLifecycleListener implements Listener {
  private final FatsanPermsPlugin plugin;

  public PlayerLifecycleListener(final FatsanPermsPlugin plugin) {
    this.plugin = plugin;
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerJoin(final PlayerJoinEvent event) {
    plugin.userManager().recordSeenPlayer(event.getPlayer());
    plugin.attachmentManager().refreshPlayer(event.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerQuit(final PlayerQuitEvent event) {
    plugin.attachmentManager().removeAttachment(event.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerChangedWorld(final PlayerChangedWorldEvent event) {
    plugin.attachmentManager().refreshPlayer(event.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerRespawn(final PlayerRespawnEvent event) {
    plugin
        .scheduler()
        .runForPlayerLater(event.getPlayer(), 1L, () -> plugin.attachmentManager().refreshPlayer(event.getPlayer()), null);
  }
}
