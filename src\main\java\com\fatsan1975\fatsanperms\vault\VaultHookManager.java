package com.fatsan1975.fatsanperms.vault;

import com.fatsan1975.fatsanperms.service.GroupManager;
import com.fatsan1975.fatsanperms.service.PermissionResolver;
import com.fatsan1975.fatsanperms.service.PlayerAttachmentManager;
import com.fatsan1975.fatsanperms.service.TransientPermissionStore;
import com.fatsan1975.fatsanperms.service.UserManager;
import java.lang.reflect.Constructor;
import java.util.logging.Level;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.ServicePriority;

public final class VaultHookManager {
  private static final String VAULT_PLUGIN_NAME = "Vault";
  private static final String VAULT_CHAT_CLASS = "net.milkbowl.vault.chat.Chat";
  private static final String VAULT_PERMISSION_CLASS = "net.milkbowl.vault.permission.Permission";
  private static final String PERMISSION_PROVIDER_CLASS =
      "com.fatsan1975.fatsanperms.vault.VaultPermissionProvider";
  private static final String CHAT_PROVIDER_CLASS =
      "com.fatsan1975.fatsanperms.vault.VaultChatProvider";

  private final Plugin plugin;
  private final Server server;
  private final UserManager userManager;
  private final GroupManager groupManager;
  private final PermissionResolver permissionResolver;
  private final TransientPermissionStore transientPermissionStore;
  private final PlayerAttachmentManager attachmentManager;
  private Object permissionProviderInstance;
  private Object chatProviderInstance;

  public VaultHookManager(
      final Plugin plugin,
      final UserManager userManager,
      final GroupManager groupManager,
      final PermissionResolver permissionResolver,
      final TransientPermissionStore transientPermissionStore,
      final PlayerAttachmentManager attachmentManager) {
    this.plugin = plugin;
    this.server = plugin.getServer();
    this.userManager = userManager;
    this.groupManager = groupManager;
    this.permissionResolver = permissionResolver;
    this.transientPermissionStore = transientPermissionStore;
    this.attachmentManager = attachmentManager;
  }

  public boolean registerIfAvailable() {
    if (server.getPluginManager().getPlugin(VAULT_PLUGIN_NAME) == null) {
      return false;
    }
    registerPermissionIfAvailable();
    registerChatIfAvailable();
    return permissionProviderInstance != null;
  }

  private boolean registerPermissionIfAvailable() {
    if (permissionProviderInstance != null) {
      return true;
    }
    try {
      final Class<?> serviceClass = Class.forName(VAULT_PERMISSION_CLASS);
      final Class<?> providerClass = Class.forName(PERMISSION_PROVIDER_CLASS);
      final Constructor<?> constructor =
          providerClass.getConstructor(
              Plugin.class,
              UserManager.class,
              GroupManager.class,
              PermissionResolver.class,
              TransientPermissionStore.class,
              PlayerAttachmentManager.class);
      permissionProviderInstance =
          constructor.newInstance(
              plugin,
              userManager,
              groupManager,
              permissionResolver,
              transientPermissionStore,
              attachmentManager);
      @SuppressWarnings({"unchecked", "rawtypes"})
      final Class serviceType = serviceClass;
      server.getServicesManager().register(serviceType, permissionProviderInstance, plugin, ServicePriority.High);
      return true;
    } catch (final ReflectiveOperationException ex) {
      plugin.getLogger().log(Level.SEVERE, "Failed to register Vault permission provider", ex);
      permissionProviderInstance = null;
      return false;
    }
  }

  private boolean registerChatIfAvailable() {
    if (chatProviderInstance != null) {
      return true;
    }
    if (permissionProviderInstance == null && !registerPermissionIfAvailable()) {
      return false;
    }
    try {
      final Class<?> permissionServiceClass = Class.forName(VAULT_PERMISSION_CLASS);
      final Class<?> serviceClass = Class.forName(VAULT_CHAT_CLASS);
      final Class<?> providerClass = Class.forName(CHAT_PROVIDER_CLASS);
      final Constructor<?> constructor =
          providerClass.getConstructor(
              Plugin.class, permissionServiceClass, UserManager.class, GroupManager.class, PermissionResolver.class);
      chatProviderInstance =
          constructor.newInstance(
              plugin, permissionProviderInstance, userManager, groupManager, permissionResolver);
      @SuppressWarnings({"unchecked", "rawtypes"})
      final Class serviceType = serviceClass;
      server.getServicesManager().register(serviceType, chatProviderInstance, plugin, ServicePriority.High);
      return true;
    } catch (final ReflectiveOperationException ex) {
      plugin.getLogger().log(Level.SEVERE, "Failed to register Vault chat provider", ex);
      chatProviderInstance = null;
      return false;
    }
  }

  public void unregister() {
    unregisterService(VAULT_PERMISSION_CLASS, permissionProviderInstance, "permission");
    unregisterService(VAULT_CHAT_CLASS, chatProviderInstance, "chat");
    permissionProviderInstance = null;
    chatProviderInstance = null;
  }

  public boolean isRegistered() {
    return permissionProviderInstance != null;
  }

  public boolean isChatRegistered() {
    return chatProviderInstance != null;
  }

  private void unregisterService(final String serviceClassName, final Object providerInstance, final String serviceName) {
    if (providerInstance == null) {
      return;
    }
    try {
      @SuppressWarnings("unchecked")
      final Class<Object> serviceClass = (Class<Object>) Class.forName(serviceClassName);
      server.getServicesManager().unregister(serviceClass, serviceClass.cast(providerInstance));
    } catch (final ReflectiveOperationException ex) {
      plugin.getLogger().log(Level.WARNING, "Failed to unregister Vault " + serviceName + " provider cleanly", ex);
    }
  }
}
