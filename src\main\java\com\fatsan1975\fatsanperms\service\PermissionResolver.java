package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.GroupMembership;
import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.MetadataAssignment;
import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import com.fatsan1975.fatsanperms.domain.PermissionSourceType;
import com.fatsan1975.fatsanperms.domain.ResolvedMetadataValue;
import com.fatsan1975.fatsanperms.domain.ResolvedPermissions;
import com.fatsan1975.fatsanperms.domain.ResolvedRule;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

public final class PermissionResolver {
  private final PermissionRepository repository;
  private final ResolutionCacheManager cacheManager;
  private final TransientPermissionStore transientPermissionStore;
  private final Supplier<String> defaultGroupSupplier;

  public PermissionResolver(
      final PermissionRepository repository,
      final ResolutionCacheManager cacheManager,
      final TransientPermissionStore transientPermissionStore,
      final Supplier<String> defaultGroupSupplier) {
    this.repository = repository;
    this.cacheManager = cacheManager;
    this.transientPermissionStore = transientPermissionStore;
    this.defaultGroupSupplier = defaultGroupSupplier;
  }

  public ResolvedPermissions resolveUser(final UUID userId, final String worldName) {
    final String world = PermissionNodes.normalizeWorld(worldName);
    final Instant now = Instant.now();
    final ResolvedPermissions cached = cacheManager.get(userId, world, now);
    if (cached != null) {
      return cached;
    }

    final ResolvedPermissions resolvedPermissions = computeUser(userId, world, now);
    cacheManager.put(resolvedPermissions);
    return resolvedPermissions;
  }

  public ResolvedPermissions resolveGroup(final String groupName, final String worldName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    final String world = PermissionNodes.normalizeWorld(worldName);
    if (normalizedGroup.isBlank() || repository.group(normalizedGroup).isEmpty()) {
      return new ResolvedPermissions(
          UUID.nameUUIDFromBytes(("group:" + normalizedGroup).getBytes(StandardCharsets.UTF_8)),
          world,
          normalizedGroup,
          0,
          Set.of(),
          Map.of(),
          Map.of(),
          List.of(),
          null);
    }
    return computeGroup(normalizedGroup, world, Instant.now());
  }

  public Optional<Boolean> userHas(final UUID userId, final String worldName, final String permission) {
    return resolveUser(userId, worldName).query(permission);
  }

  public boolean groupHas(final String groupName, final String worldName, final String permission) {
    return resolveGroup(groupName, worldName).query(permission).orElse(false);
  }

  public Optional<String> groupMetadata(final String groupName, final String worldName, final String key) {
    return resolveGroup(groupName, worldName).metadata(key);
  }

  public Set<String> effectiveGroups(final UUID userId) {
    return resolveUser(userId, null).effectiveGroups();
  }

  public Set<UUID> usersAffectedByGroup(final String groupName) {
    final String normalizedGroup = PermissionNodes.normalizeNode(groupName);
    final Set<UUID> affected = new LinkedHashSet<>();
    for (final UserRecord userRecord : repository.allUsers()) {
      if (effectiveGroups(userRecord.uuid()).contains(normalizedGroup)) {
        affected.add(userRecord.uuid());
      }
    }
    return affected;
  }

  public boolean wouldCreateCycle(final String childGroup, final String parentGroup) {
    final String normalizedChild = PermissionNodes.normalizeNode(childGroup);
    final String normalizedParent = PermissionNodes.normalizeNode(parentGroup);
    if (normalizedChild.equals(normalizedParent)) {
      return true;
    }
    return collectGroupDepths(List.of(normalizedParent)).containsKey(normalizedChild);
  }

  private ResolvedPermissions computeUser(final UUID userId, final String world, final Instant now) {
    final UserRecord userRecord = repository.user(userId).orElse(UserRecord.create(userId, null));
    final LinkedHashSet<String> roots = new LinkedHashSet<>();

    for (final GroupMembership membership : userRecord.groups()) {
      if (!membership.isExpired(now)) {
        roots.add(membership.groupName());
      }
    }
    roots.add(defaultGroupSupplier.get());

    final Map<String, Integer> groupDepths = collectGroupDepths(roots);
    final List<ResolvedRule> rules = new ArrayList<>();
    final List<ResolvedMetadataValue> metadataCandidates = new ArrayList<>();
    final Holder<Instant> nextExpiration = new Holder<>(null);

    for (final PermissionAssignment permissionAssignment : userRecord.permissions()) {
      addAssignment(permissionAssignment, PermissionSourceType.USER, "user", 0, 0, world, now, rules, nextExpiration);
    }

    for (final MetadataAssignment metadataAssignment : userRecord.metadata()) {
      addMetadata(metadataAssignment, PermissionSourceType.USER, "user", 0, 0, world, now, metadataCandidates, nextExpiration);
    }

    for (final PermissionAssignment permissionAssignment : transientPermissionStore.permissionsFor(userId)) {
      addAssignment(
          permissionAssignment,
          PermissionSourceType.TRANSIENT,
          "transient",
          0,
          0,
          world,
          now,
          rules,
          nextExpiration);
    }

    for (final Map.Entry<String, Integer> entry : groupDepths.entrySet()) {
      repository
          .group(entry.getKey())
          .ifPresent(
              groupRecord -> {
                addGroupRules(groupRecord, entry.getValue(), world, now, rules, nextExpiration);
                addGroupMetadata(
                    groupRecord, entry.getValue(), world, now, metadataCandidates, nextExpiration);
              });
    }

    for (final GroupMembership membership : userRecord.groups()) {
      if (membership.expiresAt() != null && membership.expiresAt().isAfter(now)) {
        nextExpiration.value = min(nextExpiration.value, membership.expiresAt());
      }
    }

    final Set<String> effectiveGroups = Set.copyOf(groupDepths.keySet());
    final String primaryGroup = determinePrimaryGroup(userRecord, effectiveGroups);
    final int primaryGroupWeight = repository.group(primaryGroup).map(GroupRecord::weight).orElse(0);
    final Map<String, Boolean> exactPermissions = computeExactPermissions(rules);
    final Map<String, ResolvedMetadataValue> metadataValues = computeMetadata(metadataCandidates);

    return new ResolvedPermissions(
        userId,
        world,
        primaryGroup,
        primaryGroupWeight,
        effectiveGroups,
        exactPermissions,
        metadataValues,
        List.copyOf(rules),
        nextExpiration.value);
  }

  private ResolvedPermissions computeGroup(
      final String groupName, final String world, final Instant now) {
    final Map<String, Integer> depthMap = collectGroupDepths(List.of(groupName));
    final List<ResolvedRule> rules = new ArrayList<>();
    final List<ResolvedMetadataValue> metadataCandidates = new ArrayList<>();
    final Holder<Instant> nextExpiration = new Holder<>(null);

    for (final Map.Entry<String, Integer> entry : depthMap.entrySet()) {
      repository
          .group(entry.getKey())
          .ifPresent(
              groupRecord -> {
                addGroupRules(groupRecord, entry.getValue(), world, now, rules, nextExpiration);
                addGroupMetadata(
                    groupRecord, entry.getValue(), world, now, metadataCandidates, nextExpiration);
              });
    }

    return new ResolvedPermissions(
        UUID.nameUUIDFromBytes(("group:" + groupName).getBytes(StandardCharsets.UTF_8)),
        world,
        groupName,
        repository.group(groupName).map(GroupRecord::weight).orElse(0),
        Set.copyOf(depthMap.keySet()),
        computeExactPermissions(rules),
        computeMetadata(metadataCandidates),
        List.copyOf(rules),
        nextExpiration.value);
  }

  private void addGroupRules(
      final GroupRecord groupRecord,
      final int depth,
      final String world,
      final Instant now,
      final List<ResolvedRule> rules,
      final Holder<Instant> nextExpiration) {
    for (final PermissionAssignment permissionAssignment : groupRecord.permissions()) {
      addAssignment(
          permissionAssignment,
          PermissionSourceType.GROUP,
          groupRecord.name(),
          groupRecord.weight(),
          depth,
          world,
          now,
          rules,
          nextExpiration);
    }
  }

  private void addGroupMetadata(
      final GroupRecord groupRecord,
      final int depth,
      final String world,
      final Instant now,
      final List<ResolvedMetadataValue> metadataCandidates,
      final Holder<Instant> nextExpiration) {
    for (final MetadataAssignment metadataAssignment : groupRecord.metadata()) {
      addMetadata(
          metadataAssignment,
          PermissionSourceType.GROUP,
          groupRecord.name(),
          groupRecord.weight(),
          depth,
          world,
          now,
          metadataCandidates,
          nextExpiration);
    }
  }

  private void addAssignment(
      final PermissionAssignment permissionAssignment,
      final PermissionSourceType sourceType,
      final String sourceName,
      final int groupWeight,
      final int groupDepth,
      final String world,
      final Instant now,
      final List<ResolvedRule> rules,
      final Holder<Instant> nextExpiration) {
    if (permissionAssignment.isExpired(now) || !permissionAssignment.appliesToWorld(world)) {
      return;
    }
    if (permissionAssignment.expiresAt() != null) {
      nextExpiration.value = min(nextExpiration.value, permissionAssignment.expiresAt());
    }
    rules.add(
        new ResolvedRule(
            permissionAssignment.node(),
            permissionAssignment.value(),
            permissionAssignment.world(),
            sourceType,
            sourceName,
            groupWeight,
            groupDepth));
  }

  private void addMetadata(
      final MetadataAssignment metadataAssignment,
      final PermissionSourceType sourceType,
      final String sourceName,
      final int groupWeight,
      final int groupDepth,
      final String world,
      final Instant now,
      final List<ResolvedMetadataValue> metadataCandidates,
      final Holder<Instant> nextExpiration) {
    if (metadataAssignment.isExpired(now) || !metadataAssignment.appliesToWorld(world)) {
      return;
    }
    if (metadataAssignment.expiresAt() != null) {
      nextExpiration.value = min(nextExpiration.value, metadataAssignment.expiresAt());
    }
    metadataCandidates.add(
        new ResolvedMetadataValue(
            metadataAssignment.key(),
            metadataAssignment.value(),
            metadataAssignment.world(),
            sourceType,
            sourceName,
            groupWeight,
            groupDepth));
  }

  private Map<String, Integer> collectGroupDepths(final Collection<String> roots) {
    final Map<String, Integer> depthMap = new LinkedHashMap<>();
    final ArrayDeque<GroupVisit> queue = new ArrayDeque<>();

    for (final String root : roots) {
      final String normalizedRoot = PermissionNodes.normalizeNode(root);
      if (!normalizedRoot.isBlank()) {
        queue.add(new GroupVisit(normalizedRoot, 0));
      }
    }

    while (!queue.isEmpty()) {
      final GroupVisit visit = queue.removeFirst();
      final Integer currentDepth = depthMap.get(visit.groupName());
      if (currentDepth != null && currentDepth <= visit.depth()) {
        continue;
      }

      depthMap.put(visit.groupName(), visit.depth());
      repository
          .group(visit.groupName())
          .ifPresent(
              groupRecord -> {
                for (final String parent : groupRecord.parents()) {
                  queue.add(new GroupVisit(parent, visit.depth() + 1));
                }
              });
    }

    return depthMap;
  }

  private String determinePrimaryGroup(final UserRecord userRecord, final Set<String> effectiveGroups) {
    if (userRecord.primaryGroup() != null && effectiveGroups.contains(userRecord.primaryGroup())) {
      return userRecord.primaryGroup();
    }

    return effectiveGroups.stream()
        .max(
            Comparator.<String>comparingInt(
                    groupName -> repository.group(groupName).map(GroupRecord::weight).orElse(0))
                .thenComparing(Comparator.naturalOrder()))
        .orElse(defaultGroupSupplier.get());
  }

  private Map<String, Boolean> computeExactPermissions(final List<ResolvedRule> rules) {
    final LinkedHashMap<String, Boolean> resolved = new LinkedHashMap<>();
    final ResolvedPermissions probe =
        new ResolvedPermissions(
            new UUID(0L, 0L),
            null,
            defaultGroupSupplier.get(),
            0,
            Set.of(),
            Map.of(),
            Map.of(),
            List.copyOf(rules),
            null);
    for (final String exactNode :
        rules.stream().map(ResolvedRule::node).filter(PermissionNodes::isExactNode).sorted().toList()) {
      probe.query(exactNode).ifPresent(value -> resolved.put(exactNode, value));
    }
    return Map.copyOf(resolved);
  }

  private Map<String, ResolvedMetadataValue> computeMetadata(
      final List<ResolvedMetadataValue> metadataCandidates) {
    final Map<String, List<ResolvedMetadataValue>> byKey = new LinkedHashMap<>();
    for (final ResolvedMetadataValue metadataValue : metadataCandidates) {
      byKey.computeIfAbsent(metadataValue.key(), ignored -> new ArrayList<>()).add(metadataValue);
    }

    final Map<String, ResolvedMetadataValue> resolved = new LinkedHashMap<>();
    for (final Map.Entry<String, List<ResolvedMetadataValue>> entry : byKey.entrySet()) {
      final List<ResolvedMetadataValue> candidates = entry.getValue();
      final List<ResolvedMetadataValue> scoped =
          candidates.stream().anyMatch(ResolvedMetadataValue::isWorldSpecific)
              ? candidates.stream().filter(ResolvedMetadataValue::isWorldSpecific).toList()
              : candidates;
      ResolvedMetadataValue winner = null;
      for (final ResolvedMetadataValue candidate : scoped) {
        if (winner == null || compareMetadata(candidate, winner) < 0) {
          winner = candidate;
        }
      }
      if (winner != null) {
        resolved.put(entry.getKey(), winner);
      }
    }

    return Map.copyOf(resolved);
  }

  private int compareMetadata(final ResolvedMetadataValue left, final ResolvedMetadataValue right) {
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

    final int sourceNameCompare = left.sourceName().compareTo(right.sourceName());
    if (sourceNameCompare != 0) {
      return sourceNameCompare;
    }

    return left.key().compareTo(right.key());
  }

  private int sourcePriority(final PermissionSourceType sourceType) {
    return sourceType == PermissionSourceType.GROUP ? 1 : 0;
  }

  private Instant min(final Instant current, final Instant candidate) {
    if (candidate == null) {
      return current;
    }
    if (current == null || candidate.isBefore(current)) {
      return candidate;
    }
    return current;
  }

  private record GroupVisit(String groupName, int depth) {}

  private static final class Holder<T> {
    private T value;

    private Holder(final T value) {
      this.value = value;
    }
  }
}
