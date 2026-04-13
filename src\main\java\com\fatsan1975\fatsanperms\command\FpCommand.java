package com.fatsan1975.fatsanperms.command;

import com.fatsan1975.fatsanperms.FatsanPermsPlugin;
import com.fatsan1975.fatsanperms.domain.GroupRecord;
import com.fatsan1975.fatsanperms.domain.ResolvedPermissions;
import com.fatsan1975.fatsanperms.service.UserTarget;
import com.fatsan1975.fatsanperms.util.ExpiryParser;
import com.fatsan1975.fatsanperms.util.MetadataKeys;
import com.fatsan1975.fatsanperms.util.PermissionNodes;
import com.fatsan1975.fatsanperms.util.Text;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class FpCommand implements CommandExecutor, TabCompleter {
  private final FatsanPermsPlugin plugin;

  public FpCommand(final FatsanPermsPlugin plugin) {
    this.plugin = plugin;
  }

  @Override
  public boolean onCommand(
      @NotNull final CommandSender sender,
      @NotNull final Command command,
      @NotNull final String label,
      @NotNull final String[] args) {
    try {
      if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
        return handleHelp(sender);
      }

      return switch (args[0].toLowerCase(Locale.ROOT)) {
        case "reload" -> handleReload(sender);
        case "version" -> handleVersion(sender);
        case "debug" -> handleDebug(sender, args);
        case "user" -> handleUser(sender, args);
        case "group" -> handleGroup(sender, args);
        case "apply" -> handleApply(sender, args);
        case "export" -> handleExport(sender, args);
        default -> handleHelp(sender);
      };
    } catch (final Exception ex) {
      plugin.getLogger().warning("Command failure: " + ex.getMessage());
      plugin
          .messages()
          .send(
              sender,
              "general.command-error",
              Map.of("reason", ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()));
      return true;
    }
  }

  @Override
  public @Nullable List<String> onTabComplete(
      @NotNull final CommandSender sender,
      @NotNull final Command command,
      @NotNull final String alias,
      @NotNull final String[] args) {
    if (args.length == 1) {
      return filter(args[0], List.of("help", "reload", "version", "debug", "user", "group", "apply", "export"));
    }

    final String root = args[0].toLowerCase(Locale.ROOT);
    return switch (root) {
      case "debug" -> completeDebug(args);
      case "user" -> completeUser(args);
      case "group" -> completeGroup(args);
      case "apply" -> args.length == 2 ? filter(args[1], playerNames()) : List.of();
      case "export" -> args.length == 2 ? filter(args[1], List.of("summary")) : List.of();
      default -> List.of();
    };
  }

  private boolean handleHelp(final CommandSender sender) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    plugin.messages().sendLines(sender, "help.lines", Map.of());
    return true;
  }

  private boolean handleReload(final CommandSender sender) {
    if (!hasPermission(sender, "fatsanperms.reload")) {
      return noPermission(sender);
    }
    plugin.reloadPluginState();
    plugin.messages().send(sender, "general.reload-complete");
    return true;
  }

  private boolean handleVersion(final CommandSender sender) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    plugin
        .messages()
        .send(
            sender,
            "general.version",
            Map.of(
                "version",
                plugin.getPluginMeta().getVersion(),
                "platform",
                plugin.scheduler().platformType().name(),
                "vault",
                plugin.vaultHookManager().isRegistered() ? "registered" : "not-registered",
                "vaultChat",
                plugin.vaultHookManager().isChatRegistered() ? "registered" : "not-registered",
                "papi",
                plugin.placeholderHookManager().isRegistered() ? "registered" : "not-registered"));
    return true;
  }

  private boolean handleDebug(final CommandSender sender, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.debug")) {
      return noPermission(sender);
    }
    if (args.length < 3 || !args[1].equalsIgnoreCase("player")) {
      return handleHelp(sender);
    }

    final Optional<UserTarget> userTarget = requireTarget(sender, args[2]);
    if (userTarget.isEmpty()) {
      return true;
    }

    final UserTarget target = userTarget.orElseThrow();
    final Player onlinePlayer = plugin.getServer().getPlayer(target.uuid());
    final String worldName = onlinePlayer == null ? null : onlinePlayer.getWorld().getName();
    final ResolvedPermissions resolvedPermissions = plugin.resolver().resolveUser(target.uuid(), worldName);

    plugin
        .messages()
        .send(
            sender,
            "debug.player-header",
            Map.of("name", target.displayName(), "player", target.displayName()));
    plugin.messages().send(sender, "debug.world", Map.of("world", worldName == null ? "offline" : worldName));
    plugin.messages().send(sender, "debug.primary-group", Map.of("group", resolvedPermissions.primaryGroup()));
    plugin
        .messages()
        .send(sender, "debug.weight", Map.of("weight", Integer.toString(resolvedPermissions.primaryGroupWeight())));
    plugin
        .messages()
        .send(sender, "debug.groups", Map.of("groups", Text.formatCollection(resolvedPermissions.effectiveGroups())));
    plugin
        .messages()
        .send(
            sender,
            "debug.prefix",
            Map.of("value", resolvedPermissions.metadata(MetadataKeys.PREFIX).orElse("-")));
    plugin
        .messages()
        .send(
            sender,
            "debug.suffix",
            Map.of("value", resolvedPermissions.metadata(MetadataKeys.SUFFIX).orElse("-")));
    plugin
        .messages()
        .send(
            sender,
            "debug.role",
            Map.of("value", resolvedPermissions.metadata(MetadataKeys.ROLE).orElse(resolvedPermissions.primaryGroup())));
    plugin
        .messages()
        .send(
            sender,
            "debug.direct-permissions",
            Map.of("count", Integer.toString(target.userRecord().permissions().size())));
    plugin
        .messages()
        .send(
            sender,
            "debug.resolved-permissions",
            Map.of("count", Integer.toString(resolvedPermissions.exactPermissions().size())));
    plugin
        .messages()
        .send(
            sender,
            "debug.wildcard-rules",
            Map.of("count", Long.toString(resolvedPermissions.wildcardRuleCount())));
    return true;
  }

  private boolean handleUser(final CommandSender sender, final String[] args) {
    if (args.length < 3) {
      return handleHelp(sender);
    }
    final Optional<UserTarget> userTarget = requireTarget(sender, args[1]);
    if (userTarget.isEmpty()) {
      return true;
    }

    final UserTarget target = userTarget.orElseThrow();
    return switch (args[2].toLowerCase(Locale.ROOT)) {
      case "info" -> handleUserInfo(sender, target);
      case "permission" -> handleUserPermission(sender, target, args);
      case "parent" -> handleUserParent(sender, target, args);
      case "primarygroup" -> handleUserPrimaryGroup(sender, target, args);
      case "prefix" -> handleUserMetadataKey(sender, target, args, MetadataKeys.PREFIX);
      case "suffix" -> handleUserMetadataKey(sender, target, args, MetadataKeys.SUFFIX);
      case "role" -> handleUserMetadataKey(sender, target, args, MetadataKeys.ROLE);
      case "meta" -> handleUserMeta(sender, target, args);
      default -> handleHelp(sender);
    };
  }

  private boolean handleUserInfo(final CommandSender sender, final UserTarget target) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    final ResolvedPermissions resolvedPermissions = plugin.resolver().resolveUser(target.uuid(), null);
    plugin
        .messages()
        .send(
            sender,
            "user.info-header",
            Map.of("name", target.displayName(), "uuid", target.uuid().toString()));
    plugin.messages().send(sender, "user.info-primary-group", Map.of("group", resolvedPermissions.primaryGroup()));
    plugin
        .messages()
        .send(sender, "user.info-weight", Map.of("weight", Integer.toString(resolvedPermissions.primaryGroupWeight())));
    plugin
        .messages()
        .send(sender, "user.info-groups", Map.of("groups", Text.formatCollection(resolvedPermissions.effectiveGroups())));
    plugin
        .messages()
        .send(
            sender,
            "user.info-prefix",
            Map.of("value", resolvedPermissions.metadata(MetadataKeys.PREFIX).orElse("-")));
    plugin
        .messages()
        .send(
            sender,
            "user.info-suffix",
            Map.of("value", resolvedPermissions.metadata(MetadataKeys.SUFFIX).orElse("-")));
    plugin
        .messages()
        .send(
            sender,
            "user.info-role",
            Map.of("value", resolvedPermissions.metadata(MetadataKeys.ROLE).orElse(resolvedPermissions.primaryGroup())));
    plugin
        .messages()
        .send(
            sender,
            "user.info-permissions",
            Map.of("count", Integer.toString(target.userRecord().permissions().size())));
    plugin
        .messages()
        .send(
            sender,
            "user.info-metadata",
            Map.of("count", Integer.toString(target.userRecord().metadata().size())));
    return true;
  }

  private boolean handleUserPermission(final CommandSender sender, final UserTarget target, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.user.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5) {
      return handleHelp(sender);
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "set" -> {
        if (args.length < 6) {
          yield handleHelp(sender);
        }
        final String node = args[4];
        if (!PermissionNodes.isValidPattern(node)) {
          plugin.messages().send(sender, "general.command-error", Map.of("reason", "invalid permission node"));
          yield true;
        }
        final Optional<Boolean> value = parseBoolean(args[5]);
        if (value.isEmpty()) {
          plugin.messages().send(sender, "general.invalid-boolean");
          yield true;
        }
        final ParsedScope parsedScope = parseScopeAndExpiry(sender, args, 6);
        if (!parsedScope.valid()) {
          yield true;
        }
        plugin
            .userManager()
            .setPermission(
                target.uuid(),
                target.displayName(),
                node,
                value.orElseThrow(),
                parsedScope.world(),
                parsedScope.expiresAt());
        plugin
            .messages()
            .send(
                sender,
                "user.permission-set",
                Map.of(
                    "player",
                    target.displayName(),
                    "node",
                    PermissionNodes.normalizeNode(node),
                    "value",
                    Boolean.toString(value.orElseThrow()),
                    "scope",
                    formatScope(parsedScope.world()),
                    "expires",
                    formatExpiry(parsedScope.expiresAt())));
        yield true;
      }
      case "unset" -> {
        final String node = args[4];
        final String world = args.length >= 6 ? findWorldName(args[5]) : null;
        if (args.length >= 6 && world == null) {
          plugin.messages().send(sender, "general.invalid-world", Map.of("world", args[5]));
          yield true;
        }
        final boolean removed =
            plugin.userManager().unsetPermission(target.uuid(), target.displayName(), node, world);
        if (!removed) {
          plugin.messages().send(sender, "general.command-error", Map.of("reason", "permission entry not found"));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "user.permission-unset",
                Map.of(
                    "player",
                    target.displayName(),
                    "node",
                    PermissionNodes.normalizeNode(node),
                    "scope",
                    formatScope(world)));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleUserParent(final CommandSender sender, final UserTarget target, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.user.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5) {
      return handleHelp(sender);
    }
    final String groupName = PermissionNodes.normalizeNode(args[4]);
    if (plugin.groupManager().group(groupName) == null) {
      plugin.messages().send(sender, "general.group-not-found", Map.of("group", groupName));
      return true;
    }

    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "add" -> {
        final Instant expiresAt = args.length >= 6 ? parseExpiry(sender, args[5]) : null;
        if (args.length >= 6 && expiresAt == null) {
          yield true;
        }
        plugin.userManager().addGroup(target.uuid(), target.displayName(), groupName, expiresAt);
        plugin
            .messages()
            .send(
                sender,
                "user.parent-added",
                Map.of(
                    "player",
                    target.displayName(),
                    "group",
                    groupName,
                    "expires",
                    formatExpiry(expiresAt)));
        yield true;
      }
      case "remove" -> {
        final boolean removed = plugin.userManager().removeGroup(target.uuid(), target.displayName(), groupName);
        if (!removed) {
          plugin.messages().send(sender, "general.command-error", Map.of("reason", "group membership not found"));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "user.parent-removed",
                Map.of("player", target.displayName(), "group", groupName));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleUserPrimaryGroup(final CommandSender sender, final UserTarget target, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.user.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5 || !args[3].equalsIgnoreCase("set")) {
      return handleHelp(sender);
    }
    final String groupName = PermissionNodes.normalizeNode(args[4]);
    if (plugin.groupManager().group(groupName) == null) {
      plugin.messages().send(sender, "general.group-not-found", Map.of("group", groupName));
      return true;
    }
    plugin.userManager().setPrimaryGroup(target.uuid(), target.displayName(), groupName);
    plugin
        .messages()
        .send(
            sender,
            "user.primary-group-set",
            Map.of("player", target.displayName(), "group", groupName));
    return true;
  }

  private boolean handleUserMetadataKey(
      final CommandSender sender, final UserTarget target, final String[] args, final String key) {
    if (!hasPermission(sender, "fatsanperms.user.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5) {
      return handleHelp(sender);
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "set" -> {
        final ParsedMetadataInput parsedInput = parseMetadataInput(sender, args, 4);
        if (!parsedInput.valid()) {
          yield true;
        }
        plugin
            .userManager()
            .setMetadata(
                target.uuid(),
                target.displayName(),
                key,
                parsedInput.value(),
                parsedInput.world(),
                parsedInput.expiresAt());
        plugin
            .messages()
            .send(
                sender,
                "user.meta-set",
                Map.of(
                    "player",
                    target.displayName(),
                    "key",
                    key,
                    "value",
                    parsedInput.value(),
                    "scope",
                    formatScope(parsedInput.world()),
                    "expires",
                    formatExpiry(parsedInput.expiresAt())));
        yield true;
      }
      case "unset", "clear" -> {
        final ParsedMetadataFlags parsedFlags = parseMetadataFlags(sender, args, 4);
        if (!parsedFlags.valid()) {
          yield true;
        }
        final boolean removed =
            plugin.userManager().unsetMetadata(target.uuid(), target.displayName(), key, parsedFlags.world());
        if (!removed) {
          plugin.messages().send(sender, "general.metadata-not-found", Map.of("key", key));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "user.meta-unset",
                Map.of(
                    "player",
                    target.displayName(),
                    "key",
                    key,
                    "scope",
                    formatScope(parsedFlags.world())));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleUserMeta(final CommandSender sender, final UserTarget target, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.user.modify")) {
      return noPermission(sender);
    }
    if (args.length < 6) {
      return handleHelp(sender);
    }
    final String key = MetadataKeys.normalizeKey(args[4]);
    if (!MetadataKeys.isValidKey(key)) {
      plugin.messages().send(sender, "general.invalid-metadata-key", Map.of("key", args[4]));
      return true;
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "set" -> {
        final ParsedMetadataInput parsedInput = parseMetadataInput(sender, args, 5);
        if (!parsedInput.valid()) {
          yield true;
        }
        plugin
            .userManager()
            .setMetadata(
                target.uuid(),
                target.displayName(),
                key,
                parsedInput.value(),
                parsedInput.world(),
                parsedInput.expiresAt());
        plugin
            .messages()
            .send(
                sender,
                "user.meta-set",
                Map.of(
                    "player",
                    target.displayName(),
                    "key",
                    key,
                    "value",
                    parsedInput.value(),
                    "scope",
                    formatScope(parsedInput.world()),
                    "expires",
                    formatExpiry(parsedInput.expiresAt())));
        yield true;
      }
      case "unset", "clear" -> {
        final ParsedMetadataFlags parsedFlags = parseMetadataFlags(sender, args, 5);
        if (!parsedFlags.valid()) {
          yield true;
        }
        final boolean removed =
            plugin.userManager().unsetMetadata(target.uuid(), target.displayName(), key, parsedFlags.world());
        if (!removed) {
          plugin.messages().send(sender, "general.metadata-not-found", Map.of("key", key));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "user.meta-unset",
                Map.of(
                    "player",
                    target.displayName(),
                    "key",
                    key,
                    "scope",
                    formatScope(parsedFlags.world())));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleGroup(final CommandSender sender, final String[] args) {
    if (args.length < 2) {
      return handleHelp(sender);
    }
    return switch (args[1].toLowerCase(Locale.ROOT)) {
      case "list" -> handleGroupList(sender);
      case "create" -> handleGroupCreate(sender, args);
      case "delete" -> handleGroupDelete(sender, args);
      default -> handleGroupObject(sender, args);
    };
  }

  private boolean handleGroupList(final CommandSender sender) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    final List<String> groups = plugin.groupManager().groupNames();
    plugin
        .messages()
        .send(
            sender,
            "group.list-header",
            Map.of("count", Integer.toString(groups.size()), "groups", Text.formatCollection(groups)));
    return true;
  }

  private boolean handleGroupCreate(final CommandSender sender, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 3) {
      return handleHelp(sender);
    }
    final String groupName = PermissionNodes.normalizeNode(args[2]);
    if (!plugin.groupManager().createGroup(groupName)) {
      plugin.messages().send(sender, "general.group-exists", Map.of("group", groupName));
      return true;
    }
    plugin.messages().send(sender, "group.created", Map.of("group", groupName));
    return true;
  }

  private boolean handleGroupDelete(final CommandSender sender, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 3) {
      return handleHelp(sender);
    }
    final String groupName = PermissionNodes.normalizeNode(args[2]);
    if (groupName.equals(plugin.settings().defaultGroup())) {
      plugin.messages().send(sender, "group.default-delete-blocked", Map.of("group", groupName));
      return true;
    }
    if (!plugin.groupManager().deleteGroup(groupName)) {
      plugin.messages().send(sender, "general.group-not-found", Map.of("group", groupName));
      return true;
    }
    plugin.messages().send(sender, "group.deleted", Map.of("group", groupName));
    return true;
  }

  private boolean handleGroupObject(final CommandSender sender, final String[] args) {
    final String groupName = PermissionNodes.normalizeNode(args[1]);
    final GroupRecord groupRecord = plugin.groupManager().group(groupName);
    if (groupRecord == null) {
      plugin.messages().send(sender, "general.group-not-found", Map.of("group", groupName));
      return true;
    }
    if (args.length < 3) {
      return handleHelp(sender);
    }
    return switch (args[2].toLowerCase(Locale.ROOT)) {
      case "info" -> handleGroupInfo(sender, groupRecord);
      case "weight" -> handleGroupWeight(sender, groupRecord, args);
      case "permission" -> handleGroupPermission(sender, groupRecord, args);
      case "parent" -> handleGroupParent(sender, groupRecord, args);
      case "prefix" -> handleGroupMetadataKey(sender, groupRecord, args, MetadataKeys.PREFIX);
      case "suffix" -> handleGroupMetadataKey(sender, groupRecord, args, MetadataKeys.SUFFIX);
      case "role" -> handleGroupMetadataKey(sender, groupRecord, args, MetadataKeys.ROLE);
      case "meta" -> handleGroupMeta(sender, groupRecord, args);
      default -> handleHelp(sender);
    };
  }

  private boolean handleGroupInfo(final CommandSender sender, final GroupRecord groupRecord) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    plugin.messages().send(sender, "group.info-header", Map.of("group", groupRecord.name()));
    plugin.messages().send(sender, "group.info-weight", Map.of("weight", Integer.toString(groupRecord.weight())));
    plugin
        .messages()
        .send(sender, "group.info-parents", Map.of("parents", Text.formatCollection(groupRecord.parents())));
    plugin
        .messages()
        .send(
            sender,
            "group.info-prefix",
            Map.of(
                "value",
                plugin.resolver().groupMetadata(groupRecord.name(), null, MetadataKeys.PREFIX).orElse("-")));
    plugin
        .messages()
        .send(
            sender,
            "group.info-suffix",
            Map.of(
                "value",
                plugin.resolver().groupMetadata(groupRecord.name(), null, MetadataKeys.SUFFIX).orElse("-")));
    plugin
        .messages()
        .send(
            sender,
            "group.info-role",
            Map.of(
                "value",
                plugin.resolver().groupMetadata(groupRecord.name(), null, MetadataKeys.ROLE).orElse(groupRecord.name())));
    plugin
        .messages()
        .send(
            sender,
            "group.info-permissions",
            Map.of("count", Integer.toString(groupRecord.permissions().size())));
    plugin
        .messages()
        .send(
            sender,
            "group.info-metadata",
            Map.of("count", Integer.toString(groupRecord.metadata().size())));
    return true;
  }

  private boolean handleGroupWeight(final CommandSender sender, final GroupRecord groupRecord, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5 || !args[3].equalsIgnoreCase("set")) {
      return handleHelp(sender);
    }
    final Integer weight = parseInteger(args[4]);
    if (weight == null) {
      plugin.messages().send(sender, "general.invalid-number", Map.of("value", args[4]));
      return true;
    }
    plugin.groupManager().setWeight(groupRecord.name(), weight);
    plugin
        .messages()
        .send(
            sender,
            "group.weight-set",
            Map.of("group", groupRecord.name(), "weight", Integer.toString(weight)));
    return true;
  }

  private boolean handleGroupPermission(final CommandSender sender, final GroupRecord groupRecord, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5) {
      return handleHelp(sender);
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "set" -> {
        if (args.length < 6) {
          yield handleHelp(sender);
        }
        final String node = args[4];
        if (!PermissionNodes.isValidPattern(node)) {
          plugin.messages().send(sender, "general.command-error", Map.of("reason", "invalid permission node"));
          yield true;
        }
        final Optional<Boolean> value = parseBoolean(args[5]);
        if (value.isEmpty()) {
          plugin.messages().send(sender, "general.invalid-boolean");
          yield true;
        }
        final ParsedScope parsedScope = parseScopeAndExpiry(sender, args, 6);
        if (!parsedScope.valid()) {
          yield true;
        }
        plugin
            .groupManager()
            .setPermission(
                groupRecord.name(), node, value.orElseThrow(), parsedScope.world(), parsedScope.expiresAt());
        plugin
            .messages()
            .send(
                sender,
                "group.permission-set",
                Map.of(
                    "group",
                    groupRecord.name(),
                    "node",
                    PermissionNodes.normalizeNode(node),
                    "value",
                    Boolean.toString(value.orElseThrow()),
                    "scope",
                    formatScope(parsedScope.world()),
                    "expires",
                    formatExpiry(parsedScope.expiresAt())));
        yield true;
      }
      case "unset" -> {
        final String world = args.length >= 6 ? findWorldName(args[5]) : null;
        if (args.length >= 6 && world == null) {
          plugin.messages().send(sender, "general.invalid-world", Map.of("world", args[5]));
          yield true;
        }
        final boolean removed = plugin.groupManager().unsetPermission(groupRecord.name(), args[4], world);
        if (!removed) {
          plugin.messages().send(sender, "general.command-error", Map.of("reason", "permission entry not found"));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "group.permission-unset",
                Map.of(
                    "group",
                    groupRecord.name(),
                    "node",
                    PermissionNodes.normalizeNode(args[4]),
                    "scope",
                    formatScope(world)));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleGroupParent(final CommandSender sender, final GroupRecord groupRecord, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5) {
      return handleHelp(sender);
    }
    final String parentGroup = PermissionNodes.normalizeNode(args[4]);
    if (plugin.groupManager().group(parentGroup) == null) {
      plugin.messages().send(sender, "general.group-not-found", Map.of("group", parentGroup));
      return true;
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "add" -> {
        if (plugin.resolver().wouldCreateCycle(groupRecord.name(), parentGroup)) {
          plugin.messages().send(sender, "group.cycle");
          yield true;
        }
        plugin.groupManager().addParent(groupRecord.name(), parentGroup);
        plugin
            .messages()
            .send(
                sender,
                "group.parent-added",
                Map.of("group", groupRecord.name(), "parent", parentGroup));
        yield true;
      }
      case "remove" -> {
        final boolean removed = plugin.groupManager().removeParent(groupRecord.name(), parentGroup);
        if (!removed) {
          plugin.messages().send(sender, "general.command-error", Map.of("reason", "parent relation not found"));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "group.parent-removed",
                Map.of("group", groupRecord.name(), "parent", parentGroup));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleGroupMetadataKey(
      final CommandSender sender, final GroupRecord groupRecord, final String[] args, final String key) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 5) {
      return handleHelp(sender);
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "set" -> {
        final ParsedMetadataInput parsedInput = parseMetadataInput(sender, args, 4);
        if (!parsedInput.valid()) {
          yield true;
        }
        plugin
            .groupManager()
            .setMetadata(
                groupRecord.name(), key, parsedInput.value(), parsedInput.world(), parsedInput.expiresAt());
        plugin
            .messages()
            .send(
                sender,
                "group.meta-set",
                Map.of(
                    "group",
                    groupRecord.name(),
                    "key",
                    key,
                    "value",
                    parsedInput.value(),
                    "scope",
                    formatScope(parsedInput.world()),
                    "expires",
                    formatExpiry(parsedInput.expiresAt())));
        yield true;
      }
      case "unset", "clear" -> {
        final ParsedMetadataFlags parsedFlags = parseMetadataFlags(sender, args, 4);
        if (!parsedFlags.valid()) {
          yield true;
        }
        final boolean removed = plugin.groupManager().unsetMetadata(groupRecord.name(), key, parsedFlags.world());
        if (!removed) {
          plugin.messages().send(sender, "general.metadata-not-found", Map.of("key", key));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "group.meta-unset",
                Map.of(
                    "group",
                    groupRecord.name(),
                    "key",
                    key,
                    "scope",
                    formatScope(parsedFlags.world())));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleGroupMeta(final CommandSender sender, final GroupRecord groupRecord, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.group.modify")) {
      return noPermission(sender);
    }
    if (args.length < 6) {
      return handleHelp(sender);
    }
    final String key = MetadataKeys.normalizeKey(args[4]);
    if (!MetadataKeys.isValidKey(key)) {
      plugin.messages().send(sender, "general.invalid-metadata-key", Map.of("key", args[4]));
      return true;
    }
    return switch (args[3].toLowerCase(Locale.ROOT)) {
      case "set" -> {
        final ParsedMetadataInput parsedInput = parseMetadataInput(sender, args, 5);
        if (!parsedInput.valid()) {
          yield true;
        }
        plugin
            .groupManager()
            .setMetadata(
                groupRecord.name(), key, parsedInput.value(), parsedInput.world(), parsedInput.expiresAt());
        plugin
            .messages()
            .send(
                sender,
                "group.meta-set",
                Map.of(
                    "group",
                    groupRecord.name(),
                    "key",
                    key,
                    "value",
                    parsedInput.value(),
                    "scope",
                    formatScope(parsedInput.world()),
                    "expires",
                    formatExpiry(parsedInput.expiresAt())));
        yield true;
      }
      case "unset", "clear" -> {
        final ParsedMetadataFlags parsedFlags = parseMetadataFlags(sender, args, 5);
        if (!parsedFlags.valid()) {
          yield true;
        }
        final boolean removed = plugin.groupManager().unsetMetadata(groupRecord.name(), key, parsedFlags.world());
        if (!removed) {
          plugin.messages().send(sender, "general.metadata-not-found", Map.of("key", key));
          yield true;
        }
        plugin
            .messages()
            .send(
                sender,
                "group.meta-unset",
                Map.of(
                    "group",
                    groupRecord.name(),
                    "key",
                    key,
                    "scope",
                    formatScope(parsedFlags.world())));
        yield true;
      }
      default -> handleHelp(sender);
    };
  }

  private boolean handleApply(final CommandSender sender, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    if (args.length < 2) {
      return handleHelp(sender);
    }
    final Optional<UserTarget> userTarget = requireTarget(sender, args[1]);
    if (userTarget.isEmpty()) {
      return true;
    }
    final UserTarget target = userTarget.orElseThrow();
    plugin.attachmentManager().refreshPlayer(target.uuid());
    plugin.messages().send(sender, "general.apply-complete", Map.of("player", target.displayName()));
    return true;
  }

  private boolean handleExport(final CommandSender sender, final String[] args) {
    if (!hasPermission(sender, "fatsanperms.admin")) {
      return noPermission(sender);
    }
    if (args.length < 2 || !args[1].equalsIgnoreCase("summary")) {
      return handleHelp(sender);
    }
    plugin.messages().send(sender, "general.export-started");
    plugin.exportSummary(sender);
    return true;
  }

  private Optional<UserTarget> requireTarget(final CommandSender sender, final String rawName) {
    final Optional<UserTarget> userTarget = plugin.userManager().resolveTarget(rawName);
    if (userTarget.isEmpty()) {
      plugin.messages().send(sender, "general.player-not-found", Map.of("player", rawName));
    }
    return userTarget;
  }

  private ParsedScope parseScopeAndExpiry(final CommandSender sender, final String[] args, final int startIndex) {
    if (args.length <= startIndex) {
      return new ParsedScope(null, null, true);
    }
    if (args.length > startIndex + 2) {
      plugin.messages().send(sender, "general.too-many-scope-arguments");
      return new ParsedScope(null, null, false);
    }

    final String first = args[startIndex];
    if (args.length == startIndex + 1) {
      final String worldName = findWorldName(first);
      if (worldName != null) {
        return new ParsedScope(worldName, null, true);
      }
      final Instant expiresAt = parseExpiry(sender, first);
      if (expiresAt != null) {
        return new ParsedScope(null, expiresAt, true);
      }
      return new ParsedScope(null, null, false);
    }

    final String worldName = findWorldName(first);
    if (worldName == null) {
      plugin.messages().send(sender, "general.invalid-world", Map.of("world", first));
      return new ParsedScope(null, null, false);
    }
    final Instant expiresAt = parseExpiry(sender, args[startIndex + 1]);
    if (expiresAt == null) {
      return new ParsedScope(null, null, false);
    }
    return new ParsedScope(worldName, expiresAt, true);
  }

  private Instant parseExpiry(final CommandSender sender, final String rawValue) {
    final Optional<Instant> expiresAt = ExpiryParser.parse(rawValue, plugin.settings().zoneId());
    if (expiresAt.isPresent()) {
      return expiresAt.orElseThrow();
    }
    plugin.messages().send(sender, "general.invalid-expiry", Map.of("value", rawValue));
    return null;
  }

  private ParsedMetadataInput parseMetadataInput(
      final CommandSender sender, final String[] args, final int startIndex) {
    final List<String> valueTokens = new ArrayList<>();
    String world = null;
    Instant expiresAt = null;

    for (int index = startIndex; index < args.length; index++) {
      final String token = args[index];
      switch (token.toLowerCase(Locale.ROOT)) {
        case "--world", "-w" -> {
          if (index + 1 >= args.length) {
            plugin.messages().send(sender, "general.invalid-world", Map.of("world", ""));
            return new ParsedMetadataInput(null, null, null, false);
          }
          world = findWorldName(args[++index]);
          if (world == null) {
            plugin.messages().send(sender, "general.invalid-world", Map.of("world", args[index]));
            return new ParsedMetadataInput(null, null, null, false);
          }
        }
        case "--expires", "--duration", "--until", "-e", "-d", "-u" -> {
          if (index + 1 >= args.length) {
            plugin.messages().send(sender, "general.invalid-expiry", Map.of("value", ""));
            return new ParsedMetadataInput(null, null, null, false);
          }
          expiresAt = parseExpiry(sender, args[++index]);
          if (expiresAt == null) {
            return new ParsedMetadataInput(null, null, null, false);
          }
        }
        default -> valueTokens.add(token);
      }
    }

    if (valueTokens.isEmpty()) {
      plugin.messages().send(sender, "general.metadata-empty");
      return new ParsedMetadataInput(null, null, null, false);
    }

    return new ParsedMetadataInput(String.join(" ", valueTokens), world, expiresAt, true);
  }

  private ParsedMetadataFlags parseMetadataFlags(
      final CommandSender sender, final String[] args, final int startIndex) {
    String world = null;
    for (int index = startIndex; index < args.length; index++) {
      final String token = args[index];
      switch (token.toLowerCase(Locale.ROOT)) {
        case "--world", "-w" -> {
          if (index + 1 >= args.length) {
            plugin.messages().send(sender, "general.invalid-world", Map.of("world", ""));
            return new ParsedMetadataFlags(null, false);
          }
          world = findWorldName(args[++index]);
          if (world == null) {
            plugin.messages().send(sender, "general.invalid-world", Map.of("world", args[index]));
            return new ParsedMetadataFlags(null, false);
          }
        }
        default -> {
          plugin.messages().send(sender, "general.unexpected-metadata-arguments");
          return new ParsedMetadataFlags(null, false);
        }
      }
    }
    return new ParsedMetadataFlags(world, true);
  }

  private Optional<Boolean> parseBoolean(final String value) {
    if (value.equalsIgnoreCase("true")) {
      return Optional.of(Boolean.TRUE);
    }
    if (value.equalsIgnoreCase("false")) {
      return Optional.of(Boolean.FALSE);
    }
    return Optional.empty();
  }

  private Integer parseInteger(final String value) {
    try {
      return Integer.parseInt(value);
    } catch (final NumberFormatException ignored) {
      return null;
    }
  }

  private String findWorldName(final String rawWorld) {
    if (rawWorld == null) {
      return null;
    }
    for (final World world : plugin.getServer().getWorlds()) {
      if (world.getName().equalsIgnoreCase(rawWorld)) {
        return world.getName();
      }
    }
    return null;
  }

  private String formatScope(final String world) {
    return world == null ? "(global)" : "(world=" + world + ")";
  }

  private String formatExpiry(final Instant expiresAt) {
    if (expiresAt == null) {
      return "";
    }
    return " | expires=" + Text.formatInstant(expiresAt, plugin.settings().dateTimeFormatter(), plugin.settings().zoneId());
  }

  private boolean noPermission(final CommandSender sender) {
    plugin.messages().send(sender, "general.no-permission");
    return true;
  }

  private boolean hasPermission(final CommandSender sender, final String permission) {
    return sender.hasPermission("fatsanperms.admin") || sender.hasPermission(permission);
  }

  private List<String> completeDebug(final String[] args) {
    if (args.length == 2) {
      return filter(args[1], List.of("player"));
    }
    if (args.length == 3 && args[1].equalsIgnoreCase("player")) {
      return filter(args[2], playerNames());
    }
    return List.of();
  }

  private List<String> completeUser(final String[] args) {
    if (args.length == 2) {
      return filter(args[1], playerNames());
    }
    if (args.length == 3) {
      return filter(args[2], List.of("info", "permission", "parent", "primarygroup", "prefix", "suffix", "role", "meta"));
    }
    if (args.length == 4 && args[2].equalsIgnoreCase("permission")) {
      return filter(args[3], List.of("set", "unset"));
    }
    if (args.length == 4 && args[2].equalsIgnoreCase("parent")) {
      return filter(args[3], List.of("add", "remove"));
    }
    if (args.length == 4 && args[2].equalsIgnoreCase("primarygroup")) {
      return filter(args[3], List.of("set"));
    }
    if (args.length == 4
        && (args[2].equalsIgnoreCase("prefix")
            || args[2].equalsIgnoreCase("suffix")
            || args[2].equalsIgnoreCase("role")
            || args[2].equalsIgnoreCase("meta"))) {
      return filter(args[3], List.of("set", "unset", "clear"));
    }
    if (args.length == 5 && (args[2].equalsIgnoreCase("parent") || args[2].equalsIgnoreCase("primarygroup"))) {
      return filter(args[4], plugin.groupManager().tabCompleteGroupNames());
    }
    if (args.length == 5 && args[2].equalsIgnoreCase("meta")) {
      return filter(args[4], metadataKeys());
    }
    if (args.length == 6 && args[2].equalsIgnoreCase("permission") && args[3].equalsIgnoreCase("set")) {
      return filter(args[5], List.of("true", "false"));
    }
    if (args.length == 6 && args[2].equalsIgnoreCase("permission") && args[3].equalsIgnoreCase("unset")) {
      return filter(args[5], worldNames());
    }
    if (args.length == 7 && args[2].equalsIgnoreCase("permission") && args[3].equalsIgnoreCase("set")) {
      return filter(args[6], worldNames());
    }
    if (isMetadataBranch(args, 2)) {
      return completeMetadataArguments(args);
    }
    return List.of();
  }

  private List<String> completeGroup(final String[] args) {
    if (args.length == 2) {
      final List<String> options = new ArrayList<>();
      options.add("list");
      options.add("create");
      options.add("delete");
      options.addAll(plugin.groupManager().groupNames());
      return filter(args[1], options);
    }
    if (args.length == 3 && args[1].equalsIgnoreCase("delete")) {
      return filter(args[2], plugin.groupManager().tabCompleteGroupNames());
    }
    if (args.length == 3 && plugin.groupManager().group(args[1]) != null) {
      return filter(args[2], List.of("info", "weight", "permission", "parent", "prefix", "suffix", "role", "meta"));
    }
    if (args.length == 4 && args[2].equalsIgnoreCase("weight")) {
      return filter(args[3], List.of("set"));
    }
    if (args.length == 4 && args[2].equalsIgnoreCase("permission")) {
      return filter(args[3], List.of("set", "unset"));
    }
    if (args.length == 4 && args[2].equalsIgnoreCase("parent")) {
      return filter(args[3], List.of("add", "remove"));
    }
    if (args.length == 4
        && (args[2].equalsIgnoreCase("prefix")
            || args[2].equalsIgnoreCase("suffix")
            || args[2].equalsIgnoreCase("role")
            || args[2].equalsIgnoreCase("meta"))) {
      return filter(args[3], List.of("set", "unset", "clear"));
    }
    if (args.length == 5 && args[2].equalsIgnoreCase("parent")) {
      return filter(args[4], plugin.groupManager().tabCompleteGroupNames());
    }
    if (args.length == 5 && args[2].equalsIgnoreCase("meta")) {
      return filter(args[4], metadataKeys());
    }
    if (args.length == 6 && args[2].equalsIgnoreCase("permission") && args[3].equalsIgnoreCase("set")) {
      return filter(args[5], List.of("true", "false"));
    }
    if (args.length == 6 && args[2].equalsIgnoreCase("permission") && args[3].equalsIgnoreCase("unset")) {
      return filter(args[5], worldNames());
    }
    if (args.length == 7 && args[2].equalsIgnoreCase("permission") && args[3].equalsIgnoreCase("set")) {
      return filter(args[6], worldNames());
    }
    if (isMetadataBranch(args, 2)) {
      return completeMetadataArguments(args);
    }
    return List.of();
  }

  private boolean isMetadataBranch(final String[] args, final int branchIndex) {
    if (args.length <= branchIndex + 1) {
      return false;
    }
    final String branch = args[branchIndex].toLowerCase(Locale.ROOT);
    return branch.equals("prefix") || branch.equals("suffix") || branch.equals("role") || branch.equals("meta");
  }

  private List<String> completeMetadataArguments(final String[] args) {
    if (args.length < 2) {
      return List.of();
    }
    final String current = args[args.length - 1];
    final String previous = args.length >= 2 ? args[args.length - 2] : "";
    if (previous.equalsIgnoreCase("--world") || previous.equalsIgnoreCase("-w")) {
      return filter(current, worldNames());
    }
    if (previous.equalsIgnoreCase("--expires")
        || previous.equalsIgnoreCase("--duration")
        || previous.equalsIgnoreCase("--until")
        || previous.equalsIgnoreCase("-e")
        || previous.equalsIgnoreCase("-d")
        || previous.equalsIgnoreCase("-u")) {
      return filter(current, List.of("30m", "12h", "7d", "2026-04-11_20:00"));
    }
    if (current.startsWith("-")) {
      return filter(current, List.of("--world", "--expires"));
    }
    return List.of();
  }

  private Collection<String> playerNames() {
    final TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    plugin.getServer().getOnlinePlayers().stream().map(Player::getName).forEach(names::add);
    plugin.repository().allUsers().stream()
        .map(userRecord -> userRecord.lastKnownName())
        .filter(name -> name != null && !name.isBlank())
        .forEach(names::add);
    return names;
  }

  private Collection<String> worldNames() {
    return plugin.getServer().getWorlds().stream().map(World::getName).sorted().toList();
  }

  private Collection<String> metadataKeys() {
    return List.of("prefix", "suffix", "role");
  }

  private List<String> filter(final String input, final Collection<String> values) {
    final String prefix = input == null ? "" : input.toLowerCase(Locale.ROOT);
    return values.stream()
        .filter(value -> value.toLowerCase(Locale.ROOT).startsWith(prefix))
        .distinct()
        .sorted()
        .toList();
  }

  private record ParsedScope(String world, Instant expiresAt, boolean valid) {}

  private record ParsedMetadataInput(String value, String world, Instant expiresAt, boolean valid) {}

  private record ParsedMetadataFlags(String world, boolean valid) {}
}
