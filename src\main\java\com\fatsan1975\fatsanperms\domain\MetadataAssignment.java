package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.Objects;

public record MetadataAssignment(String key, String value, String world, Instant expiresAt) {
  public MetadataAssignment {
    key = MetadataKeys.normalizeKey(Objects.requireNonNull(key, "key"));
    value = Objects.requireNonNullElse(value, "");
    world = PermissionNodes.normalizeWorld(world);
  }

  public boolean isExpired(final Instant now) {
    return expiresAt != null && !expiresAt.isAfter(now);
  }

  public boolean appliesToWorld(final String queryWorld) {
    return world == null || world.equals(PermissionNodes.normalizeWorld(queryWorld));
  }

  public boolean isWorldSpecific() {
    return world != null;
  }
}
