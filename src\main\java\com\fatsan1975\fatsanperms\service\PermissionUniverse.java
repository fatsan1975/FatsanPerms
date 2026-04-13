package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.plugin.PluginManager;

public final class PermissionUniverse {
  private final PluginManager pluginManager;
  private final AtomicReference<Set<String>> knownPermissions = new AtomicReference<>(Set.of());

  public PermissionUniverse(final PluginManager pluginManager) {
    this.pluginManager = pluginManager;
  }

  public void refresh() {
    final TreeSet<String> permissions = new TreeSet<>();
    pluginManager.getPermissions().forEach(permission -> permissions.add(PermissionNodes.normalizeNode(permission.getName())));
    knownPermissions.set(Set.copyOf(permissions));
  }

  public Set<String> snapshot() {
    return knownPermissions.get();
  }
}
