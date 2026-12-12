package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.augustus.Augustus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.Language;
import net.minecraft.client.resources.LanguageManager;
import net.minecraft.client.settings.GameSettings;

/**
 * Organizes Minecraft {@link Language} entries into searchable glass cards,
 * quick-swap helpers, Popular/Regional picks, and Force Unicode Font toggling.
 */
public final class LanguageViewHelper {
   public static final int TAB_ALL = 0;
   public static final int TAB_POPULAR = 1;

   private static final List<String> POPULAR_CODES = Arrays.asList(
      "en_US", "es_ES", "es_MX", "es_AR", "es_UY", "es_VE",
      "pt_BR", "fr_FR", "de_DE", "it_IT", "ru_RU", "ja_JP", "ko_KR", "zh_CN"
   );

   private static String lastAlternateCode = "es_ES";

   private LanguageViewHelper() {
   }

   public static String tabDisplayName(int tab) {
      return tab == TAB_POPULAR ? "Popular & Regional" : "All Languages";
   }

   public static List<Language> getLanguages(Minecraft mc, int tab, String searchQuery) {
      List<Language> out = new ArrayList<>();
      if (mc == null || mc.getLanguageManager() == null) {
         return out;
      }
      LanguageManager lm = mc.getLanguageManager();
      String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
      boolean searching = !needle.isEmpty();

      if (!searching && tab == TAB_POPULAR) {
         for (String code : POPULAR_CODES) {
            for (Language lang : (Iterable<Language>)lm.getLanguages()) {
               if (lang.getLanguageCode().equalsIgnoreCase(code)) {
                  out.add(lang);
                  break;
               }
            }
         }
         return out;
      }

      for (Language lang : (Iterable<Language>)lm.getLanguages()) {
         if (!searching
            || lang.toString().toLowerCase().contains(needle)
            || lang.getLanguageCode().toLowerCase().contains(needle)) {
            out.add(lang);
         }
      }
      return out;
   }

   public static boolean canSafeUseInterFont(String text) {
      if (text == null) {
         return true;
      }
      for (int i = 0; i < text.length(); i++) {
         char ch = text.charAt(i);
         // Basic Latin + Latin-1 Supplement (covers English, Spanish, French, German, Portuguese, Italian)
         if (ch > 0x024F) {
            return false;
         }
      }
      return true;
   }

   public static void selectLanguage(Minecraft mc, GameSettings gs, Language lang) {
      if (mc == null || gs == null || lang == null || mc.getLanguageManager() == null) {
         return;
      }
      Language prev = mc.getLanguageManager().getCurrentLanguage();
      if (prev != null && !prev.getLanguageCode().equals("en_US") && !prev.getLanguageCode().equals(lang.getLanguageCode())) {
         lastAlternateCode = prev.getLanguageCode();
      }
      mc.getLanguageManager().setCurrentLanguage(lang);
      gs.language = lang.getLanguageCode();
      mc.refreshResources();
      if (mc.fontRendererObj != null) {
         mc.fontRendererObj.setUnicodeFlag(mc.getLanguageManager().isCurrentLocaleUnicode() || gs.forceUnicodeFont);
         mc.fontRendererObj.setBidiFlag(mc.getLanguageManager().isCurrentLanguageBidirectional());
      }
      if (mc.ingameGUI != null && mc.ingameGUI.getChatGUI() != null) {
         mc.ingameGUI.getChatGUI().refreshChat();
      }
      if (Augustus.getInstance() != null && Augustus.getInstance().getModuleManager() != null && Augustus.getInstance().getModuleManager().arrayList != null) {
         Augustus.getInstance().getModuleManager().arrayList.recalculateModuleDimensions();
      }
      gs.saveOptions();
   }

   public static void quickSwapEnglishOrAlternate(Minecraft mc, GameSettings gs) {
      if (mc == null || gs == null || mc.getLanguageManager() == null) {
         return;
      }
      Language cur = mc.getLanguageManager().getCurrentLanguage();
      String targetCode = cur != null && !"en_US".equals(cur.getLanguageCode()) ? "en_US" : lastAlternateCode;
      Language target = null;
      for (Language lang : (Iterable<Language>)mc.getLanguageManager().getLanguages()) {
         if (lang.getLanguageCode().equalsIgnoreCase(targetCode)) {
            target = lang;
            break;
         }
      }
      if (target != null) {
         selectLanguage(mc, gs, target);
      }
   }

   public static void toggleForceUnicode(Minecraft mc, GameSettings gs) {
      if (mc == null || gs == null) {
         return;
      }
      gs.setOptionValue(GameSettings.Options.FORCE_UNICODE_FONT, 1);
      if (Augustus.getInstance() != null && Augustus.getInstance().getModuleManager() != null && Augustus.getInstance().getModuleManager().arrayList != null) {
         Augustus.getInstance().getModuleManager().arrayList.recalculateModuleDimensions();
      }
      gs.saveOptions();
   }
}
