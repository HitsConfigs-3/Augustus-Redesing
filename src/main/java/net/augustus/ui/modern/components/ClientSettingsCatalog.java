package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.config.VisualsConfigFile;
import net.augustus.modules.misc.ClientSettings;
import net.augustus.modules.render.ClickGui;
import net.augustus.modules.render.CustomClientColor;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.Setting;
import net.augustus.settings.StringValue;

/**
 * Exposes {@link CustomClientColor}, {@link ClickGui}, and {@link ClientSettings}
 * settings outside the game inside the redesigned glass Options workspace.
 */
public final class ClientSettingsCatalog {
   public static final int TAB_THEME_GLASS = 0;
   public static final int TAB_INTERFACE = 1;
   public static final int TAB_BEHAVIOR = 2;

   public enum ItemKind {
      SWITCH,
      BUTTON_GROUP,
      DROPDOWN,
      NUMBER_STEPPER,
      SLIDER_STEPPER,
      RAINBOW_ACCENT
   }

   public static final class ClientItem {
      public final String id;
      public final String label;
      public final String description;
      public final ItemKind kind;
      public final Setting setting;
      public final CustomClientColor colorModule;

      public ClientItem(String id, String label, String description, ItemKind kind, Setting setting, CustomClientColor colorModule) {
         this.id = id;
         this.label = label;
         this.description = description;
         this.kind = kind;
         this.setting = setting;
         this.colorModule = colorModule;
      }
   }

   public static final class ClientSection {
      public final String id;
      public final String title;
      public final List<ClientItem> items = new ArrayList<>();

      public ClientSection(String id, String title) {
         this.id = id;
         this.title = title;
      }
   }

   private ClientSettingsCatalog() {
   }

   public static String tabDisplayName(int tab) {
      switch (tab) {
         case TAB_INTERFACE:
            return "Interface";
         case TAB_BEHAVIOR:
            return "Behavior";
         case TAB_THEME_GLASS:
         default:
            return "Theme & Glass";
      }
   }

   public static List<ClientSection> sectionsForTab(int tab) {
      List<ClientSection> out = new ArrayList<>();
      if (ClientManagers.moduleManager == null) {
         return out;
      }
      CustomClientColor cc = ClientManagers.moduleManager.customClientColor;
      ClickGui cg = ClientManagers.moduleManager.clickGui;
      ClientSettings cs = ClientManagers.moduleManager.clientSettings;

      if (tab == TAB_THEME_GLASS) {
         ClientSection themeSec = new ClientSection("cs_theme", "Glass Material & Style");
         if (cc != null) themeSec.items.add(item("theme_preset", "Theme preset", cc.themePreset, ItemKind.DROPDOWN, cc));
         if (cg != null) {
            themeSec.items.add(item("cg_blur", "Blur intensity", cg.blurIntensity, ItemKind.SLIDER_STEPPER, null));
            themeSec.items.add(item("cg_opacity", "Glass opacity", cg.glassOpacity, ItemKind.SLIDER_STEPPER, null));
            themeSec.items.add(item("cg_darkness", "Glass Darkness", cg.glassDarkness, ItemKind.SLIDER_STEPPER, null));
            themeSec.items.add(item("cg_radius", "Corner Radius", cg.cornerRadius, ItemKind.SLIDER_STEPPER, null));
            themeSec.items.add(item("cg_outline", "Crystal Outline", cg.outline, ItemKind.SWITCH, null));
         }
         if (cc != null) {
            themeSec.items.add(new ClientItem("theme_rainbow", "Rainbow Accent", "Animates the client theme accent color continuously.", ItemKind.RAINBOW_ACCENT, null, cc));
         }
         out.add(themeSec);

         ClientSection surfSec = new ClientSection("cs_surfaces", "Glass Surfaces & Menu Buttons");
         if (cg != null) {
            surfSec.items.add(item("cg_blur_win", "Blur Windows", cg.blurWindows, ItemKind.SWITCH, null));
            surfSec.items.add(item("cg_blur_pan", "Blur Panels", cg.blurPanels, ItemKind.SWITCH, null));
            surfSec.items.add(item("cg_blur_menu", "Blur Menus", cg.blurMenus, ItemKind.SWITCH, null));
            surfSec.items.add(item("cg_side_glass", "Liquid Glass Sidebar", cg.sidebarGlass, ItemKind.SWITCH, null));
            surfSec.items.add(item("cg_side_op", "Sidebar Opacity", cg.sidebarOpacity, ItemKind.SLIDER_STEPPER, null));
            surfSec.items.add(item("cg_side_glow", "Sidebar Outer Glow", cg.sidebarGlow, ItemKind.SLIDER_STEPPER, null));
         }
         if (cs != null) {
            surfSec.items.add(item("cs_round_btn", "Rounded Buttons", cs.roundedButtons, ItemKind.SWITCH, null));
            surfSec.items.add(item("cs_round_fac", "Round Factor", cs.roundFactor, ItemKind.NUMBER_STEPPER, null));
         }
         out.add(surfSec);

         if (cg != null) {
            ClientSection barSec = new ClientSection("cs_rshift_bar", "RSHIFT Bar Glass");
            barSec.items.add(item("cg_bar_blur", "Bar Blur Intensity", cg.barBlurIntensity, ItemKind.SLIDER_STEPPER, null));
            barSec.items.add(item("cg_bar_dark", "Bar Glass Darkness", cg.barGlassDarkness, ItemKind.SLIDER_STEPPER, null));
            barSec.items.add(item("cg_bar_op", "Bar Glass Opacity", cg.barGlassOpacity, ItemKind.SLIDER_STEPPER, null));
            barSec.items.add(item("cg_bar_rad", "Bar Corner Radius", cg.barCornerRadius, ItemKind.SLIDER_STEPPER, null));
            barSec.items.add(item("cg_bar_out", "Bar Outline Opacity", cg.barOutlineOpacity, ItemKind.SLIDER_STEPPER, null));
            barSec.items.add(item("cg_bar_bgblur", "Blur Background", cg.menuBackdropBlur, ItemKind.SWITCH, null));
            barSec.items.add(item("cg_bar_bgblur_int", "Background Blur Intensity", cg.menuBackdropBlurIntensity, ItemKind.SLIDER_STEPPER, null));
            out.add(barSec);
         }
      } else if (tab == TAB_INTERFACE) {
         ClientSection menuSec = new ClientSection("cs_menu", "Menu & Background");
         if (cs != null) {
            menuSec.items.add(item("cs_side_menu", "Modern Side Menu", cs.sideMainMenu, ItemKind.SWITCH, null));
            menuSec.items.add(item("cs_pause_menu", "Pause Menu Style", cs.pauseMenuStyle, ItemKind.BUTTON_GROUP, null));
            menuSec.items.add(item("cs_custom_bg", "Custom Background", cs.customBackground, ItemKind.SWITCH, null));
            menuSec.items.add(item("cs_mouse_bg", "Mouse Input on BG", cs.mouseInputsOnBackgrounds, ItemKind.SWITCH, null));
            menuSec.items.add(item("cs_hide_acc", "Hide Account Info", cs.hideMainMenuAccountInfos, ItemKind.SWITCH, null));
            menuSec.items.add(item("cs_aa_rect", "Antialiased RoundRects", cs.useAntialiasedRoundRects, ItemKind.SWITCH, null));
         }
         out.add(menuSec);

         ClientSection guiSec = new ClientSection("cs_gui", "ClickGUI & Labels");
         if (cg != null) {
            guiSec.items.add(item("cg_mod_desc", "Module Descriptions", cg.moduleDescriptions, ItemKind.SWITCH, null));
            guiSec.items.add(item("cg_set_desc", "Setting Descriptions", cg.settingDescriptions, ItemKind.SWITCH, null));
            guiSec.items.add(item("cg_set_names", "Setting Naming", cg.settingNames, ItemKind.BUTTON_GROUP, null));
            guiSec.items.add(item("cg_open_inv", "Open In Inventory", cg.openInInventory, ItemKind.SWITCH, null));
            guiSec.items.add(item("cg_pal_scale", "Palette Scale", cg.paletteNumber("PaletteScale"), ItemKind.SLIDER_STEPPER, null));
            guiSec.items.add(item("cg_pal_glass", "Palette Glass", cg.paletteNumber("PaletteGlass"), ItemKind.SLIDER_STEPPER, null));
         }
         out.add(guiSec);
      } else {
         ClientSection audioSec = new ClientSection("cs_audio", "Audio & Commands");
         if (cs != null) {
            audioSec.items.add(item("cs_sound_mode", "Sound Mode", cs.mode, ItemKind.BUTTON_GROUP, null));
            audioSec.items.add(item("cs_mod_snd", "Module Toggle Sound", cs.moduleToggleSound, ItemKind.SWITCH, null));
            audioSec.items.add(item("cs_welcome_snd", "Welcome Sound", cs.welcomeSound, ItemKind.SWITCH, null));
            audioSec.items.add(item("cs_welcome_style", "Welcome Sound Style", cs.welcomeSoundStyle, ItemKind.BUTTON_GROUP, null));
            audioSec.items.add(item("cs_cmd_prefix", "Command Prefix", cs.commandPrefixes, ItemKind.DROPDOWN, null));
         }
         out.add(audioSec);

         ClientSection sysSec = new ClientSection("cs_sys", "Configs & Compatibility");
         if (cs != null) {
            sysSec.items.add(item("cs_load_keys", "Load Keys From Configs", cs.loadKeysFromConfigs, ItemKind.SWITCH, null));
            sysSec.items.add(item("cs_autosave", "AutoSave Configs", cs.autosaveConfigs, ItemKind.SWITCH, null));
            sysSec.items.add(item("cs_uncap_fps", "Uncap FPS in Screens", cs.removeFramerateLimitInScreens, ItemKind.SWITCH, null));
            sysSec.items.add(item("cs_unfocus_fps", "Limit FPS Unfocused", cs.limitFrameRateIfScreenNotFocused, ItemKind.SWITCH, null));
            sysSec.items.add(item("cs_sh_mod", "Shader Render Fix", cs.tryFixingRendermodulesWithOptifineShaders, ItemKind.SWITCH, null));
            sysSec.items.add(item("cs_sh_tag", "Shader Nametag Fix", cs.tryFixingNametagsWithOptifineShaders, ItemKind.SWITCH, null));
         }
         out.add(sysSec);
      }
      return out;
   }

   public static List<ClientItem> searchAll(String query) {
      List<ClientItem> out = new ArrayList<>();
      if (query == null || query.trim().isEmpty()) {
         return out;
      }
      String needle = query.trim().toLowerCase();
      int[] tabs = new int[]{TAB_THEME_GLASS, TAB_INTERFACE, TAB_BEHAVIOR};
      for (int t : tabs) {
         for (ClientSection sec : sectionsForTab(t)) {
            for (ClientItem it : sec.items) {
               if (it.label.toLowerCase().contains(needle) || (it.description != null && it.description.toLowerCase().contains(needle))) {
                  out.add(it);
               }
            }
         }
      }
      return out;
   }

   private static ClientItem item(String id, String fallbackLabel, Setting setting, ItemKind kind, CustomClientColor cc) {
      if (setting == null) {
         return new ClientItem(id, fallbackLabel, "", kind, null, cc);
      }
      String label = setting.getDisplayName() != null && !setting.getDisplayName().trim().isEmpty()
         ? setting.getDisplayName()
         : fallbackLabel;
      String desc = setting.getDescription() != null ? setting.getDescription() : "";
      return new ClientItem(id, label, desc, kind, setting, cc);
   }

   public static boolean isBooleanOn(ClientItem item) {
      if (item.kind == ItemKind.RAINBOW_ACCENT && item.colorModule != null && item.colorModule.color2 != null) {
         return item.colorModule.color2.isRainbowEnabled();
      }
      if (item.setting instanceof BooleanValue) {
         return ((BooleanValue)item.setting).getValue();
      }
      return false;
   }

   public static void toggleBoolean(ClientItem item) {
      if (item.kind == ItemKind.RAINBOW_ACCENT && item.colorModule != null && item.colorModule.color2 != null) {
         boolean next = !item.colorModule.color2.isRainbowEnabled();
         item.colorModule.color2.setRainbowEnabled(next);
         item.colorModule.applyTintNow();
         VisualsConfigFile.saveNow();
         return;
      }
      if (item.setting instanceof BooleanValue) {
         BooleanValue bv = (BooleanValue)item.setting;
         bv.setValue(!bv.getValue());
         persistIfNeeded(item);
      }
   }

   public static String[] getChoices(ClientItem item) {
      if (item.setting instanceof StringValue) {
         String[] opts = ((StringValue)item.setting).getOptions();
         return opts != null ? opts : new String[0];
      }
      return new String[0];
   }

   public static int getChoiceIndex(ClientItem item) {
      if (!(item.setting instanceof StringValue)) {
         return -1;
      }
      StringValue sv = (StringValue)item.setting;
      String[] opts = sv.getOptions();
      String cur = sv.getSelectedValue();
      if (opts == null || cur == null) {
         return -1;
      }
      for (int i = 0; i < opts.length; i++) {
         if (cur.equals(opts[i])) {
            return i;
         }
      }
      return -1;
   }

   public static void selectChoice(ClientItem item, int index) {
      if (!(item.setting instanceof StringValue)) {
         return;
      }
      StringValue sv = (StringValue)item.setting;
      String[] opts = sv.getOptions();
      if (opts == null || index < 0 || index >= opts.length) {
         return;
      }
      sv.setSelectedValue(opts[index]);
      if (item.colorModule != null && sv == item.colorModule.themePreset) {
         item.colorModule.applyThemePresetNow();
      }
      playChoicePreviewSound(sv);
      persistIfNeeded(item);
   }

   /**
    * Plays the cue immediately when the user picks an option for a setting that controls a client
    * sound, so the four welcome sounds can be compared without leaving the menu.
    */
   private static void playChoicePreviewSound(StringValue sv) {
      if (sv == null || ClientManagers.moduleManager == null) {
         return;
      }
      ClientSettings cs = ClientManagers.moduleManager.clientSettings;
      if (cs != null && sv == cs.welcomeSoundStyle) {
         net.augustus.utils.audio.ClientSounds.playSound(cs.getWelcomeSoundLocation());
      }
   }

   public static float getDoubleProgress(ClientItem item) {
      if (!(item.setting instanceof DoubleValue)) {
         return 0.0F;
      }
      DoubleValue dv = (DoubleValue)item.setting;
      double span = Math.max(1.0E-6, dv.getMaxValue() - dv.getMinValue());
      return (float)Math.max(0.0, Math.min(1.0, (dv.getValue() - dv.getMinValue()) / span));
   }

   public static void setDoubleNormalized(ClientItem item, float norm) {
      if (!(item.setting instanceof DoubleValue)) {
         return;
      }
      DoubleValue dv = (DoubleValue)item.setting;
      double raw = dv.getMinValue() + (dv.getMaxValue() - dv.getMinValue()) * Math.max(0.0, Math.min(1.0, (double)norm));
      dv.setValue(roundToPlaces(raw, dv.getDecimalPlaces()));
      dv.notifyValueChanged();
      dv.notifyUserChanged();
      persistIfNeeded(item);
   }

   public static void stepDouble(ClientItem item, int dir) {
      if (!(item.setting instanceof DoubleValue)) {
         return;
      }
      DoubleValue dv = (DoubleValue)item.setting;
      double span = dv.getMaxValue() - dv.getMinValue();
      double step;
      if (dv.getDecimalPlaces() >= 2) {
         step = 0.05;
      } else if (dv.getDecimalPlaces() == 1 || span <= 35.0) {
         step = 1.0;
      } else {
         step = 5.0;
      }
      double next = Math.max(dv.getMinValue(), Math.min(dv.getMaxValue(), dv.getValue() + (dir > 0 ? step : -step)));
      dv.setValue(roundToPlaces(next, dv.getDecimalPlaces()));
      dv.notifyValueChanged();
      dv.notifyUserChanged();
      persistIfNeeded(item);
   }

   public static String formatDouble(ClientItem item) {
      if (!(item.setting instanceof DoubleValue)) {
         return "";
      }
      DoubleValue dv = (DoubleValue)item.setting;
      if (dv.getDecimalPlaces() <= 0) {
         return String.valueOf(Math.round(dv.getValue()));
      }
      if (dv.getDecimalPlaces() == 1) {
         return String.format("%.1f", dv.getValue());
      }
      return String.format("%.2f", dv.getValue());
   }

   public static boolean canStepDec(ClientItem item) {
      return item.setting instanceof DoubleValue && ((DoubleValue)item.setting).getValue() > ((DoubleValue)item.setting).getMinValue() + 1.0E-5;
   }

   public static boolean canStepInc(ClientItem item) {
      return item.setting instanceof DoubleValue && ((DoubleValue)item.setting).getValue() < ((DoubleValue)item.setting).getMaxValue() - 1.0E-5;
   }

   private static void persistIfNeeded(ClientItem item) {
      VisualsConfigFile.saveNow();
   }

   private static double roundToPlaces(double val, int places) {
      double factor = Math.pow(10.0, Math.max(0, places));
      return Math.round(val * factor) / factor;
   }
}
