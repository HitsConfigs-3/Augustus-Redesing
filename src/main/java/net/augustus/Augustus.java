package net.augustus;

import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.commands.CommandManager;
import net.augustus.config.ConfigManager;
import net.augustus.cosmetics.MoreCosmeticsBootstrap;
import net.augustus.discord.DiscordRpcManager;
import net.augustus.font.FontManager;
import net.augustus.modules.ModuleManager;
import net.augustus.modules.ModuleRegistry;
import net.augustus.modules.misc.helper.EventWarmupDummyModule;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingDescriptionManager;
import net.augustus.settings.SettingManager;
import net.augustus.settings.SettingNameManager;
import net.augustus.ui.menu.ChangeLogLoader;
import net.augustus.ui.menu.ClientTabManager;
import net.augustus.utils.MinotarAvatarCache;
import net.augustus.utils.MouseWheelTracker;
import net.augustus.utils.PlayerRotationHandler;
import net.augustus.utils.ProtectorManager;
import net.augustus.utils.SystemTrayNotifier;
import net.augustus.utils.TimeHelper;
import net.augustus.utils.file.ClientFileUtil;
import net.augustus.utils.file.ClientPaths;
import net.augustus.utils.network.ProxyEntry;
import net.augustus.utils.rotation.RotationController;
import net.augustus.utils.rotation.YawPitchHelper;
import net.augustus.utils.shader.BackgroundShaderManager;
import net.augustus.viaversion.ViaAugustus;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

public class Augustus {
   public final boolean devMode = false;
   public final boolean betaMode = false;
   private static final Augustus INSTANCE = new Augustus();
   private final String name = "Augustus";
   private final String version = "b4.23.3";
   private final String authors = "E-sound, DasNeueUpdate, EnZaXD";
   private int clientColor = new Color(124, 92, 255).getRGB();
   private final ModuleRegistry moduleRegistry;
   private ModuleManager moduleManager;
   private SettingManager settingManager;
   private CommandManager commandManager;
   private final ClientTabManager clientTabManager;
   private final ChangeLogLoader changeLogLoader;
   private ClickGuiScreen clickGui;
   private ClientPaths clientPaths;
   private BackgroundShaderManager backgroundShaderManager;
   private RotationController rotationController;
   private SettingDescriptionManager settingDescriptionManager;
   private SettingNameManager settingNameManager;
   private ConfigManager configManager;
   private YawPitchHelper yawPitchHelper;
   private ProxyEntry proxy;
   private MouseWheelTracker mouseWheelTracker;
   private final DiscordRpcManager discordRpcManager;
   public boolean firstStart = true;
   private final TimeHelper timeHelper;
   private final ProtectorManager protectorManager;
   private EventWarmupDummyModule eventWarmupDummyModule;
   private boolean configEditingEnabled = true;
   private boolean shuttingDown = false;
   private static boolean initialized = false;

   public static Augustus getInstance() {
      return INSTANCE;
   }

   public Augustus() {
      this.moduleRegistry = new ModuleRegistry();
      this.clientTabManager = new ClientTabManager();
      this.changeLogLoader = new ChangeLogLoader();
      this.discordRpcManager = new DiscordRpcManager();
      this.timeHelper = new TimeHelper();
      this.protectorManager = new ProtectorManager();
   }

   public void preStart() {
   }

   public void start() {
      MoreCosmeticsBootstrap.initialize(1);

      try {
         this.initializeClient();
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   private void initializeClient() throws IOException, InterruptedException {
      if (initialized) {
         return;
      }

      initialized = true;
      net.augustus.utils.file.LegacyConfigMigrator.migrateIfNeeded();
      Setting.notifyListenersOnConfigLoad = true;
      this.yawPitchHelper = new PlayerRotationHandler();
      this.mouseWheelTracker = new MouseWheelTracker();
      this.shuttingDown = false;
      SystemTrayNotifier.init();
      net.augustus.ui.StartupSplashRenderer.advance(0.72F);
      FontManager.initFonts();
      this.protectorManager.init();
      this.rotationController = new RotationController(this.getVersion());
      this.settingManager = new SettingManager();
      this.moduleManager = new ModuleManager();
      this.configManager = new ConfigManager();
      this.moduleManager.initModules();
      net.augustus.ui.StartupSplashRenderer.advance(0.82F);
      this.configManager.initVisualsConfig(this.moduleManager);
      this.settingDescriptionManager = new SettingDescriptionManager();
      this.settingNameManager = new SettingNameManager();
      this.moduleManager.autoDisable.initModuleSettings(this.moduleManager);
      this.commandManager = new CommandManager();
      this.changeLogLoader.loadChangelog();
      this.clientPaths = new ClientPaths();
      ClientPaths.init();
      this.backgroundShaderManager = new BackgroundShaderManager();
      ClientManagers.init();
      this.clickGui = new ClickGuiScreen();
      net.augustus.ui.StartupSplashRenderer.advance(0.90F);
      // Config/description writes can fail on some setups (files locked by another
      // instance, read-only profile, antivirus). A failed write must never abort the
      // whole startup, or the client stays half-initialized on the splash and closes.
      // Each step is isolated so the rest of startup still runs.
      try {
         this.settingDescriptionManager.initialize();
      } catch (Throwable t) {
         t.printStackTrace();
      }
      try {
         this.settingNameManager.initialize();
      } catch (Throwable t) {
         t.printStackTrace();
      }
      try {
         this.clientTabManager.initTabs();
      } catch (Throwable t) {
         t.printStackTrace();
      }
      try {
         this.configManager.loadAll();
      } catch (Throwable t) {
         t.printStackTrace();
      }
      // Every config source has now picked its shader, so this is the one that will actually be drawn:
      // compile exactly that one, off the first menu frame.
      try {
         this.backgroundShaderManager.compileSelected();
      } catch (Throwable t) {
         t.printStackTrace();
      }
      if (this.moduleManager.noDiscordRPC == null || !this.moduleManager.noDiscordRPC.isToggled()) {
         this.discordRpcManager.start();
      }
      net.augustus.irc.IrcManager.getInstance().init();
      if (this.moduleManager.irc != null) {
         this.moduleManager.irc.syncFromConfig();
      }
      net.augustus.ui.StartupSplashRenderer.advance(0.96F);
      this.migrateRenderLoadFromConfigOnce();
      this.migrateLoadKeysFromConfigsOnce();
      MinotarAvatarCache.preloadAccountAvatars();
      // Ctrl+K palette. Registered here so the listener exists before any screen or world is shown.
      net.augustus.events.listeners.SpotlightKeybind.register();
      // Autosave ticker: writes the loaded config back once the user stops editing.
      net.augustus.config.ConfigAutosave.register();

      try {
         ClientFileUtil.extractResource(
            "assets/augustus/sounds/alarm.ogg",
            this.getName().toLowerCase() + "/sounds",
            false
         );
      } catch (Exception e) {
         System.err.println("Failed to save sound");
      }

      CompletableFuture.runAsync(() -> {
         try {
            ViaAugustus.initialize();
         } catch (Throwable e2) {
            e2.printStackTrace();
         }
      });
   }

   private void migrateRenderLoadFromConfigOnce() {
      try {
         java.io.File marker = new java.io.File(
            net.augustus.config.JsonConfigFile.BASE_CONFIG_DIR + java.io.File.separator + "settings",
            ".render_loadfromconfig_migrated"
         );
         if (marker.exists()) {
            return;
         }
         for (Object obj : this.moduleManager.getModules()) {
            if (obj instanceof net.augustus.modules.Module) {
               net.augustus.modules.Module mod = (net.augustus.modules.Module)obj;
               if (mod.getCategorys() == net.augustus.modules.Categorys.RENDER) {
                  mod.setLoadFromConfig(true);
               }
            }
         }
         this.configManager.snapshotAll();
         this.configManager.moduleSettingsConfig.save(true);
         if (marker.getParentFile() != null && !marker.getParentFile().exists()) {
            marker.getParentFile().mkdirs();
         }
         java.nio.file.Files.write(marker.toPath(), "migrated=true\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
      } catch (Throwable t) {
         System.err.println("[OpenAugustus] Failed during one-time Render LoadFromConfig migration:");
         t.printStackTrace();
      }
   }

   /**
    * One-time switch to "configs own their keybinds" (see {@code ConfigFormatV2}).
    *
    * <p>WHY a migration instead of just changing the default: {@code LoadKeysFromConfigs} is a normal setting
    * persisted in {@code settings/Modules_Settings.json}, so every existing install would keep loading its old
    * {@code false} value and the fix would never reach it. This flips it once, persists, and leaves a marker so
    * a user who turns it back off keeps that choice.</p>
    */
   private void migrateLoadKeysFromConfigsOnce() {
      try {
         java.io.File marker = new java.io.File(
            net.augustus.config.JsonConfigFile.BASE_CONFIG_DIR + java.io.File.separator + "settings",
            ".keys_from_configs_migrated"
         );
         if (marker.exists()) {
            return;
         }
         this.moduleManager.clientSettings.loadKeysFromConfigs.setValue(Boolean.TRUE);
         this.configManager.snapshotAll();
         this.configManager.moduleSettingsConfig.save(true);
         if (marker.getParentFile() != null && !marker.getParentFile().exists()) {
            marker.getParentFile().mkdirs();
         }
         java.nio.file.Files.write(marker.toPath(), "migrated=true\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
      } catch (Throwable t) {
         System.err.println("[OpenAugustus] Failed during one-time LoadKeysFromConfigs migration:");
         t.printStackTrace();
      }
   }

   public synchronized void stop() {
      if (this.shuttingDown) {
         return;
      }
      this.shuttingDown = true;

      try {
         if (this.moduleManager != null && this.moduleManager.clickGui != null && this.moduleManager.clickGui.isToggled()) {
            this.moduleManager.clickGui.setToggled(false, false);
         }
      } catch (Throwable ignored) {
      }

      try {
         if (Minecraft.getMinecraft() != null && Minecraft.getMinecraft().getSession() != null) {
            Minecraft.getMinecraft().getSession().updatePlayTime(false);
         }
      } catch (Throwable ignored) {
      }

      try {
         net.augustus.irc.IrcManager.getInstance().shutdown();
      } catch (Throwable ignored) {
      }

      try {
         this.discordRpcManager.shutdown();
      } catch (Throwable ignored) {
      }

      try {
         if (this.configManager != null) {
            this.configManager.saveAllForShutdown();
         }
      } catch (Throwable t) {
         t.printStackTrace();
      }
   }

   public String getName() {
      return this.name;
   }

   /**
    * Brand of this build for the window frame and the splash: "Augustus Redesing".
    *
    * <p>Kept apart from {@link #getName()} on purpose - the bare "Augustus" is the identity every other
    * subsystem prints (buttons, chat prefix, config headers), and renaming it would ripple through all of
    * them. Only the OS-level window title is rebranded.</p>
    */
   public String getDisplayName() {
      return this.name + " Redesing";
   }

   /**
    * OS window title: "Augustus Redesing b4.23.3 - Dream Visuals".
    *
    * <p>The version half is {@code this.version} verbatim - the redesign never rewrites b4.23.3, because
    * that string is what the update checks, the configs and the user's own records key off.</p>
    */
   public String getWindowTitle() {
      return this.getDisplayName() + " " + this.version + " - Dream Visuals";
   }

   public String getVersion() {
      return this.version;
   }

   public String getAuthors() {
      return this.authors;
   }

   public int getClientColor() {
      return this.clientColor;
   }

   public void setClientColor(int color) {
      this.clientColor = color;
   }

   public ModuleManager getModuleManager() {
      return this.moduleManager;
   }

   public SettingManager getSettingManager() {
      return this.settingManager;
   }

   public CommandManager getCommandManager() {
      return this.commandManager;
   }

   public ClientPaths getClientPaths() {
      return this.clientPaths;
   }

   public BackgroundShaderManager getBackgroundShaderManager() {
      return this.backgroundShaderManager;
   }

   public YawPitchHelper getYawPitchHelper() {
      return this.yawPitchHelper;
   }

   public ModuleRegistry getModuleRegistry() {
      return this.moduleRegistry;
   }

   public ClickGuiScreen getClickGui() {
      return this.clickGui;
   }

   public MouseWheelTracker getMouseWheelTracker() {
      return this.mouseWheelTracker;
   }

   public DiscordRpcManager getDiscordRpcManager() {
      return this.discordRpcManager;
   }

   public RotationController getRotationController() {
      return this.rotationController;
   }

   public void setBackgroundShaderManager(BackgroundShaderManager backgroundShaderManager) {
      this.backgroundShaderManager = backgroundShaderManager;
   }

   public void setMouseWheelTracker(MouseWheelTracker mouseWheelTracker) {
      this.mouseWheelTracker = mouseWheelTracker;
   }

   public TimeHelper getTimeHelper() {
      return this.timeHelper;
   }

   public ClientTabManager getClientTabManager() {
      return this.clientTabManager;
   }

   public ChangeLogLoader getChangeLogLoader() {
      return this.changeLogLoader;
   }

   public static byte[] readAllBytes(InputStream in, int initialCapacity, long unused) throws IOException {
      int maxArraySize = 2147483639;
      int capacity = initialCapacity;
      byte[] bytes = new byte[initialCapacity];
      int offset = 0;

      while (true) {
         int read;
         while ((read = in.read(bytes, offset, capacity - offset)) > 0) {
            offset += read;
         }

         if (read < 0 || (read = in.read()) < 0) {
            return capacity == offset ? bytes : Arrays.copyOf(bytes, offset);
         }

         if (capacity <= maxArraySize - capacity) {
            capacity = Math.max(capacity << 1, 8192);
         } else {
            if (capacity == maxArraySize) {
               throw new OutOfMemoryError("Required array size too large");
            }
            capacity = maxArraySize;
         }

         bytes = Arrays.copyOf(bytes, capacity);
         bytes[offset++] = (byte)read;
      }
   }

   public ProtectorManager getProtectorManager() {
      return this.protectorManager;
   }

   public String getUsername() {
      Minecraft mc = Minecraft.getMinecraft();
      return mc != null && mc.getSession() != null ? mc.getSession().getUsername() : "Player";
   }

   public ProxyEntry getProxy() {
      return this.proxy;
   }

   public synchronized void setProxy(ProxyEntry proxyEntry) {
      this.proxy = proxyEntry;
   }

   public void setYawPitchHelper(PlayerRotationHandler playerRotationHandler) {
      this.yawPitchHelper = playerRotationHandler;
   }

   public SettingDescriptionManager getSettingDescriptionManager() {
      return this.settingDescriptionManager;
   }

   public SettingNameManager getSettingNameManager() {
      return this.settingNameManager;
   }

   public ConfigManager getConfigManager() {
      return this.configManager;
   }

   public EventWarmupDummyModule getEventWarmupDummyModule() {
      return this.eventWarmupDummyModule;
   }

   public void setEventWarmupDummyModule(EventWarmupDummyModule event) {
      this.eventWarmupDummyModule = event;
   }

   public boolean isConfigEditingEnabled() {
      return this.configEditingEnabled;
   }

   public void setConfigEditingEnabled(boolean enabled) {
      this.configEditingEnabled = enabled;
   }
}
