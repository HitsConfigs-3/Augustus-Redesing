package net.minecraft.client.gui;

import net.augustus.ui.modern.components.VideoOptionAdapter;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.GameSettings.Options;
import net.optifine.config.Config;

/** Mirrors GameSettings.resetSettings without constructing a second set of global KeyBindings. */
final class OptionDefaults {
   private OptionDefaults() {}

   static float value(Options opt) {
      switch (opt) {
         case RENDER_DISTANCE: return 8;
         case FOV: return 70;
         case FRAMERATE_LIMIT: return opt.getValueMax();
         case MIPMAP_LEVELS: return 4;
         case FOG_START: return 3;
         case CONNECTED_TEXTURES: case AMBIENT_OCCLUSION: return 2;
         case AUTOSAVE_TICKS: return 4000;
         case CHAT_HEIGHT_UNFOCUSED: return 0.44366196F;
         case SENSITIVITY: return 0.5F;
         case SMOOTH_WORLD: return Config.isSingleProcessor() ? 1 : 0;
         case ADVANCED_TOOLTIPS: case INVERT_MOUSE: case TOUCHSCREEN: case FORCE_UNICODE_FONT:
         case REDUCED_DEBUG_INFO: case USE_VBO: case USE_FULLSCREEN: case ANAGLYPH:
         case CLEAR_WATER: case BETTER_SNOW: case NATURAL_TEXTURES: case SMOOTH_FPS:
         case FAST_RENDER: case FAST_MATH: case CHUNK_UPDATES_DYNAMIC: case SMART_ANIMATIONS:
         case RENDER_REGIONS: case LAZY_CHUNK_LOADING: case LAGOMETER: case PROFILER: case SHOW_FPS:
         case GAMMA: case CLOUD_HEIGHT: return 0;
         case GRAPHICS: case SCREENSHOT_SIZE: case CHUNK_UPDATES: return 1;
         default:
            switch (VideoOptionAdapter.controlKindFor(opt)) {
               case SWITCH: case SLIDER_STEPPER: return 1;
               default: return 0;
            }
      }
   }

   static float current(GameSettings gs, Options opt) {
      switch (opt) {
         case AUTOSAVE_TICKS: return gs.ofAutoSaveTicks;
         case CHUNK_UPDATES: return gs.ofChunkUpdates;
         case SCREENSHOT_SIZE: return gs.ofScreenshotSize;
         case GUI_SCALE: return gs.guiScale;
         default:
            switch (VideoOptionAdapter.controlKindFor(opt)) {
               case SWITCH: return VideoOptionAdapter.isBooleanOn(gs, opt) ? 1 : 0;
               case SLIDER: case SLIDER_STEPPER: case NUMBER_STEPPER: return gs.getOptionFloatValue(opt);
               default: return VideoOptionAdapter.getChoiceIndex(gs, opt);
            }
      }
   }

   static boolean changed(GameSettings gs, Options opt) {
      return Math.abs(current(gs, opt) - value(opt)) > 0.0001F;
   }

   static String description(Options opt) {
      int index = (int)value(opt);
      if (opt == Options.AUTOSAVE_TICKS) return "4000 ticks";
      if (opt == Options.FRAMERATE_LIMIT) return PlayFormLayout.text("options.framerateLimit.max");
      switch (VideoOptionAdapter.controlKindFor(opt)) {
         case SWITCH: return PlayFormLayout.text(index == 0 ? "options.off" : "options.on");
         case SLIDER_STEPPER: case SLIDER: return opt == Options.FOV ? "70°" : Math.round(value(opt) * 100) + "%";
         case NUMBER_STEPPER: return Integer.toString(index);
         default:
            String[] names = VideoOptionAdapter.getChoices(opt);
            return index < names.length ? names[index] : Integer.toString(index);
      }
   }

   static void reset(GameSettings gs, Options opt) {
      if (!changed(gs, opt)) return;
      float target = value(opt);
      switch (opt) {
         case AUTOSAVE_TICKS: gs.ofAutoSaveTicks = (int)target; break;
         case CHUNK_UPDATES: gs.ofChunkUpdates = (int)target; break;
         case SCREENSHOT_SIZE: gs.ofScreenshotSize = (int)target; break;
         case GUI_SCALE: gs.guiScale = 0; break;
         default:
            switch (VideoOptionAdapter.controlKindFor(opt)) {
               case SWITCH: gs.setOptionValue(opt, 1); break;
               case SLIDER: case SLIDER_STEPPER: case NUMBER_STEPPER: gs.setOptionFloatValue(opt, target); break;
               default: VideoOptionAdapter.selectChoiceIndex(gs, opt, (int)target);
            }
      }
      gs.saveOptions();
   }

}
