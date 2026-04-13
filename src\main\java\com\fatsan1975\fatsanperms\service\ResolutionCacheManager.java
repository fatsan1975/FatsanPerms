package com.fatsan1975.fatsanperms.service;

import com.fatsan1975.fatsanperms.domain.ResolvedPermissions;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ResolutionCacheManager {
  private final Map<CacheKey, ResolvedPermissions> cache = new ConcurrentHashMap<>();

  public ResolvedPermissions get(final UUID userId, final String world, final Instant now) {
    final CacheKey cacheKey = new CacheKey(userId, PermissionNodes.normalizeWorld(world));
    final ResolvedPermissions resolvedPermissions = cache.get(cacheKey);
    if (resolvedPermissions == null) {
      return null;
    }
    if (resolvedPermissions.nextExpiration() != null && !resolvedPermissions.nextExpiration().isAfter(now)) {
      cache.remove(cacheKey);
      return null;
    }
    return resolvedPermissions;
  }

  public void put(final ResolvedPermissions resolvedPermissions) {
    cache.put(new CacheKey(resolvedPermissions.userId(), resolvedPermissions.world()), resolvedPermissions);
  }

  public void invalidateUser(final UUID userId) {
    cache.keySet().removeIf(cacheKey -> cacheKey.userId().equals(userId));
  }

  public void invalidateUsers(final Collection<UUID> userIds) {
    if (userIds.isEmpty()) {
      return;
    }
    cache.keySet().removeIf(cacheKey -> userIds.contains(cacheKey.userId()));
  }

  public void invalidateAll() {
    cache.clear();
  }

  private record CacheKey(UUID userId, String world) {}
}
