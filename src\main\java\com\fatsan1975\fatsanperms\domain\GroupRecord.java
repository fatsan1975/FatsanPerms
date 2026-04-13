package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

public record GroupRecord(
    String name,
    int weight,
    Set<String> parents,
    Set<PermissionAssignment> permissions,
    Set<MetadataAssignment> metadata) {
  public GroupRecord {
    name = PermissionNodes.normalizeNode(Objects.requireNonNull(name, "name"));
    parents = immutableNormalizedSet(parents);
    permissions = immutableAssignmentSet(permissions);
    metadata = immutableMetadataSet(metadata);
  }

  public static GroupRecord create(final String name) {
    return new GroupRecord(name, 0, Set.of(), Set.of(), Set.of());
  }

  private static Set<String> immutableNormalizedSet(final Set<String> values) {
    final LinkedHashSet<String> normalized = new LinkedHashSet<>();
    if (values != null) {
      for (final String value : values) {
        final String normalizedValue = PermissionNodes.normalizeNode(value);
        if (!normalizedValue.isBlank()) {
          normalized.add(normalizedValue);
        }
      }
    }
    return Collections.unmodifiableSet(normalized);
  }

  private static Set<PermissionAssignment> immutableAssignmentSet(final Set<PermissionAssignment> values) {
    return values == null
        ? Set.of()
        : Collections.unmodifiableSet(new LinkedHashSet<>(values));
  }

  private static Set<MetadataAssignment> immutableMetadataSet(final Set<MetadataAssignment> values) {
    return values == null
        ? Set.of()
        : Collections.unmodifiableSet(new LinkedHashSet<>(values));
  }
}
