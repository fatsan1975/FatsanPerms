package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record UserRecord(
    UUID uuid,
    String lastKnownName,
    String primaryGroup,
    Set<GroupMembership> groups,
    Set<PermissionAssignment> permissions,
    Set<MetadataAssignment> metadata) {
  public UserRecord {
    uuid = Objects.requireNonNull(uuid, "uuid");
    lastKnownName = normalizeName(lastKnownName);
    primaryGroup = PermissionNodes.normalizeNode(primaryGroup);
    groups = groups == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(groups));
    permissions = permissions == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(permissions));
    metadata = metadata == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(metadata));
  }

  public static UserRecord create(final UUID uuid, final String lastKnownName) {
    return new UserRecord(uuid, lastKnownName, null, Set.of(), Set.of(), Set.of());
  }

  private static String normalizeName(final String rawName) {
    if (rawName == null || rawName.isBlank()) {
      return null;
    }
    return rawName.trim();
  }

  public String normalizedName() {
    return lastKnownName == null ? null : lastKnownName.toLowerCase(Locale.ROOT);
  }
}
