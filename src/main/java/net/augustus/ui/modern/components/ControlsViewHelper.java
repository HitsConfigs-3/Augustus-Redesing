package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import org.apache.commons.lang3.ArrayUtils;

/**
 * Organizes Minecraft &amp; OptiFine {@link KeyBinding} controls into tabbed,
 * collapsible sections with cross-tab search, conflict detection, and quick unbind/reset tools.
 */
public final class ControlsViewHelper {
   public static final int TAB_ALL = 0;
   public static final int TAB_MOVEMENT = 1;
   public static final int TAB_MISC = 2;
   public static final int TAB_CONFLICTS = 3;

   public static final class KeySection {
      public final String id;
      public final String rawCategory;
      public final String title;
      public final List<KeyBinding> bindings = new ArrayList<>();

      public KeySection(String id, String rawCategory, String title) {
         this.id = id;
         this.rawCategory = rawCategory;
         this.title = title;
      }
   }

   private ControlsViewHelper() {
   }

   public static String tabDisplayName(int tab, int conflictCount) {
      switch (tab) {
         case TAB_MOVEMENT:
            return "Movement & Combat";
         case TAB_MISC:
            return "UI & Multiplayer";
         case TAB_CONFLICTS:
            return conflictCount > 0 ? "Conflicts (" + conflictCount + ")" : "Conflicts";
         case TAB_ALL:
         default:
            return "All Controls";
      }
   }

   public static List<KeySection> buildSections(GameSettings gs, int tab, String searchQuery) {
      List<KeySection> out = new ArrayList<>();
      if (gs == null || gs.keyBindings == null) {
         return out;
      }
      KeyBinding[] sorted = (KeyBinding[])ArrayUtils.clone(gs.keyBindings);
      Arrays.sort(sorted);

      String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
      boolean searching = !needle.isEmpty();

      Map<String, KeySection> byCat = new LinkedHashMap<>();
      for (KeyBinding kb : sorted) {
         if (kb == null) {
            continue;
         }
         String cat = kb.getKeyCategory() != null ? kb.getKeyCategory() : "key.categories.misc";
         boolean conflict = hasConflict(gs, kb);

         if (searching) {
            String desc = I18n.format(kb.getKeyDescription(), new Object[0]).toLowerCase();
            String keyName = GameSettings.getKeyDisplayString(kb.getKeyCode()).toLowerCase();
            String catName = I18n.format(cat, new Object[0]).toLowerCase();
            if (!desc.contains(needle) && !keyName.contains(needle) && !catName.contains(needle)) {
               continue;
            }
         } else {
            if (tab == TAB_CONFLICTS && !conflict) {
               continue;
            }
            if (tab == TAB_MOVEMENT && !isMovementCategory(cat)) {
               continue;
            }
            if (tab == TAB_MISC && isMovementCategory(cat)) {
               continue;
            }
         }

         KeySection sec = byCat.get(cat);
         if (sec == null) {
            sec = new KeySection("ctrl_" + cat.replace('.', '_'), cat, I18n.format(cat, new Object[0]));
            byCat.put(cat, sec);
            out.add(sec);
         }
         sec.bindings.add(kb);
      }
      return out;
   }

   private static boolean isMovementCategory(String category) {
      return "key.categories.movement".equals(category)
         || "key.categories.inventory".equals(category)
         || "key.categories.gameplay".equals(category);
   }

   public static boolean hasConflict(GameSettings gs, KeyBinding target) {
      if (gs == null || gs.keyBindings == null || target == null || target.getKeyCode() == 0) {
         return false;
      }
      int code = target.getKeyCode();
      for (KeyBinding kb : gs.keyBindings) {
         if (kb != null && kb != target && kb.getKeyCode() == code) {
            return true;
         }
      }
      return false;
   }

   public static List<String> getConflictNames(GameSettings gs, KeyBinding target) {
      List<String> names = new ArrayList<>();
      if (gs == null || gs.keyBindings == null || target == null || target.getKeyCode() == 0) {
         return names;
      }
      int code = target.getKeyCode();
      for (KeyBinding kb : gs.keyBindings) {
         if (kb != null && kb != target && kb.getKeyCode() == code) {
            names.add(I18n.format(kb.getKeyDescription(), new Object[0]));
         }
      }
      return names;
   }

   public static int countConflicts(GameSettings gs) {
      if (gs == null || gs.keyBindings == null) {
         return 0;
      }
      int count = 0;
      for (KeyBinding kb : gs.keyBindings) {
         if (hasConflict(gs, kb)) {
            count++;
         }
      }
      return count;
   }

   public static boolean hasAnyModified(GameSettings gs) {
      if (gs == null || gs.keyBindings == null) {
         return false;
      }
      for (KeyBinding kb : gs.keyBindings) {
         if (kb != null && kb.getKeyCode() != kb.getKeyCodeDefault()) {
            return true;
         }
      }
      return false;
   }

   public static void resetAll(GameSettings gs) {
      if (gs == null || gs.keyBindings == null) {
         return;
      }
      for (KeyBinding kb : gs.keyBindings) {
         if (kb != null) {
            kb.setKeyCode(kb.getKeyCodeDefault());
         }
      }
      KeyBinding.resetKeyBindingArrayAndHash();
      gs.saveOptions();
   }

   public static void resetCategory(GameSettings gs, String category) {
      if (gs == null || gs.keyBindings == null || category == null) {
         return;
      }
      for (KeyBinding kb : gs.keyBindings) {
         if (kb != null && category.equals(kb.getKeyCategory())) {
            kb.setKeyCode(kb.getKeyCodeDefault());
         }
      }
      KeyBinding.resetKeyBindingArrayAndHash();
      gs.saveOptions();
   }

   /**
    * Keeps the first keybinding claiming each duplicated keyCode and unbinds
    * secondary duplicates so all conflicts are resolved in one click.
    */
   public static void resolveDuplicateConflicts(GameSettings gs) {
      if (gs == null || gs.keyBindings == null) {
         return;
      }
      KeyBinding[] sorted = (KeyBinding[])ArrayUtils.clone(gs.keyBindings);
      Arrays.sort(sorted);
      List<Integer> claimed = new ArrayList<>();
      for (KeyBinding kb : sorted) {
         if (kb == null || kb.getKeyCode() == 0) {
            continue;
         }
         int code = kb.getKeyCode();
         if (claimed.contains(code)) {
            gs.setOptionKeyBinding(kb, 0);
         } else {
            claimed.add(code);
         }
      }
      KeyBinding.resetKeyBindingArrayAndHash();
      gs.saveOptions();
   }
}
