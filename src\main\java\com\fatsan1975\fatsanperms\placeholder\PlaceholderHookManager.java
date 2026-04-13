package com.fatsan1975.fatsanperms.placeholder;

import com.fatsan1975.fatsanperms.FatsanPermsPlugin;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.logging.Level;
import org.bukkit.Server;

public final class PlaceholderHookManager {
  private static final String PLACEHOLDER_PLUGIN_NAME = "PlaceholderAPI";
  private static final String EXPANSION_CLASS =
      "com.fatsan1975.fatsanperms.placeholder.FatsanPermsPlaceholderExpansion";

  private final FatsanPermsPlugin plugin;
  private final Server server;
  private Object expansionInstance;

  public PlaceholderHookManager(final FatsanPermsPlugin plugin) {
    this.plugin = plugin;
    this.server = plugin.getServer();
  }

  public boolean registerIfAvailable() {
    if (expansionInstance != null || server.getPluginManager().getPlugin(PLACEHOLDER_PLUGIN_NAME) == null) {
      return expansionInstance != null;
    }

    try {
      final Class<?> expansionClass = Class.forName(EXPANSION_CLASS);
      final Constructor<?> constructor = expansionClass.getConstructor(FatsanPermsPlugin.class);
      final Object expansion = constructor.newInstance(plugin);
      final Method registerMethod = expansionClass.getMethod("register");
      final boolean registered = Boolean.TRUE.equals(registerMethod.invoke(expansion));
      if (!registered) {
        return false;
      }
      expansionInstance = expansion;
      return true;
    } catch (final ReflectiveOperationException ex) {
      plugin.getLogger().log(Level.SEVERE, "Failed to register PlaceholderAPI expansion", ex);
      expansionInstance = null;
      return false;
    }
  }

  public void unregister() {
    if (expansionInstance == null) {
      return;
    }
    try {
      final Method unregisterMethod = expansionInstance.getClass().getMethod("unregister");
      unregisterMethod.invoke(expansionInstance);
    } catch (final ReflectiveOperationException ex) {
      plugin.getLogger().log(Level.WARNING, "Failed to unregister PlaceholderAPI expansion cleanly", ex);
    } finally {
      expansionInstance = null;
    }
  }

  public boolean isRegistered() {
    return expansionInstance != null;
  }
}
