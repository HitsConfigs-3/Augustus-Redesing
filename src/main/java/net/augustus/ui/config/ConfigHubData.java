package net.augustus.ui.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.augustus.config.ConfigFormatV2;
import net.augustus.config.ModuleConfigStorage;

/** Local metadata is kept outside the shared config document. */
final class ConfigHubData {
   private final Path favoritesFile;
   private final Set<String> favorites = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

   ConfigHubData() {
      favoritesFile = null;
   }

   ConfigHubData(Path settings) throws IOException {
      favoritesFile = settings.resolve("favorite-configs.txt");
      if (Files.isRegularFile(favoritesFile)) {
         favorites.addAll(Files.readAllLines(favoritesFile, StandardCharsets.UTF_8));
      }
   }

   boolean favorite(String name) {
      return favorites.contains(name);
   }

   void toggleFavorite(String name) throws IOException {
      if (favoritesFile == null) throw new IOException("Favorites are unavailable");
      Set<String> next = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      next.addAll(favorites);
      if (!next.remove(name)) next.add(name);
      Files.createDirectories(favoritesFile.getParent());
      Path tmp = Files.createTempFile(favoritesFile.getParent(), "favorites-", ".tmp");
      try {
         Files.write(tmp, next, StandardCharsets.UTF_8);
         Files.move(tmp, favoritesFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         favorites.clear();
         favorites.addAll(next);
      } finally {
         Files.deleteIfExists(tmp);
      }
   }

   static List<Long> history(Path configs, String name) throws IOException {
      Path directory = configs.resolve("backups").resolve(name);
      List<Long> stamps = new ArrayList<>();
      if (Files.notExists(directory)) return stamps;
      try (Stream<Path> entries = Files.list(directory)) {
         entries.filter(Files::isRegularFile).forEach(file -> {
            String filename = file.getFileName().toString();
            if (filename.matches("[0-9]{1,17}\\.json")) {
               stamps.add(Long.valueOf(filename.substring(0, filename.length() - 5)));
            }
         });
      }
      stamps.sort(Collections.reverseOrder());
      return stamps;
   }

   static JsonObject read(ModuleConfigStorage storage, String name, Long stamp) {
      JsonObject document = stamp == null ? storage.readConfigJson("configs", name)
         : storage.readConfigJson("configs/backups/" + name, stamp.toString());
      modules(document);
      return document;
   }

   static JsonObject modules(JsonObject document) {
      if (document == null) throw new IllegalArgumentException("Cannot read this profile.");
      JsonElement section = document.get("Configuration");
      JsonObject modules = section == null ? document : section.isJsonObject() ? section.getAsJsonObject() : null;
      if (!ConfigFormatV2.looksLikeFlatModuleMap(modules)) {
         throw new IllegalArgumentException("No recognizable module settings in this profile.");
      }
      return modules;
   }

   static final class Change {
      final String label;
      final String values;

      Change(String label, String values) {
         this.label = label;
         this.values = values;
      }
   }

   static List<Change> compare(JsonObject live, JsonObject saved) {
      List<Change> changes = new ArrayList<>();
      for (String module : keys(live, saved)) {
         if ("Config_Header".equals(module)) continue;
         JsonElement left = live.get(module);
         JsonElement right = saved.get(module);
         if (left == null || right == null || !left.isJsonObject() || !right.isJsonObject()) {
            if (!java.util.Objects.equals(left, right)) {
               changes.add(new Change(module, left == null ? "Only in saved profile" : right == null ? "Only in use" : "Different module format"));
            }
            continue;
         }
         JsonObject current = left.getAsJsonObject();
         JsonObject target = right.getAsJsonObject();
         for (String setting : keys(current, target)) {
            JsonElement a = current.get(setting);
            JsonElement b = target.get(setting);
            if (java.util.Objects.equals(a, b)) continue;
            String label = "M_T".equals(setting) ? "Enabled" : "M_K".equals(setting) ? "Keybind" : setting;
            String before = value(a);
            String after = value(b);
            changes.add(new Change(module + " / " + label, before.equals(after) ? "Values differ" : before + "  →  " + after));
         }
      }
      return changes;
   }

   private static Set<String> keys(JsonObject left, JsonObject right) {
      Set<String> names = new TreeSet<>();
      left.entrySet().forEach(e -> names.add(e.getKey()));
      right.entrySet().forEach(e -> names.add(e.getKey()));
      return names;
   }

   private static String value(JsonElement entry) {
      if (entry == null || entry.isJsonNull()) return "Not set";
      if (entry.isJsonObject() && entry.getAsJsonObject().entrySet().size() == 1) {
         entry = entry.getAsJsonObject().entrySet().iterator().next().getValue();
      }
      if (!entry.isJsonPrimitive()) return "Multiple values";
      String value = entry.getAsString().replace('\n', ' ').replace('\r', ' ');
      return value.length() > 70 ? value.substring(0, 69) + "…" : value;
   }
}
