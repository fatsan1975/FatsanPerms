package com.fatsan1975.fatsanperms.domain;

import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public record ResolvedPermissions(
    UUID userId,
    String world,
    String primaryGroup,
    int primaryGroupWeight,
    Set<String> effectiveGroups,
    Map<String, Boolean> exactPermissions,
    Map<String, ResolvedMetadataValue> metadataValues,
    List<ResolvedRule> rules,
    Instant nextExpiration) {
  public Optional<Boolean> query(final String rawPermission) {
    final String permission = PermissionNodes.normalizeNode(rawPermission);
    if (permission.isBlank()) {
      return Optional.empty();
    }

    final Boolean exact = exactPermissions.get(permission);
    if (exact != null) {
      return Optional.of(exact);
    }

    return resolveRule(permission).map(ResolvedRule::value);
  }

  public Optional<String> metadata(final String rawKey) {
    final ResolvedMetadataValue metadataValue = metadataValues.get(MetadataKeys.normalizeKey(rawKey));
    return metadataValue == null ? Optional.empty() : Optional.of(metadataValue.value());
  }

  public Map<String, Boolean> buildAttachmentPermissions(final Set<String> knownPermissions) {
    final Map<String, Boolean> applied = new LinkedHashMap<>(exactPermissions);
    final TreeSet<String> candidates = new TreeSet<>(knownPermissions);

    for (final ResolvedRule rule : rules) {
      candidates.add(rule.node());
    }

    for (final String permission : candidates) {
      query(permission).ifPresent(value -> applied.put(permission, value));
    }

    return applied;
  }

  public long wildcardRuleCount() {
    return rules.stream().filter(rule -> !rule.isExact()).count();
  }

  private Optional<ResolvedRule> resolveRule(final String permission) {
    final List<ResolvedRule> matching = rules.stream().filter(rule -> rule.matches(permission)).toList();
    if (matching.isEmpty()) {
      return Optional.empty();
    }

    final List<ResolvedRule> scoped =
        matching.stream().anyMatch(ResolvedRule::isWorldSpecific)
            ? matching.stream().filter(ResolvedRule::isWorldSpecific).toList()
            : matching;

    ResolvedRule winner = null;
    for (final ResolvedRule candidate : scoped) {
      if (winner == null || compare(candidate, winner) < 0) {
        winner = candidate;
      }
    }
    return Optional.ofNullable(winner);
  }

  private int compare(final ResolvedRule left, final ResolvedRule right) {
    if (left.isExact() != right.isExact()) {
      return left.isExact() ? -1 : 1;
    }

    final int segmentCompare = Integer.compare(right.literalSegmentCount(), left.literalSegmentCount());
    if (segmentCompare != 0) {
      return segmentCompare;
    }

    final int lengthCompare = Integer.compare(right.literalLength(), left.literalLength());
    if (lengthCompare != 0) {
      return lengthCompare;
    }

    final int sourceCompare = Integer.compare(sourcePriority(left.sourceType()), sourcePriority(right.sourceType()));
    if (sourceCompare != 0) {
      return sourceCompare;
    }

    if (left.sourceType() == PermissionSourceType.GROUP && right.sourceType() == PermissionSourceType.GROUP) {
      final int weightCompare = Integer.compare(right.groupWeight(), left.groupWeight());
      if (weightCompare != 0) {
        return weightCompare;
      }

      final int depthCompare = Integer.compare(left.groupDepth(), right.groupDepth());
      if (depthCompare != 0) {
        return depthCompare;
      }
    }

    if (left.value() != right.value()) {
      return left.value() ? 1 : -1;
    }

    final int sourceNameCompare = left.sourceName().compareTo(right.sourceName());
    if (sourceNameCompare != 0) {
      return sourceNameCompare;
    }

    return left.node().compareTo(right.node());
  }

  private int sourcePriority(final PermissionSourceType sourceType) {
    return sourceType == PermissionSourceType.GROUP ? 1 : 0;
  }
}
