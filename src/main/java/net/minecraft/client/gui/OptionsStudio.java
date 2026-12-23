package net.minecraft.client.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.StringValue;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.components.ChatViewHelper;
import net.augustus.ui.modern.components.ControlsViewHelper;
import net.augustus.ui.modern.components.SoundsViewHelper;
import net.augustus.ui.modern.components.VideoOptionAdapter;
import net.augustus.ui.modern.components.WebOptionWidgets;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiOptions.GridEntry;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.Language;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.GameSettings.Options;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;

/** Contextual inspector. Buttons register the same bounds they use to draw, only for the current frame. */
final class OptionsStudio {
   private static final int WHITE = 0xFFF7F7FF, MUTED = 0xFFCED2E2;
   private static final ResourceLocation FLAGS = new ResourceLocation("augustus", "textures/settings/flags.png");
   private static final Set<String> REGIONS = new HashSet<>(java.util.Arrays.asList(Locale.getISOCountries()));
   private static final ResourceLocation[] ART = new ResourceLocation[4];
   static {
      for (int i = 0; i < ART.length; i++) ART[i] = new ResourceLocation("augustus", "textures/settings/landscape" + i + ".png");
   }
   private final ShaderGallery shaders = new ShaderGallery();
   private final Set<String> favorites = new HashSet<>();
   private final List<Hit> hits = new ArrayList<>();
   private File favoritesFile;
   private int mx, my;
   private static final class Hit {
      final float x, y, w, h;
      final Runnable action;
      Hit(float x, float y, float w, float h, Runnable action) {
         this.x = x; this.y = y; this.w = w; this.h = h; this.action = action;
      }
      boolean contains(int px, int py) { return px >= x && px < x + w && py >= y && py < y + h; }
   }

   void beginFrame() { hits.clear(); }
   void close() { beginFrame(); shaders.clear(); }

   boolean click(int x, int y) {
      for (Hit hit : hits) {
         if (hit.contains(x, y)) {
            hit.action.run();
            return true;
         }
      }
      return false;
   }

   private static String text(String id) {
      return I18n.format("augustus.settings." + id, new Object[0]);
   }

   static String localized(String label) {
      if (label == null || label.isEmpty()) return "";
      String key = "augustus.label." + label.replace(' ', '_');
      Object value = I18n.getLocaleProperties().get(key);
      return value instanceof String ? (String)value : label;
   }

   void loadFavorites(Minecraft mc) {
      if (favoritesFile != null) return;
      favoritesFile = new File(mc.mcDataDir, "augustus/settings/favorite-languages.txt");
      if (favoritesFile.isFile()) {
         try { favorites.addAll(Files.readAllLines(favoritesFile.toPath(), StandardCharsets.UTF_8)); }
         catch (IOException ignored) { }
      }
   }

   boolean favorite(Language lang) { return favorites.contains(lang.getLanguageCode()); }
   void toggleFavorite(Language lang) {
      String code = lang.getLanguageCode();
      if (!favorites.remove(code)) favorites.add(code);
      try {
         Files.createDirectories(favoritesFile.toPath().getParent());
         Files.write(favoritesFile.toPath(), favorites, StandardCharsets.UTF_8);
      } catch (IOException ignored) { }
   }

   void flag(Minecraft mc, Language lang, int x, int y) {
      String code = lang.getLanguageCode();
      String country = code.substring(code.lastIndexOf('_') + 1).toLowerCase(Locale.ROOT);
      if (country.length() != 2 || !REGIONS.contains(country.toUpperCase(Locale.ROOT))) {
         LucideIcon.GLOBE.drawCentered(x + 8, y + 6, 12, MUTED);
         return;
      }
      mc.getTextureManager().bindTexture(FLAGS);
      GlStateManager.color(1, 1, 1, 1);
      Gui.drawScaledCustomSizeModalRect(x, y, (country.charAt(1) - 'a') * 32, (country.charAt(0) - 'a') * 24,
            32, 24, 16, 12, 832, 624);
   }

   boolean modified(GameSettings gs, GridEntry e) {
      if (e == null) return false;
      if (e.videoOption != null) return OptionDefaults.changed(gs, e.videoOption);
      if (e.keyBinding != null) return e.keyBinding.getKeyCode() != e.keyBinding.getKeyCodeDefault();
      if (e.soundCategory != null) return gs.getSoundLevel(e.soundCategory) < 0.999F;
      if (e.clientItem == null) return false;
      Object setting = e.clientItem.setting;
      if (setting instanceof BooleanValue) return ((BooleanValue)setting).isModified();
      if (setting instanceof DoubleValue) return ((DoubleValue)setting).isModified();
      return setting instanceof StringValue && ((StringValue)setting).isModified();
   }

   private static void art(Minecraft mc, ResourceLocation texture, int x, int y, int w, int h) {
      mc.getTextureManager().bindTexture(texture);
      GlStateManager.color(1, 1, 1, 1);
      Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, w, h, w, h);
   }

   void shaderRow(GuiOptions gui, GridEntry row, boolean selected, String name, float lightRowT) {
      ShaderGallery.Cover cover = shaders.get(name);
      int x = Math.round(row.x) + 6, y = Math.round(row.y) + 7;
      int w = Math.min(100, (int)row.w / 3);
      boolean plain = name.equals("OFF") || name.equals("(internal)");
      if (cover != null && cover.texture != null) {
         art(gui.mc, cover.texture, x + (w - 44) / 2, y, 44, 44);
      } else {
         art(gui.mc, ART[plain ? row.shaderIndex % 2 : 2 + (name.hashCode() & 1)], x, y, w, 44);
      }
      String summary = cover == null ? "..." : !cover.compatible ? text("checkPack")
            : plain ? text("builtin") : text("stages") + " " + cover.stages + "   ·   " + text("load") + " " +
            text(cover.stages > 45 ? "high" : cover.stages > 15 ? "medium" : "low");
      float L = UiAnimation.clamp01(lightRowT);
      int ink = UiTheme.lerpArgb(WHITE, 0xFF15131E, L);
      int subInk = UiTheme.lerpArgb(MUTED, 0xFF3B3545, L);
      WebOptionWidgets.drawFittedLeft(row.title, x + w + 10, y + 4, row.w - w - 48, 17, ink, false);
      WebOptionWidgets.drawFittedLeft(summary, x + w + 10, y + 23, row.w - w - 30, 15, subInk, true);
      if (selected) LucideIcon.CIRCLE_CHECK.drawCentered(row.x + row.w - 14, y + 12, 13,
            UiTheme.lerpArgb(UiTheme.accentSoftGlow(), 0xFF8E1B2B, L * 0.6F));
   }

   private void action(float x, float y, float w, String label, Runnable run) {
      Hit hit = new Hit(x, y, w, 21, run);
      hits.add(hit);
      boolean hot = hit.contains(mx, my);
      GlassRenderer.drawRoundedBox(x, y, w, 21, 4, hot ? UiTheme.withAlpha(UiTheme.accentColor(), 132) : 0x24FFFFFF,
            hot ? UiTheme.accentSoftGlow() : 0x38FFFFFF, 0.8F);
      WebOptionWidgets.drawFittedCentered(label, x + 3, y, w - 6, 21, WHITE, true);
   }

   private static void line(String value, int x, int y, int width) {
      WebOptionWidgets.drawFittedLeft(value, x, y, width, 14, MUTED, true);
   }

   void draw(GuiOptions gui, int section, int tab, boolean search, GridEntry row, String title, String[] lines,
         int x, int y, int w, int h, int mouseX, int mouseY) {
      this.mx = mouseX;
      this.my = mouseY;
      GameSettings gs = gui.game_settings_1;
      int bottom = y + h - 10;
      GlassRenderer.drawRoundedBox(x, y, w, h, 8, 0x780E0E1C, 0x29FFFFFF, 0.85F);
      x += 11; y += 10; w -= 22;
      if (search && row != null) {
         if (row.videoOption != null) section = row.videoOption.name().startsWith("CHAT_") ? 103 : 101;
         else if (row.clientItem != null) section = 9001;
         else if (row.keyBinding != null) section = 100;
         else if (row.soundCategory != null) section = 106;
         else if (row.languageEntry != null) section = 102;
         else if (row.packEntry != null || row.isDefaultPack) section = 105;
         else if (row.isShaderRow) { section = 101; tab = 6; }
      }
      boolean shader = section == 101 && (row != null && row.isShaderRow || tab == 6 && !search);
      boolean performance = section == 101 && (tab == 3 && !search || row != null && row.isPerformance());
      String heading = shader ? text("shaders") : text("tab." + section);
      if (performance && row == null) {
         heading = text("perf.title");
         lines = new String[]{text("perf.info")};
      }
      if (row != null && row.videoOption != null) heading = VideoOptionAdapter.getLabel(gs, row.videoOption);
      else if (row != null && row.clientItem != null) heading = row.clientItem.label;
      else if (row != null && row.keyBinding != null) heading = PlayFormLayout.text(row.keyBinding.getKeyDescription());
      else if (title != null && !title.isEmpty()) heading = title;
      ClientMenuTab.menuHeading(ClientMenuTab.menuFit(ClientMenuTab.menuHeadingFont(), localized(heading), w), x, y, WHITE);
      y += 22;
      if (modified(gs, row)) {
         action(x, bottom - 21, w, text("restore"), () -> gui.resetRow(row));
         bottom -= 28;
      }
      if (section == 101 && !shader) {
         if (bottom - y >= 95) {
            int imageH = Math.min(108, (bottom - y) / 3);
            art(gui.mc, ART[gs.fancyGraphics ? gs.ambientOcclusion > 1 ? 2 : 1 : 0], x, y, w, imageH);
            if (row != null && row.videoOption == Options.RENDER_DISTANCE) {
               float fog = 1 - Math.min(1, gs.renderDistanceChunks / 18.0F);
               Gui.drawRect(x, y, x + w, y + imageH, UiTheme.withAlpha(0xFFDCE7ED, Math.round(160 * fog)));
            }
            y += imageH + 6;
         }
         if (!performance && bottom - y >= 48) {
            int slot = (w - 8) / 3;
            for (int i = 0; i < 3; i++) {
               final int index = i;
               action(x + i * (slot + 4), bottom - 21, slot, text("profile." + i), () -> gui.applyPerformanceProfile(index));
            }
            if (bottom - y >= 74) {
               line(text("profiles"), x, bottom - 39, w);
               bottom -= 16;
            }
            bottom -= 28;
         }
         if (row != null && row.videoOption != null) {
            Options opt = row.videoOption;
            if (y + 14 <= bottom) line(text("current") + " " + VideoOptionAdapter.getValueText(gs, opt), x, y, w);
            y += 15;
            if (y + 14 <= bottom) line(text("default") + " " + OptionDefaults.description(opt), x, y, w);
            y += 18;
            int cost = cost(opt);
            if (y + 32 <= bottom) {
               meter(x, y, w, text("fps"), cost);
               meter(x, y + 15, w, text("memory"), opt == Options.RENDER_DISTANCE || opt == Options.MIPMAP_LEVELS ? 5 : Math.max(1, cost - 2));
               y += 35;
            }
            if (cost >= 4 && y + 14 <= bottom) {
               line(text("recommend"), x, y, w);
               y += 16;
            }
         }
      } else if (section == 9001 && bottom - y >= 58) {
         int ph = Math.min(108, (bottom - y) * 2 / 3);
         art(gui.mc, ART[3], x, y, w, ph);
         float radius = Math.min(10, (float)ClientManagers.moduleManager.clickGui.cornerRadius.getValue());
         BlurComponent.drawLiquidGlass(x + 9, y + 7, w - 18, ph - 14, radius, radius, radius, radius,
               UiTheme.blurRadius(), 0, 0, 0, 0, 0, 0, 0, 1, UiTheme.glassOpacity());
         GlassRenderer.drawRoundedBox(x + 9, y + 7, w - 18, ph - 14, radius,
               UiTheme.withAlpha(UiTheme.menuPillFillTopArgb(), (int)(UiTheme.glassOpacity() * 210)), UiTheme.accentSoftGlow(), 1);
         LucideIcon.PALETTE.drawCentered(x + 24, y + ph / 2, 14, UiTheme.accentSoftGlow());
         WebOptionWidgets.drawFittedLeft(text("preview"), x + 40, y, w - 55, ph, WHITE, false);
         y += ph + 5;
         if (y + 15 < bottom) {
            line(text("opacity") + " " + Math.round(UiTheme.glassOpacity() * 100) + "%   ·   " + text("blur") + " " + Math.round(UiTheme.blurRadius()), x, y, w);
            y += 19;
         }
      } else if (section == 100) {
         y = keyboard(gui, x, y, w, bottom, row);
      } else if (section == 106 && bottom - y > 34) {
         action(x, y, (w - 5) / 2, text("test"), () -> SoundsViewHelper.playTestTone(gui.mc));
         action(x + (w + 5) / 2, y, (w - 5) / 2, text("mute"), () -> SoundsViewHelper.toggleMuteAll(gs));
         y += 29;
      } else if (section == 102 && bottom - y > 45) {
         Language lang = row != null && row.languageEntry != null ? row.languageEntry : gui.mc.getLanguageManager().getCurrentLanguage();
         if (lang == null) {
            line(text("missingLanguages"), x, y, w);
            return;
         }
         flag(gui.mc, lang, x, y);
         line(lang.getLanguageCode(), x + 23, y, w - 23);
         y += 20;
         String sample = sample(lang);
         boolean bidi = gui.fontRendererObj.getBidiFlag();
         gui.fontRendererObj.setBidiFlag(lang.isBidirectional());
         gui.fontRendererObj.drawStringWithShadow(gui.fontRendererObj.trimStringToWidth(sample, w), x, y, WHITE);
         gui.fontRendererObj.setBidiFlag(bidi);
         y += 19;
      } else if (section == 103 && bottom - y >= 72) {
         action(x, y, w, text(gui.chatPreviewFocused ? "focused" : "idle"), () -> gui.chatPreviewFocused = !gui.chatPreviewFocused);
         int previewH = Math.min(135, bottom - y - 22);
         ChatViewHelper.drawLiveChatPreview(x, y + 21, w, previewH, gs, gui.chatPreviewFocused);
         y += 26 + previewH;
      } else if (section == 105) {
         if (row != null && row.packEntry != null && bottom - y > 55) {
            int size = Math.min(92, (bottom - y) / 2);
            row.packEntry.bindTexturePackIcon(gui.mc.getTextureManager());
            GlStateManager.color(1, 1, 1, 1);
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, size, size, size, size);
            line(text(row.packEntry.getPackFormat() == 1 ? "compatible" : "incompatible"), x + size + 7, y + 2, w - size - 7);
            if (row.packActiveSide) line(text("priority") + " " + (row.packIndex + 1), x + size + 7, y + 20, w - size - 7);
            y += size + 7;
         }
      } else if (shader) {
         lines = new String[]{text("shaderInfo")};
      }
      String description = lines == null ? "" : String.join(" ", lines).trim();
      if (description.isEmpty()) description = text("summary." + section);
      for (String part : FontManager.uiWrap(ClientMenuTab.menuSmallFont(), localized(InterFontUtil.stripFormatting(description)), w)) {
         if (y + 14 > bottom) break;
         line(part, x, y, w);
         y += 14;
      }
   }

   private static int cost(Options option) {
      switch (option) {
         case RENDER_DISTANCE: case AA_LEVEL: case GRAPHICS: return 5;
         case MIPMAP_LEVELS: case AF_LEVEL: case CLOUDS: case DYNAMIC_LIGHTS: case AMBIENT_OCCLUSION: return 4;
         case PARTICLES: case TREES: case ENTITY_SHADOWS: case CHUNK_UPDATES: return 3;
         case GAMMA: case GUI_SCALE: case VIEW_BOBBING: case SHOW_FPS: return 1;
         default: return 2;
      }
   }

   private static void meter(int x, int y, int width, String title, int level) {
      line(title, x, y, width - 66);
      for (int i = 0; i < 5; i++) {
         GlassRenderer.drawRoundedRect(x + width - 60 + i * 12, y + 5, 10, 4, 2,
               i >= level ? 0x30FFFFFF : level >= 4 ? 0xFFFFBF86 : UiTheme.accentSoftGlow());
      }
   }

   private static final String[] KEYS = {"1234567890", "QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};
   private int keyboard(GuiOptions gui, int x, int y, int width, int bottom, GridEntry row) {
      int keySize = Math.min(width / 10, (bottom - y - 16) / 4);
      if (keySize < 11) return y;
      KeyBinding listening = gui.activeKeybindListen;
      String status = listening == null ? text("conflicts") + ": " + ControlsViewHelper.countConflicts(gui.game_settings_1)
            : text("bind") + " " + PlayFormLayout.text(listening.getKeyDescription());
      for (String chars : KEYS) {
         int kx = x + (width - chars.length() * keySize) / 2;
         for (char ch : chars.toCharArray()) {
            String label = Character.toString(ch);
            int code = Keyboard.getKeyIndex(label);
            KeyBinding bound = null;
            int count = 0;
            for (KeyBinding kb : gui.game_settings_1.keyBindings) {
               if (kb.getKeyCode() == code) { bound = kb; count++; }
            }
            final KeyBinding action = bound;
            Hit hit = new Hit(kx, y, keySize - 2, keySize - 2, () -> {
               if (listening != null) gui.bind(listening, code);
               else if (action != null) gui.inspectBinding(action);
            });
            hits.add(hit);
            boolean hover = hit.contains(mx, my);
            if (hover && bound != null) status = PlayFormLayout.text(bound.getKeyDescription());
            boolean active = row != null && row.keyBinding != null && row.keyBinding.getKeyCode() == code;
            int fill = count > 1 ? 0xAAAB3750 : active || hover ? UiTheme.accentColor() : count > 0 ? 0x52FFFFFF : 0x19FFFFFF;
            GlassRenderer.drawRoundedBox(kx, y, hit.w, hit.h, 3, fill, 0, 0);
            WebOptionWidgets.drawFittedCentered(label, kx, y, hit.w, hit.h, WHITE, true);
            kx += keySize;
         }
         y += keySize;
      }
      line(status, x, y + 1, width);
      return y + 19;
   }

   private static String sample(Language lang) {
      String code = lang.getLanguageCode();
      switch (code.substring(0, Math.min(2, code.length()))) {
         case "es": return "Jugar  ·  Opciones  ·  Volver";
         case "fr": return "Jouer  ·  Options  ·  Retour";
         case "de": return "Spielen  ·  Optionen  ·  Zurück";
         case "it": return "Gioca  ·  Opzioni  ·  Indietro";
         case "pt": return "Jogar  ·  Opções  ·  Voltar";
         case "en": return "Play  ·  Options  ·  Back";
         default: return lang.toString();
      }
   }
}
