package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.Objects;

public record PermissionAssignment(String node, boolean value, String world, Instant expiresAt) {
  public PermissionAssignment {
    node = PermissionNodes.normalizeNode(Objects.requireNonNull(node, "node"));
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

  public boolean isWildcard() {
    return PermissionNodes.isWildcardNode(node);
  }

  public boolean isExact() {
    return PermissionNodes.isExactNode(node);
  }
}
