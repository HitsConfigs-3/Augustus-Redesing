package net.minecraft.client.gui;

import java.util.Locale;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.menu.MenuBackdrop;
import net.augustus.ui.modern.components.GlassMenuButton;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.augustus.utils.network.ProxyEntry;
import net.augustus.utils.shader.BackgroundShaderManager;

/** Shared geometry and presentation for the multiplayer and world lists. */
final class PlaySelectionLayout {
   final int left, listWidth, details, detailWidth, top, bottom, height;
   private final int width;
   private final int buttonHeight;
   private final int gap = 5;

   PlaySelectionLayout(int width, int height, int rightReserve) {
      int margin = Math.max(10, Math.min(26, width / 40));
      int usable = Math.min(1180, width - margin * 2 - rightReserve);
      int gutter = Math.max(12, Math.min(28, usable / 32));
      this.left = (width - rightReserve - usable) / 2;
      this.listWidth = Math.round((usable - gutter) * 0.58F);
      this.details = this.left + this.listWidth + gutter;
      this.detailWidth = usable - this.listWidth - gutter;
      this.top = height < 300 ? 52 : 66;
      this.bottom = height - 36;
      this.width = width;
      this.height = height;
      this.buttonHeight = height < 300 ? 19 : 23;
   }

   void position(GuiSlot list) {
      list.setDimensions(this.listWidth, this.height, this.top, this.bottom);
      list.setSlotXBoundsFromLeft(this.left);
   }

   void draw(GuiScreen screen, String title, String listLabel, int count) {
      MenuBackdrop backdrop = MenuBackdrop.getShared();
      BackgroundShaderManager shaders = Augustus.getInstance().getBackgroundShaderManager();
      if (shaders != null && shaders.isShaderBackdropActive() && shaders.renderActiveShaderFullscreen()) {
         backdrop.invalidateDraw();
      } else if (backdrop.isAvailable()) {
         backdrop.draw(0, 0, this.width, this.height, 1);
      } else {
         backdrop.invalidateDraw();
         Gui.drawRect(0, 0, this.width, this.height, UiTheme.menuPillFillBottomArgb());
      }
      GlassBackdrop.beginGlassFrame();
      BlurComponent.drawLiquidGlass(0, 0, this.width, this.height, 0, 0, 0, 0, 34, 0, 0, 0, 0, 0, 0, 0, 1.16F, 1);
      screen.drawGradientRect(0, 0, this.width, this.height,
            UiTheme.withAlpha(UiTheme.menuScrimTopArgb(), 102), UiTheme.withAlpha(UiTheme.menuScrimBottomArgb(), 180));
      GlassRenderer.drawRadialGlow(0, 0, this.width, this.height, 0, this.width * 0.1F, this.height * 0.06F,
            this.width * 0.55F, this.height * 0.5F, 2, 2.4F, UiTheme.withAlpha(UiTheme.accentColor(), 62));
      if (FontManager.uiTitle() != null) {
         FontManager.uiTitle().drawString(title.toUpperCase(Locale.ROOT), this.left, 12, ClientMenuTab.TEXT_BASE);
      }
      if (!ClientManagers.moduleManager.clientSettings.hideMainMenuAccountInfos.getValue()
            && screen.mc.getSession() != null && this.width >= 390) {
         ProxyEntry proxy = Augustus.getInstance().getProxy();
         String connection = proxy == null ? "Direct" : proxy.getHost() + ":" + proxy.getPort();
         String profile = screen.mc.getSession().getUsername() + "  •  " + connection;
         ClientMenuTab.menuTextRight(ClientMenuTab.menuFit(profile, (this.width - 2 * this.left) * 0.36F),
               this.details + this.detailWidth, 16, ClientMenuTab.TEXT_SUB);
      }
      ClientMenuTab.menuFadeDivider(this.left, 32, this.details + this.detailWidth - this.left);
      ClientMenuTab.menuSettingsSection(listLabel, this.left, this.top - 17);
      ClientMenuTab.menuTextRight(Integer.toString(count), this.left + this.listWidth - 10,
            this.top - 15, ClientMenuTab.TEXT_SUB);
      ClientMenuTab.menuColumnDivider((this.left + this.listWidth + this.details) * 0.5F, this.top - 17, this.bottom);
   }

   void selection(String title, String subtitle, String status, int statusColor) {
      ClientMenuTab.menuSettingsSection("DETAILS", this.details, this.top - 17);
      ClientMenuTab.menuHeading(ClientMenuTab.menuFit(ClientMenuTab.menuHeadingFont(), title, this.detailWidth),
            this.details, this.top + 5, ClientMenuTab.TEXT_BASE);
      this.detailLine(subtitle, this.top + 24, ClientMenuTab.TEXT_SUB);
      this.detailLine(status, this.top + 39, statusColor);
   }

   private void detailLine(String value, int y, int color) {
      ClientMenuTab.menuSmallText(ClientMenuTab.menuFit(ClientMenuTab.menuSmallFont(), value, this.detailWidth),
            this.details, y, color);
   }

   GlassMenuButton action(int id, String label, LucideIcon icon, int row, int column) {
      int y = this.top + 60 + row * (this.buttonHeight + this.gap);
      int half = (this.detailWidth - this.gap) / 2;
      int x = column == 1 ? this.details + half + this.gap : this.details;
      int w = column < 0 ? this.detailWidth : column == 0 ? half : this.detailWidth - half - this.gap;
      GlassMenuButton.Variant variant = id == 1 ? GlassMenuButton.Variant.PRIMARY
            : id == 2 ? GlassMenuButton.Variant.DANGER : GlassMenuButton.Variant.DEFAULT;
      GlassMenuButton button = new GlassMenuButton(id, x, y, w, this.buttonHeight, label).withVariant(variant);
      return w < 75 || ClientMenuTab.menuTextWidth(label) + 27 > w ? button : button.withIcon(icon);
   }

   GlassMenuButton back(String label) {
      return new GlassMenuButton(0, this.left, this.height - 28, 87, this.buttonHeight, label).withIcon(LucideIcon.ARROW_LEFT);
   }
}
