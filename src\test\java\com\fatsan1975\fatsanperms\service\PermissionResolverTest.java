package com.fatsan1975.fatsanperms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fatsan1975.fatsanperms.domain.GroupMembership;
import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.MetadataAssignment;
import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PermissionResolverTest {
  private PermissionRepository repository;
  private ResolutionCacheManager cacheManager;
  private TransientPermissionStore transientPermissionStore;
  private PermissionResolver resolver;

  @BeforeEach
  void setUp() {
    repository = new PermissionRepository();
    cacheManager = new ResolutionCacheManager();
    transientPermissionStore = new TransientPermissionStore();
    resolver = new PermissionResolver(repository, cacheManager, transientPermissionStore, () -> "default");
    repository.saveGroup(GroupRecord.create("default"));
  }

  @Test
  void userPermissionBeatsInheritedGroupAtEqualSpecificity() {
    repository.saveGroup(
        new GroupRecord(
            "member",
            10,
            Set.of(),
            Set.of(new PermissionAssignment("example.chat", true, null, null)),
            Set.of()));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Alice",
            "member",
            Set.of(new GroupMembership("member", null)),
            Set.of(new PermissionAssignment("example.chat", false, null, null)),
            Set.of()));

    assertFalse(resolver.userHas(userId, null, "example.chat").orElse(true));
  }

  @Test
  void worldSpecificRuleOverridesGlobalRuleWhenWorldMatches() {
    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Bob",
            null,
            Set.of(),
            Set.of(
                new PermissionAssignment("example.node", true, null, null),
                new PermissionAssignment("example.*", false, "nether", null)),
            Set.of()));

    assertFalse(resolver.userHas(userId, "nether", "example.node").orElse(true));
    assertTrue(resolver.userHas(userId, "world", "example.node").orElse(false));
  }

  @Test
  void higherWeightGroupWinsBetweenInheritedGroups() {
    repository.saveGroup(
        new GroupRecord(
            "low",
            10,
            Set.of(),
            Set.of(new PermissionAssignment("example.fly", true, null, null)),
            Set.of()));
    repository.saveGroup(
        new GroupRecord(
            "high",
            50,
            Set.of(),
            Set.of(new PermissionAssignment("example.fly", false, null, null)),
            Set.of()));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Charlie",
            null,
            Set.of(new GroupMembership("low", null), new GroupMembership("high", null)),
            Set.of(),
            Set.of()));

    assertFalse(resolver.userHas(userId, null, "example.fly").orElse(true));
  }

  @Test
  void expiredEntriesAreIgnored() {
    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Dana",
            null,
            Set.of(),
            Set.of(
                new PermissionAssignment("example.keep", true, null, null),
                new PermissionAssignment(
                    "example.expired", true, null, Instant.now().minus(Duration.ofMinutes(1)))),
            Set.of(
                new MetadataAssignment(MetadataKeys.PREFIX, "&a[VIP]", null, null),
                new MetadataAssignment(
                    MetadataKeys.SUFFIX,
                    "&7Expired",
                    null,
                    Instant.now().minus(Duration.ofMinutes(1))))));

    assertTrue(resolver.userHas(userId, null, "example.keep").orElse(false));
    assertFalse(resolver.userHas(userId, null, "example.expired").orElse(false));
    assertEquals("&a[VIP]", resolver.resolveUser(userId, null).metadata(MetadataKeys.PREFIX).orElse(""));
    assertEquals("", resolver.resolveUser(userId, null).metadata(MetadataKeys.SUFFIX).orElse(""));
  }

  @Test
  void detectsInheritanceCycles() {
    repository.saveGroup(new GroupRecord("a", 0, Set.of("b"), Set.of(), Set.of()));
    repository.saveGroup(new GroupRecord("b", 0, Set.of(), Set.of(), Set.of()));

    assertTrue(resolver.wouldCreateCycle("b", "a"));
    assertFalse(resolver.wouldCreateCycle("a", "default"));
  }

  @Test
  void falseWinsWhenEverythingElseIsEqual() {
    repository.saveGroup(
        new GroupRecord(
            "staff",
            25,
            Set.of(),
            Set.of(
                new PermissionAssignment("example.kit", true, null, null),
                new PermissionAssignment("example.kit", false, null, null)),
            Set.of()));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Ece",
            null,
            Set.of(new GroupMembership("staff", null)),
            Set.of(),
            Set.of()));

    assertFalse(resolver.userHas(userId, null, "example.kit").orElse(true));
  }

  @Test
  void primaryGroupFallsBackToHighestWeightEffectiveGroup() {
    repository.saveGroup(new GroupRecord("vip", 100, Set.of(), Set.of(), Set.of()));
    repository.saveGroup(new GroupRecord("builder", 20, Set.of(), Set.of(), Set.of()));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Fatih",
            null,
            Set.of(new GroupMembership("builder", null), new GroupMembership("vip", null)),
            Set.of(),
            Set.of()));

    assertEquals("vip", resolver.resolveUser(userId, null).primaryGroup());
  }

  @Test
  void userMetadataBeatsInheritedGroupMetadataAtEqualPriority() {
    repository.saveGroup(
        new GroupRecord(
            "vip",
            50,
            Set.of(),
            Set.of(),
            Set.of(new MetadataAssignment(MetadataKeys.PREFIX, "&6[VIP]", null, null))));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Gizem",
            null,
            Set.of(new GroupMembership("vip", null)),
            Set.of(),
            Set.of(new MetadataAssignment(MetadataKeys.PREFIX, "&b[USER]", null, null))));

    assertEquals("&b[USER]", resolver.resolveUser(userId, null).metadata(MetadataKeys.PREFIX).orElse(""));
  }

  @Test
  void worldSpecificMetadataOverridesGlobalMetadata() {
    repository.saveGroup(
        new GroupRecord(
            "moderator",
            75,
            Set.of(),
            Set.of(),
            Set.of(
                new MetadataAssignment(MetadataKeys.PREFIX, "&7[MOD]", null, null),
                new MetadataAssignment(MetadataKeys.PREFIX, "&c[NETHER-MOD]", "nether", null))));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Hakan",
            null,
            Set.of(new GroupMembership("moderator", null)),
            Set.of(),
            Set.of()));

    assertEquals("&c[NETHER-MOD]", resolver.resolveUser(userId, "nether").metadata(MetadataKeys.PREFIX).orElse(""));
    assertEquals("&7[MOD]", resolver.resolveUser(userId, "world").metadata(MetadataKeys.PREFIX).orElse(""));
  }

  @Test
  void higherWeightGroupMetadataWins() {
    repository.saveGroup(
        new GroupRecord(
            "bronze",
            10,
            Set.of(),
            Set.of(),
            Set.of(new MetadataAssignment(MetadataKeys.ROLE, "&6Bronze", null, null))));
    repository.saveGroup(
        new GroupRecord(
            "elite",
            100,
            Set.of(),
            Set.of(),
            Set.of(new MetadataAssignment(MetadataKeys.ROLE, "&bElite", null, null))));

    final UUID userId = UUID.randomUUID();
    repository.saveUser(
        new UserRecord(
            userId,
            "Ipek",
            null,
            Set.of(new GroupMembership("bronze", null), new GroupMembership("elite", null)),
            Set.of(),
            Set.of()));

    assertEquals("&bElite", resolver.resolveUser(userId, null).metadata(MetadataKeys.ROLE).orElse(""));
  }
}
