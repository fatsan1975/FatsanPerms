package com.fatsan1975.fatsanperms;

import com.fatsan1975.fatsanperms.command.FpCommand;
import com.fatsan1975.fatsanperms.config.ConfigService;
import com.fatsan1975.fatsanperms.config.MessageService;
import com.fatsan1975.fatsanperms.config.PluginSettings;
import com.fatsan1975.fatsanperms.listener.PermissionExpansionListener;
import com.fatsan1975.fatsanperms.listener.PlayerLifecycleListener;
import com.fatsan1975.fatsanperms.placeholder.PlaceholderHookManager;
import com.fatsan1975.fatsanperms.platform.PaperFoliaSchedulerFacade;
import com.fatsan1975.fatsanperms.platform.SchedulerFacade;
import com.fatsan1975.fatsanperms.service.ExpirationManager;
import com.fatsan1975.fatsanperms.service.GroupManager;
import com.fatsan1975.fatsanperms.service.PermissionRepository;
import com.fatsan1975.fatsanperms.service.PermissionResolver;
import com.fatsan1975.fatsanperms.service.PermissionUniverse;
import com.fatsan1975.fatsanperms.service.PersistenceCoordinator;
import com.fatsan1975.fatsanperms.service.PlayerAttachmentManager;
import com.fatsan1975.fatsanperms.service.ResolutionCacheManager;
import com.fatsan1975.fatsanperms.service.TransientPermissionStore;
import com.fatsan1975.fatsanperms.service.UserManager;
import com.fatsan1975.fatsanperms.storage.LoadedData;
import com.fatsan1975.fatsanperms.storage.YamlDataStore;
import com.fatsan1975.fatsanperms.util.Text;
import com.fatsan1975.fatsanperms.vault.VaultHookManager;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class FatsanPermsPlugin extends JavaPlugin {
  private ConfigService configService;
  private MessageService messageService;
  private PluginSettings settings;
  private SchedulerFacade scheduler;
  private YamlDataStore dataStore;
  private PermissionRepository repository;
  private ResolutionCacheManager cacheManager;
  private TransientPermissionStore transientPermissionStore;
  private PermissionResolver permissionResolver;
  private PermissionUniverse permissionUniverse;
  private PersistenceCoordinator persistenceCoordinator;
  private PlayerAttachmentManager attachmentManager;
  private UserManager userManager;
  private GroupManager groupManager;
  private ExpirationManager expirationManager;
  private VaultHookManager vaultHookManager;
  private PlaceholderHookManager placeholderHookManager;

  @Override
  public void onEnable() {
    try {
      bootstrap();
      getLogger().info(
          "FatsanPerms enabled on "
              + scheduler.platformType()
              + " with default group '"
              + settings.defaultGroup()
              + "'.");
    } catch (final Exception ex) {
      getLogger().log(Level.SEVERE, "Failed to enable FatsanPerms", ex);
      getServer().getPluginManager().disablePlugin(this);
    }
  }

  @Override
  public void onDisable() {
    if (expirationManager != null) {
      expirationManager.stop();
    }
    if (vaultHookManager != null) {
      vaultHookManager.unregister();
    }
    if (placeholderHookManager != null) {
      placeholderHookManager.unregister();
    }
    if (persistenceCoordinator != null) {
      persistenceCoordinator.flushSync();
    }
    if (attachmentManager != null) {
      attachmentManager.removeAllAttachmentsOnDisable();
    }
    if (transientPermissionStore != null) {
      transientPermissionStore.clearAll();
    }
    getServer().getServicesManager().unregisterAll(this);
    getLogger().info("FatsanPerms disabled.");
  }

  public void reloadPluginState() {
    this.settings = configService.loadSettings();
    messageService.reload(settings);
    persistenceCoordinator.updateSettings(settings);
    try {
      final LoadedData loadedData = dataStore.loadAll();
      repository.load(loadedData);
    } catch (final java.io.IOException ex) {
      getLogger().log(Level.SEVERE, "Failed to reload group/user data from disk", ex);
    }
    permissionUniverse.refresh();
    ensureDefaultGroupExists();
    cacheManager.invalidateAll();
    expirationManager.start(settings);
    attachmentManager.refreshAllOnline();
    vaultHookManager.registerIfAvailable();
    placeholderHookManager.registerIfAvailable();
  }

  public void exportSummary(final org.bukkit.command.CommandSender sender) {
    scheduler.runAsync(
        () -> {
          try {
            final String content = buildSummaryExport();
            final String fileName =
                "summary-"
                    + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
                        .format(LocalDateTime.now(ZoneId.systemDefault()))
                    + ".txt";
            final Path outputPath =
                dataStore.writeSummary(settings.exportDirectory(), fileName, content).toAbsolutePath();
            scheduler.runForSender(
                sender,
                () ->
                    messageService.send(
                        sender,
                        "general.export-complete",
                        Map.of("file", outputPath.toString())));
          } catch (final IOException ex) {
            getLogger().log(Level.SEVERE, "Failed to export FatsanPerms summary", ex);
            scheduler.runForSender(sender, () -> messageService.send(sender, "general.export-failed"));
          }
        });
  }

  public void debugLog(final String message) {
    if (settings != null && settings.debugLogging()) {
      getLogger().info("[debug] " + message);
    }
  }

  public MessageService messages() {
    return messageService;
  }

  public PluginSettings settings() {
    return settings;
  }

  public SchedulerFacade scheduler() {
    return scheduler;
  }

  public PermissionRepository repository() {
    return repository;
  }

  public PermissionResolver resolver() {
    return permissionResolver;
  }

  public PermissionUniverse permissionUniverse() {
    return permissionUniverse;
  }

  public PlayerAttachmentManager attachmentManager() {
    return attachmentManager;
  }

  public UserManager userManager() {
    return userManager;
  }

  public GroupManager groupManager() {
    return groupManager;
  }

  public VaultHookManager vaultHookManager() {
    return vaultHookManager;
  }

  public PlaceholderHookManager placeholderHookManager() {
    return placeholderHookManager;
  }

  private void bootstrap() throws IOException {
    this.configService = new ConfigService(this);
    this.settings = configService.loadSettings();
    this.messageService = new MessageService(this);
    messageService.reload(settings);

    this.scheduler = new PaperFoliaSchedulerFacade(this);
    this.dataStore = new YamlDataStore(getDataFolder().toPath(), getLogger());
    this.repository = new PermissionRepository();
    final LoadedData loadedData = dataStore.loadAll();
    repository.load(loadedData);

    this.cacheManager = new ResolutionCacheManager();
    this.transientPermissionStore = new TransientPermissionStore();
    this.permissionResolver =
        new PermissionResolver(repository, cacheManager, transientPermissionStore, () -> settings.defaultGroup());
    this.permissionUniverse = new PermissionUniverse(getServer().getPluginManager());
    permissionUniverse.refresh();

    this.persistenceCoordinator = new PersistenceCoordinator(scheduler, dataStore, settings, getLogger());
    this.attachmentManager =
        new PlayerAttachmentManager(this, scheduler, permissionResolver, permissionUniverse);
    this.userManager =
        new UserManager(
            getServer(),
            repository,
            persistenceCoordinator,
            cacheManager,
            attachmentManager,
            () -> settings.defaultGroup());
    this.groupManager =
        new GroupManager(
            repository,
            persistenceCoordinator,
            cacheManager,
            attachmentManager,
            permissionResolver,
            () -> settings.defaultGroup());
    this.expirationManager = new ExpirationManager(scheduler, userManager, groupManager);
    this.vaultHookManager =
        new VaultHookManager(
            this,
            userManager,
            groupManager,
            permissionResolver,
            transientPermissionStore,
            attachmentManager);
    this.placeholderHookManager = new PlaceholderHookManager(this);

    ensureDefaultGroupExists();
    registerCommand();
    registerListeners();
    vaultHookManager.registerIfAvailable();
    placeholderHookManager.registerIfAvailable();
    expirationManager.start(settings);
    attachmentManager.refreshAllOnline();
  }

  private void ensureDefaultGroupExists() {
    if (repository.group(settings.defaultGroup()).isEmpty()) {
      groupManager.createGroup(settings.defaultGroup());
    }
  }

  private void registerCommand() {
    final PluginCommand command = Objects.requireNonNull(getCommand("fp"), "fp");
    final FpCommand executor = new FpCommand(this);
    command.setExecutor(executor);
    command.setTabCompleter(executor);
  }

  private void registerListeners() {
    getServer()
        .getPluginManager()
        .registerEvents(new PlayerLifecycleListener(this), this);
    getServer()
        .getPluginManager()
        .registerEvents(new PermissionExpansionListener(this), this);
  }

  private String buildSummaryExport() {
    final StringBuilder builder = new StringBuilder();
    builder.append("FatsanPerms Summary").append(System.lineSeparator());
    builder.append("Version: ").append(getPluginMeta().getVersion()).append(System.lineSeparator());
    builder.append("Platform: ").append(scheduler.platformType()).append(System.lineSeparator());
    builder.append("Vault registered: ").append(vaultHookManager.isRegistered()).append(System.lineSeparator());
    builder.append("Vault chat registered: ").append(vaultHookManager.isChatRegistered()).append(System.lineSeparator());
    builder.append("PlaceholderAPI registered: ").append(placeholderHookManager.isRegistered()).append(System.lineSeparator());
    builder.append("Default group: ").append(settings.defaultGroup()).append(System.lineSeparator());
    builder.append(System.lineSeparator());

    builder.append("Groups").append(System.lineSeparator());
    for (final String groupName : groupManager.groupNames()) {
      final var groupRecord = groupManager.group(groupName);
      builder.append("- ").append(groupName);
      builder.append(" | weight=").append(groupRecord.weight());
      builder.append(" | parents=").append(Text.formatCollection(groupRecord.parents()));
      builder.append(" | permissions=").append(groupRecord.permissions().size());
      builder.append(" | metadata=").append(groupRecord.metadata().size());
      builder.append(System.lineSeparator());
    }

    builder.append(System.lineSeparator());
    builder.append("Users").append(System.lineSeparator());
    for (final var userRecord : repository.allUsers()) {
      final var resolved = permissionResolver.resolveUser(userRecord.uuid(), null);
      final Map<String, String> row = new LinkedHashMap<>();
      row.put("name", userRecord.lastKnownName() == null ? userRecord.uuid().toString() : userRecord.lastKnownName());
      row.put("uuid", userRecord.uuid().toString());
      row.put("primary", resolved.primaryGroup());
      row.put("groups", Text.formatCollection(resolved.effectiveGroups()));
      row.put("permissions", Integer.toString(userRecord.permissions().size()));
      row.put("metadata", Integer.toString(userRecord.metadata().size()));
      builder
          .append("- ")
          .append(row.get("name"))
          .append(" | uuid=")
          .append(row.get("uuid"))
          .append(" | primary=")
          .append(row.get("primary"))
          .append(" | groups=")
          .append(row.get("groups"))
          .append(" | direct-permissions=")
          .append(row.get("permissions"))
          .append(" | metadata=")
          .append(row.get("metadata"))
          .append(System.lineSeparator());
    }

    return builder.toString();
  }
}
