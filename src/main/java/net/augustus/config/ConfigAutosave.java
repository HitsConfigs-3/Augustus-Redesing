package net.augustus.config;

import net.augustus.Augustus;
import net.augustus.events.EventManager;
import net.augustus.events.listeners.TickListener;

/**
 * Debounced autosave for the config that is currently loaded.
 *
 * <p>WHY this exists: configs used to be written only when the user pressed Save, so every edit made after
 * that (a cleared keybind, a slider drag, a toggled module) lived in memory only. Loading another config threw
 * that memory away and coming back restored whatever the file still had - the "I removed keybinds, saved,
 * switched to another config, came back and the keybinds are there again" report. Now every property write
 * marks the active config dirty and the file is written on the next tick after a short quiet period, so a
 * burst of slider moves costs a single disk write instead of one per pixel.</p>
 *
 * <p>WHY the writes are debounced and suspended: {@code encodeConfig} reads the live module tree and some
 * properties re-apply their value while serializing, which would re-enter this class and keep it dirty
 * forever. {@link #suspend()} is held for every write and for every config load, so serialization and value
 * application never mark the config dirty.</p>
 */
public final class ConfigAutosave {
   /** Quiet period after the last edit before the file is written. */
   private static final long DEBOUNCE_MS = 1500L;
   /** Never write twice in less than this, even if edits keep coming. */
   private static final long MIN_GAP_MS = 800L;
   /** Event bus key of the client tick ({@link TickListener#postTick}). */
   private static final int TICK_EVENT_KEY = 40;

   private static final Ticker TICKER = new Ticker();

   private static String activeName;
   private static String activeDir = "configs";
   private static boolean activeEditable = true;
   private static long dirtySince = -1L;
   private static long lastSavedAt;
   private static int pendingEdits;
   private static int suspendDepth;
   private static boolean registered;
   private static boolean lastFlushFailed;

   private ConfigAutosave() {
   }

   /** Subscribes the ticker once, from {@code Augustus#initializeClient}. */
   public static void register() {
      if (registered) {
         return;
      }
      registered = true;
      EventManager.getEventBus().subscribe(TICK_EVENT_KEY, TICKER);
   }

   /** Remembers which config is loaded, so its edits can be written back to the right file. */
   public static synchronized void setActive(String name, String subDir, boolean editable) {
      activeName = name == null || name.trim().isEmpty() ? null : name.trim();
      activeDir = subDir == null || subDir.trim().isEmpty() ? "configs" : subDir;
      activeEditable = editable;
      dirtySince = -1L;
      pendingEdits = 0;
      lastFlushFailed = false;
   }

   /** Called when the current config is unloaded: nothing is written for it afterwards. */
   public static synchronized void clearActive() {
      activeName = null;
      dirtySince = -1L;
      pendingEdits = 0;
   }

   public static synchronized String getActiveName() {
      return activeName;
   }

   public static synchronized String getActiveDir() {
      return activeDir;
   }

   public static synchronized boolean hasActive() {
      return activeName != null;
   }

   public static synchronized boolean isDirty() {
      return activeName != null && dirtySince > 0L;
   }

   public static synchronized int getPendingEdits() {
      return pendingEdits;
   }

   public static synchronized long getLastSavedAt() {
      return lastSavedAt;
   }

   public static synchronized boolean didLastFlushFail() {
      return lastFlushFailed;
   }

   /** Milliseconds until the next automatic write, or -1 when nothing is pending. */
   public static synchronized long millisUntilNextWrite() {
      if (dirtySince <= 0L) {
         return -1L;
      }
      long now = System.currentTimeMillis();
      long due = Math.max(dirtySince + DEBOUNCE_MS, lastSavedAt + MIN_GAP_MS);
      return Math.max(0L, due - now);
   }

   /**
    * Marks the active config as changed. Cheap and safe to call from every property write; it is a no-op while
    * a config is being loaded, applied or serialized, and when no config is active.
    */
   public static synchronized void markDirty() {
      if (activeName == null || suspendDepth > 0) {
         return;
      }
      if (ConfigLoadReport.current() != null) {
         return;
      }
      if (dirtySince <= 0L) {
         dirtySince = System.currentTimeMillis();
      }
      pendingEdits++;
   }

   /**
    * Forgets pending edits without writing anything.
    *
    * <p>WHY this exists: applying a config writes into hundreds of properties, and a couple of them are
    * refreshed by the client a moment later (module sorting, HUD relayout). Without this the freshly loaded
    * config would immediately look "modified" and autosave would rewrite the very file it just read.</p>
    */
   public static synchronized void markClean() {
      dirtySince = -1L;
      pendingEdits = 0;
   }

   /** Suspends dirty tracking (config load / write in progress). Always pair with {@link #resume()}. */
   public static synchronized void suspend() {
      suspendDepth++;
   }

   public static synchronized void resume() {
      if (suspendDepth > 0) {
         suspendDepth--;
      }
   }

   /**
    * Writes the active config now when it has unsaved changes.
    *
    * @param notify show the usual chat/notification feedback (manual saves only)
    * @return true when there was nothing to write or the write succeeded
    */
   public static boolean flush(boolean notify) {
      String name;
      String dir;
      boolean editable;
      synchronized (ConfigAutosave.class) {
         if (activeName == null || dirtySince <= 0L) {
            return true;
         }
         name = activeName;
         dir = activeDir;
         editable = activeEditable;
         dirtySince = -1L;
         pendingEdits = 0;
      }

      boolean ok = false;
      suspend();
      try {
         ModuleConfigStorage storage = Augustus.getInstance() != null && Augustus.getInstance().getConfigManager() != null
            ? Augustus.getInstance().getConfigManager().moduleConfigStorage
            : null;
         if (storage != null) {
            ok = notify
               ? storage.saveConfigAndReport(name, dir, editable)
               : storage.saveConfigQuietly(name, dir, editable);
         }
      } finally {
         resume();
      }

      synchronized (ConfigAutosave.class) {
         lastFlushFailed = !ok;
         if (ok) {
            lastSavedAt = System.currentTimeMillis();
         } else {
            // Keep the config dirty so the next tick retries instead of silently dropping the edit.
            dirtySince = System.currentTimeMillis();
         }
      }
      return ok;
   }

   /** True when autosave is enabled in the client settings (defaults to on). */
   public static boolean isAutosaveEnabled() {
      try {
         return Augustus.getInstance().getModuleManager().clientSettings.autosaveConfigs.getValue();
      } catch (Throwable t) {
         return true;
      }
   }

   private static final class Ticker implements TickListener {
      @Override
      public void onPostTick() {
         if (!isDirty() || !isAutosaveEnabled()) {
            return;
         }
         if (millisUntilNextWrite() > 0L) {
            return;
         }
         flush(false);
      }
   }
}