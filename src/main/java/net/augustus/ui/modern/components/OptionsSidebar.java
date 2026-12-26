package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;
import net.optifine.Lang;

/**
 * Clean Shadcn/HeroUI-style glass sidebar displaying the Options entries plus
 * Client Settings, with active highlight and scaled scissor scrolling.
 */
public class OptionsSidebar {
   public static final int ACTION_VIDEO_SETTINGS = 101;
   public static final int ACTION_CLIENT_SETTINGS = 9001;
   public static final int ACTION_SKIN = 110;
   public static final int ACTION_LANGUAGE = 102;
   public static final int ACTION_RESOURCE_PACKS = 105;
   public static final int ACTION_SUPER_SECRET = 8675309;
   public static final int ACTION_MUSIC_SOUNDS = 106;
   public static final int ACTION_CONTROLS = 100;
   public static final int ACTION_CHAT = 103;

   public static final class NavRow {
      public final int actionId;
      public final String label;
      public final LucideIcon icon;
      public final boolean isGroupHeader;
      public final boolean isDivider;
      public final boolean active;
      public final boolean hasTrailingChevron;

      public float x;
      public float y;
      public float w;
      public float h;

      private NavRow(int actionId, String label, LucideIcon icon, boolean isGroupHeader, boolean isDivider, boolean active, boolean chevron) {
         this.actionId = actionId;
         this.label = label;
         this.icon = icon;
         this.isGroupHeader = isGroupHeader;
         this.isDivider = isDivider;
         this.active = active;
         this.hasTrailingChevron = chevron;
      }

      public static NavRow header(String label) {
         return new NavRow(-999, label, null, true, false, false, false);
      }

      public static NavRow divider() {
         return new NavRow(-998, "", null, false, true, false, false);
      }

      public static NavRow item(int actionId, String label, LucideIcon icon, boolean active, boolean chevron) {
         return new NavRow(actionId, label, icon, false, false, active, chevron);
      }
   }

   private final List<NavRow> rows = new ArrayList<>();
   private final Map<Integer, Float> hoverMap = new HashMap<>();
   private float scrollY = 0.0F;
   private float contentHeight = 0.0F;

   private float viewX;
   private float viewY;
   private float viewW;
   private float viewH;

   public void rebuild() {
      this.rebuild(ACTION_VIDEO_SETTINGS);
   }

   public void rebuild(int activeActionId) {
      this.rows.clear();
      this.rows.add(NavRow.header(clean(I18n.format("options.title", new Object[0]), "Options")));
      this.rows.add(NavRow.item(ACTION_VIDEO_SETTINGS, clean(I18n.format("options.video", new Object[0]), "Video Settings"), LucideIcon.DEVICE_DESKTOP, activeActionId == ACTION_VIDEO_SETTINGS, false));
      this.rows.add(NavRow.item(ACTION_CLIENT_SETTINGS, "Client Settings", LucideIcon.PALETTE, activeActionId == ACTION_CLIENT_SETTINGS, false));
      this.rows.add(NavRow.item(ACTION_CONTROLS, clean(I18n.format("options.controls", new Object[0]), "Controls"), LucideIcon.KEYBOARD, activeActionId == ACTION_CONTROLS, false));
      this.rows.add(NavRow.item(ACTION_MUSIC_SOUNDS, clean(I18n.format("options.sounds", new Object[0]), "Music & Sounds"), LucideIcon.BROADCAST, activeActionId == ACTION_MUSIC_SOUNDS, false));
      this.rows.add(NavRow.item(ACTION_SKIN, clean(I18n.format("options.skinCustomisation", new Object[0]), "Skin Customization"), LucideIcon.SHIRT, activeActionId == ACTION_SKIN, false));

      this.rows.add(NavRow.divider());
      this.rows.add(NavRow.header(clean(Lang.get("of.options.other", "System"), "System")));
      this.rows.add(NavRow.item(ACTION_LANGUAGE, clean(I18n.format("options.language", new Object[0]), "Language"), LucideIcon.GLOBE, activeActionId == ACTION_LANGUAGE, false));
      this.rows.add(NavRow.item(ACTION_RESOURCE_PACKS, clean(I18n.format("options.resourcepack", new Object[0]), "Resource Packs"), LucideIcon.BOXES, activeActionId == ACTION_RESOURCE_PACKS, false));
      this.rows.add(NavRow.item(ACTION_CHAT, clean(I18n.format("options.chat.title", new Object[0]), "Chat Settings"), LucideIcon.USERS_GROUP, activeActionId == ACTION_CHAT, false));
      this.rows.add(NavRow.item(ACTION_SUPER_SECRET, "Super Secret Settings", LucideIcon.EYE, false, false));
   }

   private static String clean(String raw, String fallback) {
      if (raw == null || raw.trim().isEmpty()) {
         return fallback;
      }
      return raw.endsWith("...") ? raw.substring(0, raw.length() - 3) : raw;
   }

   public void handleWheel(int mouseX, int mouseY, int dWheel) {
      if (dWheel == 0 || !RenderUtil.isHovered(this.viewX, this.viewY, this.viewW, this.viewH, mouseX, mouseY)) {
         return;
      }
      float maxScroll = Math.max(0.0F, this.contentHeight - this.viewH);
      if (maxScroll <= 0.0F) {
         this.scrollY = 0.0F;
         return;
      }
      this.scrollY -= (float)dWheel * 0.2F;
      if (this.scrollY < 0.0F) {
         this.scrollY = 0.0F;
      } else if (this.scrollY > maxScroll) {
         this.scrollY = maxScroll;
      }
   }

   public void draw(float x, float y, float width, float height, int guiHeight, int mouseX, int mouseY) {
      this.viewX = x;
      this.viewY = y;
      this.viewW = width;
      this.viewH = height;

      if (width <= 24.0F || height <= 20.0F) {
         return;
      }

      float rowX = x + 8.0F;
      float rowW = Math.max(20.0F, width - 16.0F);
      float curY = 2.0F;
      for (int i = 0; i < this.rows.size(); i++) {
         NavRow row = this.rows.get(i);
         row.x = rowX;
         row.w = rowW;
         if (row.isDivider) {
            curY += 3.0F;
            row.y = curY;
            row.h = 1.0F;
            curY += 5.0F;
         } else if (row.isGroupHeader) {
            row.y = curY;
            row.h = 13.0F;
            curY += 15.0F;
         } else {
            row.y = curY;
            row.h = 19.0F;
            curY += 21.0F;
         }
      }
      this.contentHeight = curY + 2.0F;

      float maxScroll = Math.max(0.0F, this.contentHeight - height);
      if (this.scrollY > maxScroll) {
         this.scrollY = maxScroll;
      } else if (this.scrollY < 0.0F) {
         this.scrollY = 0.0F;
      }

      boolean inSidebar = RenderUtil.isHovered(x, y, width, height, mouseX, mouseY);
      int accent = UiTheme.accentColor();
      InterFontUtil bodyFont = FontManager.uiSmall();
      FontRenderer legacy = Minecraft.getMinecraft().fontRendererObj;

      WebOptionWidgets.pushScaledVerticalScissor(y, y + height, guiHeight);
      try {
         float drawBaseY = y - this.scrollY;
         for (int i = 0; i < this.rows.size(); i++) {
            NavRow row = this.rows.get(i);
            float ry = drawBaseY + row.y;
            row.y = ry;
            if (ry + row.h < y - 2.0F || ry > y + height + 2.0F) {
               continue;
            }

            if (row.isDivider) {
               GlassRenderer.drawSeparator(row.x + 4.0F, ry, row.x + row.w - 4.0F, ry, 1.0F, UiTheme.glassDivider());
               continue;
            }

            if (row.isGroupHeader) {
               if (bodyFont != null) {
                  bodyFont.drawVerticallyCenteredString(
                     FontManager.uiFit(bodyFont, row.label, row.w - 8.0F),
                     (double)(row.x + 6.0F),
                     (double)ry,
                     (double)row.h,
                     UiTheme.textMuted()
                  );
               } else {
                  legacy.drawStringWithShadow(legacy.trimStringToWidth(row.label, Math.round(row.w - 8.0F)), row.x + 6.0F, ry + 2.0F, UiTheme.textMuted());
               }
               continue;
            }

            boolean hovered = inSidebar && RenderUtil.isHovered(row.x, ry, row.w, row.h, mouseX, mouseY);
            float prevH = this.hoverMap.containsKey(row.actionId) ? this.hoverMap.get(row.actionId) : 0.0F;
            float hovT = UiTheme.smoothState(prevH, hovered ? 1.0F : 0.0F);
            this.hoverMap.put(row.actionId, hovT);

            if (row.active) {
               int fillTop = UiTheme.withAlpha(UiTheme.lerpArgb(MenuScreenSkin.fillTop(), accent, 0.22F + hovT * 0.10F), 155);
               int fillBot = UiTheme.withAlpha(UiTheme.lerpArgb(MenuScreenSkin.fillBottom(), accent, 0.14F), 165);
               int ring = UiTheme.withAlpha(UiTheme.lerpArgb(0xFFFFFFFF, accent, 0.45F), Math.round(145.0F + 75.0F * hovT));
               GlassRenderer.drawMenuGlassBox(
                  row.x, ry, row.w, row.h, 7.0F,
                  fillTop, fillBot, ring, 1.0F,
                  (float)mouseX, (float)mouseY, 0.14F * hovT, row.w * 0.5F,
                  UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F)
               );
            } else if (hovT > 0.02F) {
               GlassRenderer.drawRoundedBox(
                  row.x, ry, row.w, row.h, 7.0F,
                  UiTheme.withAlpha(UiTheme.lerpArgb(MenuScreenSkin.fillTop(), accent, 0.22F), Math.round(88.0F * hovT)),
                  UiTheme.withAlpha(0xFFFFFFFF, Math.round(32.0F * hovT)),
                  1.0F
               );
            }

            float iconSize = 10.0F;
            float textStartX = row.x + 8.0F;
            if (row.icon != null && row.icon.isAvailable()) {
               int iconCol = row.active
                  ? UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.45F)
                  : UiTheme.lerpArgb(UiTheme.textMuted(), UiTheme.textPrimary(), hovT * 0.9F);
               row.icon.draw(textStartX, ry + (row.h - iconSize) * 0.5F, iconSize, iconCol, false);
               textStartX += iconSize + 6.0F;
            }

            float rightReserve = row.hasTrailingChevron ? 15.0F : 6.0F;
            float maxTextW = Math.max(12.0F, row.x + row.w - rightReserve - textStartX);
            int txtCol = row.active ? UiTheme.textPrimary() : UiTheme.lerpArgb(UiTheme.textSecondary(), UiTheme.textPrimary(), hovT);
            if (bodyFont != null) {
               bodyFont.drawVerticallyCenteredString(
                  FontManager.uiFit(bodyFont, row.label, maxTextW),
                  (double)textStartX,
                  (double)ry,
                  (double)row.h,
                  txtCol
               );
            } else {
               legacy.drawStringWithShadow(legacy.trimStringToWidth(row.label, Math.round(maxTextW)), textStartX, ry + (row.h - 8.0F) * 0.5F, txtCol);
            }

            if (row.hasTrailingChevron && LucideIcon.CHEVRON_RIGHT.isAvailable()) {
               LucideIcon.CHEVRON_RIGHT.draw(
                  row.x + row.w - 13.0F,
                  ry + (row.h - 8.5F) * 0.5F,
                  8.5F,
                  UiTheme.lerpArgb(UiTheme.textMuted(), UiTheme.textPrimary(), hovT * 0.9F),
                  false
               );
            }
         }
      } finally {
         GlassRenderer.popScissor();
      }
   }

   public int hitTest(int mouseX, int mouseY) {
      if (!RenderUtil.isHovered(this.viewX, this.viewY, this.viewW, this.viewH, mouseX, mouseY)) {
         return -999;
      }
      for (int i = 0; i < this.rows.size(); i++) {
         NavRow row = this.rows.get(i);
         if (row.isGroupHeader || row.isDivider) {
            continue;
         }
         if (RenderUtil.isHovered(row.x, row.y, row.w, row.h, mouseX, mouseY)) {
            return row.actionId;
         }
      }
      return -999;
   }
}
