package net.augustus.config;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.augustus.modules.ModuleManager;

public class ConfigManager {
   public static final ArrayList CONFIG_FILES = new ArrayList();
   private final Object ioLock = new Object();
   private volatile boolean shuttingDown = false;
   private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "OpenAugustus-ConfigSaver");
      t.setDaemon(true);
      return t;
   });
   public final ModuleSettingsConfigSection moduleSettingsConfig;
   public final AccountConfigStorage accountConfig;
   public final ProxyConfigStorage proxyConfig;
   public final ClientSettingsConfigFile clientSettingsConfig;
   public final ModuleConfigStorage moduleConfigStorage;
   public final net.augustus.irc.IrcConfigFile ircConfig;
   public VisualsConfigFile visualsConfig;

   public ConfigManager() {
      super();
      this.moduleSettingsConfig = new ModuleSettingsConfigSection();
      this.moduleConfigStorage = new ModuleConfigStorage();
      this.proxyConfig = new ProxyConfigStorage();
      this.accountConfig = new AccountConfigStorage();
      this.clientSettingsConfig = new ClientSettingsConfigFile();
      this.ircConfig = net.augustus.irc.IrcManager.getInstance().getConfig();
   }

   public void initVisualsConfig(ModuleManager moduleManager) {
      if (this.visualsConfig == null && moduleManager != null) {
         this.visualsConfig = new VisualsConfigFile(moduleManager);
      }
   }

   public void saveVisuals() {
      if (this.visualsConfig != null) {
         this.visualsConfig.saveNowInternal();
      } else {
         VisualsConfigFile.saveNow();
      }
   }

   public void loadAll() {
      ((List<JsonConfigFile>)CONFIG_FILES).forEach((JsonConfigFile jsonConfigFile) -> {
         if (jsonConfigFile.isAutoManaged()) {
            jsonConfigFile.load();
         }
      });
   }

   public void saveAll() {
      synchronized (this.ioLock) {
         ((List<JsonConfigFile>)CONFIG_FILES).forEach((JsonConfigFile jsonConfigFile) -> saveConfigFile(jsonConfigFile));
      }
   }

   public void saveAllForShutdown() {
      // Flush pending config edits first: once shuttingDown is set, the async path stops writing.
      ConfigAutosave.flush(false);
      this.shuttingDown = true;
      this.saveAll();
   }

   public void saveAllAsync() {
      if (this.shuttingDown) {
         return;
      }

      Map<JsonConfigFile, JsonElement> snapshots = new LinkedHashMap<>();
      // Serializing a config re-applies some property values, which would mark the active config dirty again:
      // suspend the autosave while snapshots are taken so its own housekeeping never triggers a write.
      ConfigAutosave.suspend();
      try {
         for (JsonConfigFile jsonConfigFile : (List<JsonConfigFile>)CONFIG_FILES) {
            if (jsonConfigFile.isAutoManaged()) {
               jsonConfigFile.captureSnapshot();
               JsonElement snapshot = jsonConfigFile.getCachedJson();
               if (snapshot != null) {
                  snapshots.put(jsonConfigFile, snapshot);
               }
            }
         }
      } finally {
         ConfigAutosave.resume();
      }

      if (snapshots.isEmpty()) {
         return;
      }

      this.saveExecutor.execute(() -> {
         synchronized (this.ioLock) {
            if (this.shuttingDown) {
               return;
            }
            for (Map.Entry<JsonConfigFile, JsonElement> entry : snapshots.entrySet()) {
               try {
                  entry.getKey().writeSnapshot(entry.getValue());
               } catch (Throwable t) {
                  t.printStackTrace();
               }
            }
         }
      });
   }

   private static void saveConfigFile(JsonConfigFile jsonConfigFile) {
      if (jsonConfigFile.isAutoManaged()) {
         jsonConfigFile.save(true);
      }
   }

   public void snapshotAll() {
      ((List<JsonConfigFile>)CONFIG_FILES).forEach((JsonConfigFile jsonConfigFile) -> snapshotConfigFile(jsonConfigFile));
   }

   private static void snapshotConfigFile(JsonConfigFile jsonConfigFile) {
      if (jsonConfigFile.isAutoManaged()) {
         jsonConfigFile.captureSnapshot();
      }
   }

}
