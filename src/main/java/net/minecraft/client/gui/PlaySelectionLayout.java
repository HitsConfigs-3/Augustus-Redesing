package net.minecraft.client.gui;

import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.menu.MenuBackdrop;
import net.augustus.ui.modern.components.GlassMenuButton;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.network.ProxyEntry;
import net.augustus.utils.render.BlurComponent;
import net.augustus.utils.shader.BackgroundShaderManager;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

/** One centered play menu. Library actions sit above the list; selection actions sit below it. */
final class PlaySelectionLayout {
   static final int ROW = 48;
   private final int width, height, left, right, titleY, toolbarY, top, bottom, actionsY, buttonH, gap;
   private final boolean multiplayer, empty, compact;
   private final int primaryWidth;
   private int toolsRight, actionsLeft;

   PlaySelectionLayout(int width, int height, boolean multiplayer, int count) {
      this.width = width;
      this.height = height;
      this.multiplayer = multiplayer;
      this.empty = count == 0;
      this.compact = height < 310;
      this.buttonH = compact ? 20 : 24;
      this.gap = compact ? 4 : 6;
      int span = Math.min(Math.max(480, Math.min(620, width * 58 / 100)), width - (multiplayer ? 76 : 32));
      this.left = (width - span) / 2;
      this.right = left + span;
      this.toolsRight = right;
      this.actionsLeft = left;
      this.primaryWidth = Math.min(184, span * 40 / 100);
      int heading = compact ? 26 : 36;
      int before = heading + buttonH + gap;
      int after = gap * 2 + buttonH + (compact ? 10 : 37);
      // At rest both ends of a long list should show complete rows, including at GUI scale 4.
      int minTitleY = compact ? 32 : 36;
      int capacity = Math.max(1, (height - minTitleY - before - after - 4) / ROW);
      int rowsH = Math.min(Math.max(1, count), capacity) * ROW + 4;
      this.titleY = empty ? height / 2 - 59 : Math.max(minTitleY, (height - rowsH - before - after) / 2);
      this.toolbarY = empty ? height / 2 + 16 : titleY + heading;
      this.top = toolbarY + buttonH + gap;
      this.bottom = top + rowsH;
      this.actionsY = bottom + gap * 2;
   }

   void position(GuiSlot list) {
      // GuiSlot reserves 7px on either side of the rows. Align the rows themselves to the buttons.
      list.setDimensions(right - left + 14, height, top, bottom);
      list.setSlotXBoundsFromLeft(left - 7);
      list.setEnabled(true);
      list.bindAmountScrolled();
   }

   static void reveal(GuiSlot list, int index) {
      if (index < 0 || index >= list.getSize()) return;
      int start = index * list.slotHeight;
      int end = start + list.slotHeight + 4 - (list.bottom - list.top);
      list.amountScrolled = Math.max(end, Math.min(start, list.amountScrolled));
      list.bindAmountScrolled();
   }

   static boolean insideRow(GuiSlot list, int y) {
      int offset = y - list.top + list.getAmountScrolled() - 4;
      return y >= list.top && y < list.bottom && offset >= 0 && offset % list.slotHeight < list.slotHeight - 4;
   }

   static int navigation(int key, GuiSlot list, int current) {
      int page = Math.max(1, (list.bottom - list.top - 4) / list.slotHeight);
      int next;
      switch (key) {
         case Keyboard.KEY_UP: next = current - 1; break;
         case Keyboard.KEY_DOWN: next = current + 1; break;
         case Keyboard.KEY_PRIOR: next = current - page; break;
         case Keyboard.KEY_NEXT: next = current + page; break;
         case Keyboard.KEY_HOME: next = 0; break;
         case Keyboard.KEY_END: next = list.getSize() - 1; break;
         default: return -1;
      }
      return Math.min(list.getSize() - 1, Math.max(0, next));
   }

   static String label(String key) {
      return I18n.format("augustus.play." + key, new Object[0]);
   }

   static void drawHeader(GuiScreen screen, String title, int titleY, boolean compact) {
      int width = screen.width;
      int height = screen.height;
      UiAnimation.beginFrame();
      net.augustus.ui.icons.IconManager.beginFrame();
      MenuBackdrop backdrop = MenuBackdrop.getShared();
      BackgroundShaderManager shaders = Augustus.getInstance().getBackgroundShaderManager();
      if (shaders != null && shaders.isShaderBackdropActive() && shaders.renderActiveShaderFullscreen()) {
         backdrop.invalidateDraw();
      } else if ((shaders == null || shaders.isCustomBackgroundEnabled()) && backdrop.isAvailable()) {
         backdrop.draw(0, 0, width, height, 1);
      } else {
         backdrop.invalidateDraw();
         Gui.drawRect(0, 0, width, height, UiTheme.menuPillFillBottomArgb());
      }
      GlassBackdrop.beginGlassFrame();
      BlurComponent.drawLiquidGlass(0, 0, width, height, 0, 0, 0, 0, 34, 0, 0, 0, 0, 0, 0, 0, 1.16F, 1);
      screen.drawGradientRect(0, 0, width, height, UiTheme.withAlpha(UiTheme.menuScrimTopArgb(), 106),
            UiTheme.withAlpha(UiTheme.menuScrimBottomArgb(), 180));
      GlassRenderer.drawRadialGlow(0, 0, width, height, 0, width * 0.5F, titleY,
            width * 0.37F, height * 0.46F, 2, 2, UiTheme.withAlpha(UiTheme.accentColor(), 54));
      if (titleY >= 32 && !ClientManagers.moduleManager.clientSettings.hideMainMenuAccountInfos.getValue()
            && screen.mc.getSession() != null && width >= 390) {
         ProxyEntry proxy = Augustus.getInstance().getProxy();
         String connection = proxy == null ? label("direct") : proxy.getHost() + ":" + proxy.getPort();
         String profile = screen.mc.getSession().getUsername() + "  •  " + connection;
         ClientMenuTab.menuTextRight(ClientMenuTab.menuFit(profile, width * 0.36F), width - 16, 16, ClientMenuTab.TEXT_SUB);
      }
      InterFontUtil face = FontManager.uiTitle();
      if (face != null) {
         float size = Math.min(compact ? 16 : 20, (width - 24) * face.getEffectiveSize() / Math.max(1, face.getStringWidth(title)));
         float titleW = face.getStringWidth(title) * size / face.getEffectiveSize();
         face.drawStringAtSize(title, (width - titleW) * 0.5F, titleY, size, 0xFFF9F8FF, false);
      }
   }

   void draw(GuiScreen screen, String title, int count, boolean scanning) {
      drawHeader(screen, title, titleY, compact);
      if (empty) {
         String message = label(multiplayer ? "emptyServers" : "emptyWorlds");
         ClientMenuTab.menuTextCentered(message, width * 0.5F, titleY + 35, ClientMenuTab.TEXT_SUB);
         if (scanning) ClientMenuTab.menuTextCentered(label("lan"), width * 0.5F, toolbarY + buttonH + 12, ClientMenuTab.TEXT_SUB);
         return;
      }
      String section = ClientMenuTab.menuFit(label(multiplayer ? "servers" : "worlds") + "  ·  " + count, toolsRight - left);
      float center = toolbarY + buttonH * 0.5F;
      ClientMenuTab.menuText(section, left, center - ClientMenuTab.menuTextHeight() * 0.5F, ClientMenuTab.TEXT_BASE);
      float statusX = left + ClientMenuTab.menuTextWidth(section) + 16;
      if (scanning && statusX + 80 < toolsRight) {
         GlassRenderer.drawCircle(statusX, center, 1.6F, UiTheme.accentSoftGlow());
         ClientMenuTab.menuSmallText(label("lan"), statusX + 6, center - ClientMenuTab.menuSmallHeight() * 0.5F, ClientMenuTab.TEXT_SUB);
      }
      if (!compact) {
         InterFontUtil small = ClientMenuTab.menuSmallFont();
         String hint = label(multiplayer ? "joinHint" : "playHint");
         if (multiplayer && count > 1 && small != null && small.getStringWidth(hint + label("moveHint")) < right - left) {
            hint += label("moveHint");
         }
         if (small != null) ClientMenuTab.menuSmallText(hint, (width - small.getStringWidth(hint)) * 0.5F,
               actionsY + buttonH + 12, ClientMenuTab.TEXT_SUB);
      }
   }

   static void row(float x, float y, float w, float h, boolean selected, float hover) {
      int accent = UiTheme.accentColor();
      int fill = UiTheme.lerpArgb(UiTheme.menuPillFillTopArgb(), accent, selected ? 0.24F : 0.07F * hover);
      int edge = selected ? UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.35F) : 0xFFFFFFFF;
      GlassRenderer.drawRoundedBox(x, y, w, h, 6, UiTheme.withAlpha(fill, selected ? 210 : (int)(116 + hover * 46)),
            UiTheme.withAlpha(edge, selected ? 215 : (int)(26 + hover * 54)), 0.85F);
      if (selected) GlassRenderer.drawRoundedRect(x + 3, y + 10, 2, h - 20, 1, edge);
   }

   GlassMenuButton back() {
      return new GlassMenuButton(0, 12, 10, 76, 22, I18n.format("gui.back", new Object[0])).withIcon(LucideIcon.ARROW_LEFT);
   }

   GlassMenuButton tool(int id, String key, LucideIcon icon) {
      String text = I18n.format(key, new Object[0]);
      int w = Math.min(145, Math.max(78, (int)ClientMenuTab.menuTextWidth(text) + 38));
      int x;
      if (empty) {
         w = Math.min(142, (right - left - gap) / 2);
         x = !multiplayer ? (width - w) / 2 : id == 3 ? width / 2 + gap / 2 : width / 2 - gap / 2 - w;
      } else {
         int limit = multiplayer ? (right - left - 82 - buttonH - gap * 2) / 2 : right - left - 110;
         w = id == 8 ? buttonH : Math.min(w, limit);
         x = toolsRight - w;
         toolsRight = x - gap;
      }
      GlassMenuButton button = button(id, text, icon, x, toolbarY, w);
      if (empty && id == 3) button.withVariant(GlassMenuButton.Variant.PRIMARY);
      button.visible = !empty || id != 8;
      return button;
   }

   GlassMenuButton action(int id, String key, LucideIcon icon) {
      String text = I18n.format(key, new Object[0]);
      int w = primaryWidth;
      int x = right - w;
      if (id != 1) {
         int limit = (right - left - primaryWidth - gap * 4) / 3;
         w = Math.min(limit, Math.max(74, (int)ClientMenuTab.menuTextWidth(text) + 38));
         if (w < 58) w = buttonH + 6;
         x = actionsLeft;
         actionsLeft += w + gap;
      }
      GlassMenuButton button = button(id, text, icon, x, actionsY, w);
      if (id == 1) button.withVariant(GlassMenuButton.Variant.PRIMARY);
      if (id == 2) button.withVariant(GlassMenuButton.Variant.DANGER);
      button.visible = !empty;
      return button;
   }

   private GlassMenuButton button(int id, String text, LucideIcon icon, int x, int y, int w) {
      GlassMenuButton button = new GlassMenuButton(id, x, y, w, buttonH, text);
      if (w <= buttonH + 6) return button.withIcon(icon).withIconOnly(true);
      if (ClientMenuTab.menuTextWidth(text) + 31 <= w) button.withIcon(icon);
      if (ClientMenuTab.menuTextWidth(text) * 0.78F > w - 16) {
         button.displayString = ClientMenuTab.menuFit(text, (w - 16) / 0.8F);
      }
      return button;
   }

   void tooltips(GuiScreen screen, int x, int y) {
      for (Object value : screen.buttonList) {
         GuiButton button = (GuiButton)value;
         if (button.visible && button.hovered && button.width <= buttonH + 6) {
            screen.drawHoveringText(java.util.Collections.singletonList(button.displayString), x, y);
            return;
         }
      }
   }
}
