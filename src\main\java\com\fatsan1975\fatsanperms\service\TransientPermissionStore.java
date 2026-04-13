package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class TransientPermissionStore {
  private final ConcurrentMap<UUID, Set<PermissionAssignment>> permissions = new ConcurrentHashMap<>();

  public Set<PermissionAssignment> permissionsFor(final UUID uuid) {
    return Set.copyOf(permissions.getOrDefault(uuid, Set.of()));
  }

  public void add(final UUID uuid, final PermissionAssignment permissionAssignment) {
    permissions.compute(
        uuid,
        (ignored, existing) -> {
          final LinkedHashSet<PermissionAssignment> updated =
              existing == null ? new LinkedHashSet<>() : new LinkedHashSet<>(existing);
          updated.removeIf(
              permission ->
                  permission.node().equals(permissionAssignment.node())
                      && Objects.equals(permission.world(), permissionAssignment.world()));
          updated.add(permissionAssignment);
          return Set.copyOf(updated);
        });
  }

  public boolean remove(final UUID uuid, final String node, final String world) {
    final Set<PermissionAssignment> existing = permissions.get(uuid);
    if (existing == null) {
      return false;
    }

    final LinkedHashSet<PermissionAssignment> updated = new LinkedHashSet<>(existing);
    final boolean removed =
        updated.removeIf(
            permission -> permission.node().equals(node) && Objects.equals(permission.world(), world));

    if (!removed) {
      return false;
    }

    if (updated.isEmpty()) {
      permissions.remove(uuid);
    } else {
      permissions.put(uuid, Set.copyOf(updated));
    }
    return true;
  }

  public void clear(final UUID uuid) {
    permissions.remove(uuid);
  }

  public void clearAll() {
    permissions.clear();
  }
}
