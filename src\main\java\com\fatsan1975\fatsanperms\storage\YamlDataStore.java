package com.fatsan1975.fatsanperms.storage;

import com.fatsan1975.fatsanperms.domain.GroupMembership;
import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.MetadataAssignment;
import com.fatsan1975.fatsanperms.domain.PermissionAssignment;
import com.fatsan1975.fatsanperms.domain.UserRecord;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

public final class YamlDataStore {
  private static final String DATA_DIRECTORY = "data";
  private static final String GROUP_DIRECTORY = "groups";
  private static final String USER_DIRECTORY = "users";

  private final Path dataFolder;
  private final AtomicFileWriter atomicFileWriter;
  private final Logger logger;

  public YamlDataStore(final Path pluginDataFolder, final Logger logger) {
    this.dataFolder = pluginDataFolder.resolve(DATA_DIRECTORY);
    this.atomicFileWriter = new AtomicFileWriter();
    this.logger = logger;
  }

  public LoadedData loadAll() throws IOException {
    Files.createDirectories(groupsDirectory());
    Files.createDirectories(usersDirectory());

    final Map<String, GroupRecord> groups = new LinkedHashMap<>();
    final Map<UUID, UserRecord> users = new LinkedHashMap<>();

    try (var stream = Files.list(groupsDirectory())) {
      stream
          .filter(path -> path.getFileName().toString().endsWith(".yml"))
          .sorted()
          .forEach(path -> loadGroup(path).ifPresent(group -> groups.put(group.name(), group)));
    }

    try (var stream = Files.list(usersDirectory())) {
      stream
          .filter(path -> path.getFileName().toString().endsWith(".yml"))
          .sorted()
          .forEach(path -> loadUser(path).ifPresent(user -> users.put(user.uuid(), user)));
    }

    return new LoadedData(Map.copyOf(groups), Map.copyOf(users));
  }

  public void saveGroup(final GroupRecord groupRecord) throws IOException {
    final YamlConfiguration yaml = new YamlConfiguration();
    yaml.set("name", groupRecord.name());
    yaml.set("weight", groupRecord.weight());
    yaml.set("parents", List.copyOf(groupRecord.parents()));
    yaml.set("permissions", serializePermissions(groupRecord.permissions()));
    yaml.set("metadata", serializeMetadata(groupRecord.metadata()));
    atomicFileWriter.write(groupPath(groupRecord.name()), yaml.saveToString());
  }

  public void saveUser(final UserRecord userRecord) throws IOException {
    final YamlConfiguration yaml = new YamlConfiguration();
    yaml.set("uuid", userRecord.uuid().toString());
    yaml.set("last-known-name", userRecord.lastKnownName());
    yaml.set("primary-group", userRecord.primaryGroup());
    yaml.set("groups", serializeGroups(userRecord.groups()));
    yaml.set("permissions", serializePermissions(userRecord.permissions()));
    yaml.set("metadata", serializeMetadata(userRecord.metadata()));
    atomicFileWriter.write(userPath(userRecord.uuid()), yaml.saveToString());
  }

  public void deleteGroup(final String groupName) throws IOException {
    Files.deleteIfExists(groupPath(groupName));
  }

  public Path writeSummary(final String directoryName, final String fileName, final String content)
      throws IOException {
    final Path exportDirectory = dataFolder.getParent().resolve(directoryName);
    final Path exportPath = exportDirectory.resolve(fileName);
    atomicFileWriter.write(exportPath, content);
    return exportPath;
  }

  private java.util.Optional<GroupRecord> loadGroup(final Path path) {
    try {
      final YamlConfiguration yaml = loadYaml(path);
      final String name = PermissionNodes.normalizeNode(yaml.getString("name", stripExtension(path)));
      final int weight = yaml.getInt("weight", 0);
      final Set<String> parents = new LinkedHashSet<>(yaml.getStringList("parents"));
      final Set<PermissionAssignment> permissions = loadPermissions(yaml.getMapList("permissions"));
      final Set<MetadataAssignment> metadata = loadMetadata(yaml.getMapList("metadata"));
      return java.util.Optional.of(new GroupRecord(name, weight, parents, permissions, metadata));
    } catch (final Exception ex) {
      logger.log(Level.WARNING, "Failed to load group file " + path.getFileName(), ex);
      return java.util.Optional.empty();
    }
  }

  private java.util.Optional<UserRecord> loadUser(final Path path) {
    try {
      final YamlConfiguration yaml = loadYaml(path);
      final UUID uuid = UUID.fromString(Objects.requireNonNull(yaml.getString("uuid"), "uuid"));
      final String lastKnownName = yaml.getString("last-known-name");
      final String primaryGroup = yaml.getString("primary-group");
      final Set<GroupMembership> groups = loadGroups(yaml.getMapList("groups"));
      final Set<PermissionAssignment> permissions = loadPermissions(yaml.getMapList("permissions"));
      final Set<MetadataAssignment> metadata = loadMetadata(yaml.getMapList("metadata"));
      return java.util.Optional.of(new UserRecord(uuid, lastKnownName, primaryGroup, groups, permissions, metadata));
    } catch (final Exception ex) {
      logger.log(Level.WARNING, "Failed to load user file " + path.getFileName(), ex);
      return java.util.Optional.empty();
    }
  }

  private YamlConfiguration loadYaml(final Path path) throws IOException, InvalidConfigurationException {
    final YamlConfiguration yaml = new YamlConfiguration();
    yaml.load(path.toFile());
    return yaml;
  }

  private List<Map<String, Object>> serializePermissions(final Set<PermissionAssignment> permissions) {
    final List<Map<String, Object>> serialized = new ArrayList<>();
    for (final PermissionAssignment permission : permissions) {
      final Map<String, Object> section = new LinkedHashMap<>();
      section.put("node", permission.node());
      section.put("value", permission.value());
      if (permission.world() != null) {
        section.put("world", permission.world());
      }
      if (permission.expiresAt() != null) {
        section.put("expires-at", permission.expiresAt().toString());
      }
      serialized.add(section);
    }
    return serialized;
  }

  private List<Map<String, Object>> serializeMetadata(final Set<MetadataAssignment> metadataAssignments) {
    final List<Map<String, Object>> serialized = new ArrayList<>();
    for (final MetadataAssignment metadataAssignment : metadataAssignments) {
      final Map<String, Object> section = new LinkedHashMap<>();
      section.put("key", metadataAssignment.key());
      section.put("value", metadataAssignment.value());
      if (metadataAssignment.world() != null) {
        section.put("world", metadataAssignment.world());
      }
      if (metadataAssignment.expiresAt() != null) {
        section.put("expires-at", metadataAssignment.expiresAt().toString());
      }
      serialized.add(section);
    }
    return serialized;
  }

  private List<Map<String, Object>> serializeGroups(final Set<GroupMembership> groups) {
    final List<Map<String, Object>> serialized = new ArrayList<>();
    for (final GroupMembership groupMembership : groups) {
      final Map<String, Object> section = new LinkedHashMap<>();
      section.put("group", groupMembership.groupName());
      if (groupMembership.expiresAt() != null) {
        section.put("expires-at", groupMembership.expiresAt().toString());
      }
      serialized.add(section);
    }
    return serialized;
  }

  private Set<PermissionAssignment> loadPermissions(final List<Map<?, ?>> mapList) {
    final LinkedHashSet<PermissionAssignment> permissions = new LinkedHashSet<>();
    for (final Map<?, ?> section : mapList) {
      final String node = PermissionNodes.normalizeNode(Objects.toString(section.get("node"), ""));
      if (!PermissionNodes.isValidPattern(node)) {
        continue;
      }
      final boolean value = Boolean.parseBoolean(Objects.toString(section.get("value"), "false"));
      final String world = PermissionNodes.normalizeWorld(Objects.toString(section.get("world"), null));
      final Instant expiresAt = parseInstant(section.get("expires-at"));
      permissions.add(new PermissionAssignment(node, value, world, expiresAt));
    }
    return permissions;
  }

  private Set<MetadataAssignment> loadMetadata(final List<Map<?, ?>> mapList) {
    final LinkedHashSet<MetadataAssignment> metadata = new LinkedHashSet<>();
    for (final Map<?, ?> section : mapList) {
      final String key = MetadataKeys.normalizeKey(Objects.toString(section.get("key"), ""));
      if (!MetadataKeys.isValidKey(key)) {
        continue;
      }
      final String value = Objects.toString(section.get("value"), "");
      if (value.isEmpty()) {
        continue;
      }
      final String world = PermissionNodes.normalizeWorld(Objects.toString(section.get("world"), null));
      final Instant expiresAt = parseInstant(section.get("expires-at"));
      metadata.add(new MetadataAssignment(key, value, world, expiresAt));
    }
    return metadata;
  }

  private Set<GroupMembership> loadGroups(final List<Map<?, ?>> mapList) {
    final LinkedHashSet<GroupMembership> groups = new LinkedHashSet<>();
    for (final Map<?, ?> section : mapList) {
      final String groupName = PermissionNodes.normalizeNode(Objects.toString(section.get("group"), ""));
      if (groupName.isBlank()) {
        continue;
      }
      groups.add(new GroupMembership(groupName, parseInstant(section.get("expires-at"))));
    }
    return groups;
  }

  private Instant parseInstant(final Object rawValue) {
    if (rawValue == null) {
      return null;
    }
    try {
      return Instant.parse(Objects.toString(rawValue));
    } catch (final DateTimeParseException ignored) {
      return null;
    }
  }

  private Path groupsDirectory() {
    return dataFolder.resolve(GROUP_DIRECTORY);
  }

  private Path usersDirectory() {
    return dataFolder.resolve(USER_DIRECTORY);
  }

  private Path groupPath(final String groupName) {
    return groupsDirectory().resolve(PermissionNodes.normalizeNode(groupName) + ".yml");
  }

  private Path userPath(final UUID uuid) {
    return usersDirectory().resolve(uuid + ".yml");
  }

  private String stripExtension(final Path path) {
    final String fileName = path.getFileName().toString();
    final int lastDot = fileName.lastIndexOf('.');
    return lastDot == -1 ? fileName : fileName.substring(0, lastDot);
  }
}
