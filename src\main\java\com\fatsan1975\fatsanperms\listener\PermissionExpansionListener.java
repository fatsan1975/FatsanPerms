package com.fatsan1975.fatsanperms.listener;

import com.fatsan1975.fatsanperms.FatsanPermsPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;

public final class PermissionExpansionListener implements Listener {
  private final FatsanPermsPlugin plugin;

  public PermissionExpansionListener(final FatsanPermsPlugin plugin) {
    this.plugin = plugin;
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPluginEnable(final PluginEnableEvent event) {
    plugin.permissionUniverse().refresh();
    if (event.getPlugin().getName().equalsIgnoreCase("Vault")) {
      plugin.vaultHookManager().registerIfAvailable();
    }
    if (event.getPlugin().getName().equalsIgnoreCase("PlaceholderAPI")) {
      plugin.placeholderHookManager().registerIfAvailable();
    }
    plugin.attachmentManager().refreshAllOnline();
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPluginDisable(final PluginDisableEvent event) {
    if (event.getPlugin() == plugin) {
      return;
    }
    if (event.getPlugin().getName().equalsIgnoreCase("Vault")) {
      plugin.vaultHookManager().unregister();
    }
    if (event.getPlugin().getName().equalsIgnoreCase("PlaceholderAPI")) {
      plugin.placeholderHookManager().unregister();
    }
    plugin.permissionUniverse().refresh();
    plugin.attachmentManager().refreshAllOnline();
  }
}
