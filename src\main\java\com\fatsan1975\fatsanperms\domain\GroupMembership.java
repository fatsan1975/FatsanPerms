package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.Objects;

public record GroupMembership(String groupName, Instant expiresAt) {
  public GroupMembership {
    groupName = PermissionNodes.normalizeNode(Objects.requireNonNull(groupName, "groupName"));
  }

  public boolean isExpired(final Instant now) {
    return expiresAt != null && !expiresAt.isAfter(now);
  }
}
