package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.augustus.ClientManagers;
import net.augustus.config.VisualsConfigFile;
import net.augustus.modules.misc.ClientSettings;
import net.augustus.settings.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.ResourceLocation;

/**
 * Sound Mixer, quick mute memory, client audio options, and one-click audio
 * mix presets for the redesigned Music &amp; Sounds workspace.
 */
public final class SoundsViewHelper {
   public static final int TAB_MIXER = 0;
   public static final int TAB_PROFILES = 1;

   public static final int PRESET_BALANCED = 0;
   public static final int PRESET_PVP = 1;
   public static final int PRESET_RELAX = 2;
   public static final int PRESET_STREAMER = 3;

   private static final Map<SoundCategory, Float> savedUnmuteLevels = new EnumMap<>(SoundCategory.class);

   public static final class SoundSection {
      public final String id;
      public final String title;
      public final List<SoundCategory> categories = new ArrayList<>();
      public final List<ClientSettingsCatalog.ClientItem> clientItems = new ArrayList<>();

      public SoundSection(String id, String title) {
         this.id = id;
         this.title = title;
      }
   }

   private SoundsViewHelper() {
   }

   public static String tabDisplayName(int tab) {
      return tab == TAB_PROFILES ? "Profiles & Tools" : "Sound Mixer";
   }

   public static String categoryDisplayName(SoundCategory cat) {
      if (cat == null) {
         return "";
      }
      String key = "soundCategory." + cat.getCategoryName();
      String translated = I18n.format(key, new Object[0]);
      if (translated == null || translated.equals(key) || translated.trim().isEmpty()) {
         if (cat == SoundCategory.AUGUSTUS) {
            return "Augustus Client";
         }
         String raw = cat.getCategoryName();
         return raw.isEmpty() ? cat.name() : Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
      }
      return translated;
   }

   public static String formatVolume(GameSettings gs, SoundCategory cat) {
      if (gs == null || cat == null) {
         return "100%";
      }
      float v = gs.getSoundLevel(cat);
      return v <= 0.001F ? I18n.format("options.off", new Object[0]) : Math.round(v * 100.0F) + "%";
   }

   public static void toggleCategoryMute(GameSettings gs, SoundCategory cat) {
      if (gs == null || cat == null) {
         return;
      }
      float cur = gs.getSoundLevel(cat);
      if (cur > 0.001F) {
         savedUnmuteLevels.put(cat, cur);
         gs.setSoundLevel(cat, 0.0F);
      } else {
         Float prev = savedUnmuteLevels.get(cat);
         float restore = prev != null && prev > 0.05F ? prev : 1.0F;
         gs.setSoundLevel(cat, restore);
      }
      gs.saveOptions();
   }

   public static void stepCategoryVolume(GameSettings gs, SoundCategory cat, int dir) {
      if (gs == null || cat == null) {
         return;
      }
      float cur = gs.getSoundLevel(cat);
      float next = Math.max(0.0F, Math.min(1.0F, Math.round((cur + (dir > 0 ? 0.05F : -0.05F)) * 20.0F) / 20.0F));
      gs.setSoundLevel(cat, next);
      gs.saveOptions();
   }

   public static void toggleMuteAll(GameSettings gs) {
      if (gs == null) {
         return;
      }
      toggleCategoryMute(gs, SoundCategory.MASTER);
   }

   public static void applyPreset(GameSettings gs, int preset) {
      if (gs == null) {
         return;
      }
      switch (preset) {
         case PRESET_PVP:
            setVol(gs, SoundCategory.MASTER, 0.85F);
            setVol(gs, SoundCategory.PLAYERS, 1.0F);
            setVol(gs, SoundCategory.BLOCKS, 0.85F);
            setVol(gs, SoundCategory.MOBS, 0.65F);
            setVol(gs, SoundCategory.ANIMALS, 0.35F);
            setVol(gs, SoundCategory.WEATHER, 0.15F);
            setVol(gs, SoundCategory.AMBIENT, 0.10F);
            setVol(gs, SoundCategory.MUSIC, 0.0F);
            setVol(gs, SoundCategory.RECORDS, 0.0F);
            setVol(gs, SoundCategory.AUGUSTUS, 0.70F);
            break;
         case PRESET_RELAX:
            setVol(gs, SoundCategory.MASTER, 0.90F);
            setVol(gs, SoundCategory.MUSIC, 0.85F);
            setVol(gs, SoundCategory.RECORDS, 0.85F);
            setVol(gs, SoundCategory.AMBIENT, 0.80F);
            setVol(gs, SoundCategory.WEATHER, 0.60F);
            setVol(gs, SoundCategory.BLOCKS, 0.75F);
            setVol(gs, SoundCategory.MOBS, 0.45F);
            setVol(gs, SoundCategory.ANIMALS, 0.70F);
            setVol(gs, SoundCategory.PLAYERS, 0.75F);
            setVol(gs, SoundCategory.AUGUSTUS, 0.55F);
            break;
         case PRESET_STREAMER:
            setVol(gs, SoundCategory.MASTER, 0.45F);
            setVol(gs, SoundCategory.PLAYERS, 0.80F);
            setVol(gs, SoundCategory.BLOCKS, 0.60F);
            setVol(gs, SoundCategory.MOBS, 0.50F);
            setVol(gs, SoundCategory.ANIMALS, 0.40F);
            setVol(gs, SoundCategory.WEATHER, 0.10F);
            setVol(gs, SoundCategory.AMBIENT, 0.15F);
            setVol(gs, SoundCategory.MUSIC, 0.0F);
            setVol(gs, SoundCategory.RECORDS, 0.0F);
            setVol(gs, SoundCategory.AUGUSTUS, 0.30F);
            break;
         case PRESET_BALANCED:
         default:
            for (SoundCategory c : SoundCategory.values()) {
               setVol(gs, c, 1.0F);
            }
            break;
      }
      gs.saveOptions();
   }

   private static void setVol(GameSettings gs, SoundCategory cat, float val) {
      if (cat != null) {
         gs.setSoundLevel(cat, Math.max(0.0F, Math.min(1.0F, val)));
      }
   }

   public static void playTestTone(Minecraft mc) {
      if (mc != null && mc.getSoundHandler() != null) {
         mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("random.orb"), 1.0F));
      }
   }

   public static void stopAllSounds(Minecraft mc) {
      if (mc != null && mc.getSoundHandler() != null) {
         mc.getSoundHandler().stopSounds();
      }
   }

   public static void reloadAudioEngine(Minecraft mc) {
      if (mc != null && mc.getSoundHandler() != null) {
         mc.getSoundHandler().onResourceManagerReload(mc.getResourceManager());
         VisualsConfigFile.saveNow();
      }
   }

   public static List<SoundSection> buildSections(int tab, String searchQuery) {
      List<SoundSection> out = new ArrayList<>();
      String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
      boolean searching = !needle.isEmpty();

      if (tab == TAB_MIXER || searching) {
         SoundSection master = new SoundSection("snd_master", "Master & client");
         addIfMatches(master.categories, SoundCategory.MASTER, needle);
         addIfMatches(master.categories, SoundCategory.AUGUSTUS, needle);
         if (!master.categories.isEmpty()) out.add(master);
         SoundSection env = new SoundSection("snd_env", "Music & Environment");
         addIfMatches(env.categories, SoundCategory.MUSIC, needle);
         addIfMatches(env.categories, SoundCategory.RECORDS, needle);
         addIfMatches(env.categories, SoundCategory.WEATHER, needle);
         addIfMatches(env.categories, SoundCategory.AMBIENT, needle);
         if (!env.categories.isEmpty()) {
            out.add(env);
         }

         SoundSection game = new SoundSection("snd_game", "Gameplay & Entities");
         addIfMatches(game.categories, SoundCategory.BLOCKS, needle);
         addIfMatches(game.categories, SoundCategory.PLAYERS, needle);
         addIfMatches(game.categories, SoundCategory.MOBS, needle);
         addIfMatches(game.categories, SoundCategory.ANIMALS, needle);
         if (!game.categories.isEmpty()) {
            out.add(game);
         }

         SoundSection clientSec = new SoundSection("snd_client", "Client Sound Feedback");
         ClientSettings cs = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clientSettings : null;
         if (cs != null) {
            addClientIfMatches(clientSec, "snd_mode", "Sound Mode", cs.mode, ClientSettingsCatalog.ItemKind.BUTTON_GROUP, needle);
            addClientIfMatches(clientSec, "snd_mod", "Module Toggle Sound", cs.moduleToggleSound, ClientSettingsCatalog.ItemKind.SWITCH, needle);
            addClientIfMatches(clientSec, "snd_wel", "Welcome Sound", cs.welcomeSound, ClientSettingsCatalog.ItemKind.SWITCH, needle);
            addClientIfMatches(clientSec, "snd_wel_style", "Welcome Sound Style", cs.welcomeSoundStyle, ClientSettingsCatalog.ItemKind.BUTTON_GROUP, needle);
         }
         if (!clientSec.clientItems.isEmpty()) {
            out.add(clientSec);
         }
      }
      return out;
   }

   private static void addIfMatches(List<SoundCategory> list, SoundCategory cat, String needle) {
      if (needle.isEmpty() || categoryDisplayName(cat).toLowerCase().contains(needle) || cat.getCategoryName().toLowerCase().contains(needle)) {
         list.add(cat);
      }
   }

   private static void addClientIfMatches(
      SoundSection sec, String id, String label, Setting setting, ClientSettingsCatalog.ItemKind kind, String needle
   ) {
      if (setting == null) {
         return;
      }
      String desc = setting.getDescription() != null ? setting.getDescription() : "";
      if (needle.isEmpty() || label.toLowerCase().contains(needle) || desc.toLowerCase().contains(needle)) {
         sec.clientItems.add(new ClientSettingsCatalog.ClientItem(id, label, desc, kind, setting, null));
      }
   }
}
