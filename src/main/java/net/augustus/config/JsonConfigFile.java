package net.augustus.config;

import net.augustus.Augustus;
import net.augustus.utils.UnaryFunction;
import net.augustus.utils.file.ClientFileUtil;
import com.google.common.collect.Lists;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public abstract class JsonConfigFile implements NamedConfigComponent {
   public static final String BASE_CONFIG_DIR;
   /** Minimum spacing between automatic recovery backups so a save burst never floods the disk. */
   private static final long BACKUP_MIN_GAP_MS = 60000L;
   private boolean loaded;
   public final JsonFileStorageHandler storageHandler;
   private JsonElement cachedJson = null;
   /** Serialized content of the last successful write, used to skip no-op saves. */
   private String lastWrittenJson;

   public String getBackupDirectory() {
      return new StringBuilder().append(BASE_CONFIG_DIR).append(File.separator).append(this.getSubDirectory())
         .append(File.separator)
         .append("backups")
         .append(File.separator)
         .append(this.getName())
         .toString();
   }

   private void pruneOldBackups(List list, File file) {
      if (list.size() > 10) {
         ((List)(list.stream().sorted().limit((long)(list.size() - 10)).collect(Collectors.toList()))).forEach(obj -> deleteBackupFile(file, (Long)obj));
      }
   }

   public abstract String getSubDirectory();

   private static void deleteBackupFile(File file, Long val) {
      File target = new File(file, val + ".json");
      // Auto-generated recovery copies are pruned hard so the OS recycle bin is never used for them.
      if (target.exists() && !target.delete()) {
         ClientFileUtil.moveToTrashOrDelete(target);
      }
   }

   private void writeBackup(JsonElement elem) {
      if (!this.isBackupEnabled()) {
         return;
      }
      File file = new File(this.getBackupDirectory());
      File[] files = file.listFiles(file2 -> file2.getName().endsWith(".json"));
      long now = System.currentTimeMillis();
      long newest = 0L;
      if (files != null) {
         List stamps = this.parseBackupTimestamps(Lists.newArrayList(files));
         for (Object o : stamps) {
            long t = ((Long)o).longValue();
            if (t > newest) {
               newest = t;
            }
         }
         this.pruneOldBackups(stamps, file);
      }
      // Rate-limit recovery snapshots: the main file is still written on every change, but a recovery
      // backup is only taken once per minute so editing a slider does not create hundreds of files.
      if (newest > 0L && now - newest < BACKUP_MIN_GAP_MS) {
         return;
      }
      File file3 = new File(this.getBackupDirectory(), now + ".json");
      this.storageHandler.write(file3, elem, this.getPrettyGson());
   }

   private List parseBackupTimestamps(List list) {
      return ((List<File>)list).stream()
         .map(File::getName)
         .filter(str -> {
            return str.length() >= 7 && str.endsWith(".json");
         })
         .map(str2 -> str2.substring(0, str2.length() - 5))
         .filter(str3 -> str3.chars().allMatch(Character::isDigit))
         .map(Long::parseLong)
         .collect(Collectors.toList());
   }

   public boolean isAutoManaged() {
      return true;
   }

   public void setCachedJson(JsonElement elem) {
      this.cachedJson = elem;
   }

   public abstract Class getJsonType();

   public boolean isBackupEnabled() {
      return true;
   }

   public Gson getPrettyGson() {
      return GsonConstants.PRETTY_GSON;
   }

   static {
      BASE_CONFIG_DIR = ClientFileUtil.WORKING_DIR + Augustus.getInstance().getName().toLowerCase(Locale.ROOT);
   }

   public String getDirectoryPath() {
      return new StringBuilder().append(BASE_CONFIG_DIR).append(File.separator).append(this.getSubDirectory()).toString();
   }

   public void captureSnapshot() {
      this.cachedJson = this.serialize();
   }

   public JsonConfigFile(UnaryFunction unaryFunction, UnaryFunction unaryFunction2) {
      this.loaded = false;
      this.storageHandler = new JsonFileStorageHandler(unaryFunction, unaryFunction2);
      ConfigManager.CONFIG_FILES.add(this);
   }

   public JsonElement getCachedJson() {
      return this.cachedJson;
   }

   public void writeJsonFile(File file, JsonElement elem) {
      this.storageHandler.write(file, elem, this.getPrettyGson());
   }

   public JsonElement readJsonFile(File file) {
      return this.storageHandler.read(file, this.getPrettyGson(), this.getJsonType(), () -> this.loadLatestBackup());
   }

   public void load() {
      File file = new File(this.getFilePath());
      if (!file.exists()) {
         JsonElement elem = this.loadLatestBackup();
         if (elem != null) {
            this.deserialize(elem);
            this.loaded = true;
            return;
         }

         this.save(true);
      }

      JsonElement elem2 = this.readJsonFile(file);
      if (this.markLoadedEvenIfEmpty()) {
         this.loaded = true;
      }

      if (elem2 != null) {
         this.deserialize(elem2);
         this.loaded = true;
      }
   }

   public void save() {
      this.save(false);
   }

   public abstract void deserialize(JsonElement elem);

   public String getFilePath() {
      return this.getDirectoryPath() + File.separator + this.getName() + ".json";
   }

   public boolean alwaysReserializeOnSave() {
      return false;
   }

   public JsonConfigFile() {
      this(null, null);
   }

   private JsonElement loadLatestBackup() {
      if (!this.isBackupEnabled()) {
         return null;
      } else {
         File file = new File(this.getBackupDirectory());
         File[] files = file.listFiles(file2 -> file2.getName().endsWith(".json"));
         if (files != null) {
            ArrayList list2 = Lists.newArrayList(files);
            List list3 = this.parseBackupTimestamps(list2);
            Collections.sort(list3);
            Collections.reverse(list3);

            for (long l : (Iterable<Long>)(list3)) {
               File file3 = new File(file, l + ".json");
               if (file3.exists()) {
                  JsonFileStorageHandler storageHandler2 = this.storageHandler;
                  Class jsonType = this.getJsonType();
                  JsonElement elem = storageHandler2.read(file3, this.getPrettyGson(), jsonType);
                  if (!this.storageHandler.isEmpty(elem) && elem != null) {
                     return elem;
                  }
               }
            }
         }

         return null;
      }
   }

   public void save(boolean flag) {
      if (flag || this.loaded) {
         if (this.cachedJson == null || this.alwaysReserializeOnSave()) {
            this.captureSnapshot();
         }

         JsonElement cachedJson2 = this.cachedJson;
         if (cachedJson2 != null) {
            // Skip no-op saves: repeated identical writes churned the file and burned backup slots.
            String json = this.getPrettyGson().toJson(cachedJson2);
            File target = new File(this.getFilePath());
            if (json.equals(this.lastWrittenJson) && target.exists()) {
               return;
            }
            this.lastWrittenJson = json;
            this.writeJsonFile(target, cachedJson2);
            this.writeBackup(cachedJson2);
         }
      }
   }

   public void writeSnapshot(JsonElement snapshot) {
      if (snapshot != null) {
         this.writeJsonFile(new File(this.getFilePath()), snapshot);
      }
   }

   public boolean markLoadedEvenIfEmpty() {
      return false;
   }

   public abstract JsonElement serialize();

}
