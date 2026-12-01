package net.augustus.ui.spotlight;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.LinkedHashSet;
import java.util.Set;

import net.augustus.utils.file.ClientPaths;

/**
 * The modules the player marked as favorites, i.e. the store behind the palette's "Favorites" pill.
 *
 * <h3>Why a file of its own and not the module manager</h3>
 * <p>A favorite is a property of the palette, not of a module: nothing in the client reads it, no module needs it,
 * and keeping it here means a config save/load cycle cannot lose it and no module class has to grow a field for a
 * UI preference. The file is one module name per line in the client's own directory, so it survives restarts and
 * can be edited by hand.</p>
 *
 * <h3>Why it never throws</h3>
 * <p>This is called from {@code drawScreen} (through the pill counts) and from {@code mouseClicked}. A disk error
 * there must not take the screen - or the game - down, so every failure degrades to "no favorites" on read and to
 * a no-op on write, which is exactly the state a first-time user is in anyway.</p>
 *
 * <h3>Threading</h3>
 * <p>Loaded lazily on the first call and only from the render thread, which is where the palette lives; the file
 * is small enough (a few hundred short lines at most) that reading it once per session is not worth a worker, and
 * a worker would introduce a race with the very click that reads the store. No GL, no manager access.</p>
 */
public final class SpotlightFavorites {
   /** File name inside the client directory; stable, because users may want to seed it by hand. */
   private static final String FILE_NAME = "spotlight_favorites.txt";
   private static final Charset UTF8 = Charset.forName("UTF-8");

   /** Loaded set, or {@code null} until the first read. Never written outside {@link #load()}/{@link #save}. */
   private static Set<String> favorites;

   private SpotlightFavorites() {
   }

   /** Whether a module name is in the store. */
   public static boolean isFavorite(String moduleName) {
      return moduleName != null && !moduleName.isEmpty() && load().contains(moduleName);
   }

   /**
    * Flips a module's favorite state and persists the result.
    *
    * @return the new state, so a caller can report what happened without reading it back
    */
   public static boolean toggle(String moduleName) {
      if (moduleName == null || moduleName.isEmpty()) {
         return false;
      }
      Set<String> set = load();
      boolean next;
      if (set.contains(moduleName)) {
         set.remove(moduleName);
         next = false;
      } else {
         set.add(moduleName);
         next = true;
      }
      save(set);
      return next;
   }

   /** How many modules are marked. */
   public static int count() {
      return load().size();
   }

   /** Drops the in-memory copy so the next read comes from disk again. */
   public static void reload() {
      favorites = null;
   }

   // ---------------------------------------------------------------------------------------------
   // Persistence
   // ---------------------------------------------------------------------------------------------

   private static Set<String> load() {
      if (favorites != null) {
         return favorites;
      }
      Set<String> set = new LinkedHashSet<String>();
      File file = file();
      if (file != null && file.isFile()) {
         BufferedReader reader = null;
         try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), UTF8));
            String line;
            while ((line = reader.readLine()) != null) {
               String name = line.trim();
               // '#' lets the file carry a comment without it becoming a module name; blank lines are the
               // separator users leave between groups of names.
               if (!name.isEmpty() && name.charAt(0) != '#') {
                  set.add(name);
               }
            }
         } catch (Throwable ignored) {
            // A corrupt or unreadable file is an empty store, never a broken palette.
            set.clear();
         } finally {
            closeQuietly(reader);
         }
      }
      favorites = set;
      return favorites;
   }

   private static void save(Set<String> set) {
      File target = file();
      if (target == null) {
         return;
      }
      File parent = target.getParentFile();
      if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
         return;
      }
      // Write beside the target and rename over it: a crash mid-write then leaves the previous list intact
      // instead of a truncated file, and the rename is atomic on every platform this client runs on.
      File temporary = new File(target.getParentFile(), FILE_NAME + ".tmp");
      Writer writer = null;
      try {
         writer = new OutputStreamWriter(new FileOutputStream(temporary), UTF8);
         for (String name : set) {
            writer.write(name);
            writer.write('\n');
         }
         writer.flush();
         writer.close();
         writer = null;
         if (!temporary.renameTo(target)) {
            // Some filesystems refuse to rename onto an existing file; a direct write is the fallback, and it is
            // still better than losing the toggle the player just made.
            copyDirect(target, set);
         }
      } catch (Throwable ignored) {
         // Nothing to recover: the in-memory set stays right for this session, and the next save retries.
      } finally {
         closeQuietly(writer);
         if (temporary.isFile() && !temporary.delete()) {
            temporary.deleteOnExit();
         }
      }
   }

   private static void copyDirect(File target, Set<String> set) {
      Writer writer = null;
      try {
         writer = new OutputStreamWriter(new FileOutputStream(target), UTF8);
         for (String name : set) {
            writer.write(name);
            writer.write('\n');
         }
      } catch (Throwable ignored) {
         // Same contract as save(): a failed write is a lost toggle, not a broken screen.
      } finally {
         closeQuietly(writer);
      }
   }

   /** The store's file, or {@code null} when the client directory cannot be resolved yet. */
   private static File file() {
      try {
         return new File(ClientPaths.CLIENT_DIR, FILE_NAME);
      } catch (Throwable ignored) {
         return null;
      }
   }

   private static void closeQuietly(java.io.Closeable closeable) {
      if (closeable == null) {
         return;
      }
      try {
         closeable.close();
      } catch (IOException ignored) {
         // Closing a stream we are already done with cannot fail in a way the caller can act on.
      }
   }
}