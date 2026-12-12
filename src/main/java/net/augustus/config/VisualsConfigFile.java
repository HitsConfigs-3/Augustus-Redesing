package net.augustus.config;

import java.io.File;
import net.augustus.modules.FeatureBase;
import net.augustus.modules.ModuleManager;
import net.augustus.modules.render.Blur;
import net.augustus.modules.render.ClickGui;
import net.augustus.modules.render.CustomClientColor;
import net.augustus.settings.Setting;
import net.augustus.settings.property.ConfigProperty;

/**
 * Dedicated independent configuration file ({@code augustus/visuals.json}) for APPEARANCE
 * settings: ClickGUI (including GUI Scale), Blur &amp; Glow, and Client Color.
 *
 * <p>Loaded at startup after module defaults and auto-saved when appearance settings change
 * or when closing the ClickGUI, preventing combat/module presets from overwriting theme visuals.</p>
 */
public class VisualsConfigFile extends AbstractFeatureConfigFile {
   private static volatile VisualsConfigFile activeInstance;

   public VisualsConfigFile(ModuleManager moduleManager) {
      super(buildAppearanceFeatures(moduleManager));
      activeInstance = this;
   }

   private static FeatureBase[] buildAppearanceFeatures(ModuleManager moduleManager) {
      if (moduleManager == null) {
         return new FeatureBase[0];
      }
      return new FeatureBase[]{
         moduleManager.clickGui,
         moduleManager.blur,
         moduleManager.customClientColor
      };
   }

   @Override
   public String getSubDirectory() {
      return "";
   }

   @Override
   public String getDirectoryPath() {
      return BASE_CONFIG_DIR;
   }

   @Override
   public String getName() {
      return "visuals";
   }

   @Override
   public String getFilePath() {
      return BASE_CONFIG_DIR + File.separator + this.getName() + ".json";
   }

   @Override
   public boolean alwaysReserializeOnSave() {
      return true;
   }

   @Override
   public boolean markLoadedEvenIfEmpty() {
      return true;
   }

   public void saveNowInternal() {
      try {
         this.save(true);
      } catch (Throwable ignored) {
      }
   }

   public static void saveNow() {
      VisualsConfigFile inst = activeInstance;
      if (inst != null) {
         inst.saveNowInternal();
      }
   }

   /**
    * While the RSHIFT bar settings sheet is open it edits the bar settings as a live preview, so their
    * change listeners must NOT write to disk until the user presses Aplicar. The bar settings keep using
    * this entry point as their listener; the rest of the appearance settings keep saving immediately.
    */
   private static volatile boolean deferBarSaves;

   public static void setDeferBarSaves(boolean value) {
      deferBarSaves = value;
   }

   public static boolean isDeferBarSaves() {
      return deferBarSaves;
   }

   /** Change-listener wrapper for the bar settings: debounced so a slider drag writes at most a few times. */
   private static volatile long barSaveAtMs;

   public static void saveNowFromBar() {
      if (deferBarSaves) {
         return;
      }
      // The bar sheet applies live and the sliders fire this listener every frame; write the small visuals
      // file at most ~4x/second instead of on every dragged pixel. flushBarSaves() guarantees the final
      // value lands when the sheet closes.
      long now = System.currentTimeMillis();
      if (now - barSaveAtMs < 250L) {
         return;
      }
      barSaveAtMs = now;
      saveNow();
   }

   /** Forces the pending bar-sheet edits to disk (called when the sheet/screen closes). */
   public static void flushBarSaves() {
      barSaveAtMs = 0L;
      saveNow();
   }

   /**
    * Returns true if {@code prop} belongs to an APPEARANCE module ({@link ClickGui},
    * {@link Blur}, or {@link CustomClientColor}) that must remain isolated from general module configs.
    */
   public static boolean isProtectedVisualProperty(ConfigProperty prop) {
      if (prop == null) {
         return false;
      }
      if (isVisualModule(prop)) {
         return true;
      }
      FeatureBase cur = prop.getFeatureBase();
      int guard = 0;
      while (cur != null && guard++ < 8) {
         if (isVisualModule(cur)) {
            return true;
         }
         if (cur instanceof ConfigProperty) {
            cur = ((ConfigProperty)cur).getFeatureBase();
         } else {
            break;
         }
      }
      return false;
   }

   private static boolean isVisualModule(Object obj) {
      return obj instanceof ClickGui || obj instanceof Blur || obj instanceof CustomClientColor;
   }
}
