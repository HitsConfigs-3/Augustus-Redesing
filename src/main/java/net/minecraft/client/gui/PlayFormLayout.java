package net.minecraft.client.gui;

import net.augustus.font.FontManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.components.GlassMenuButton;
import net.augustus.ui.modern.render.LucideIcon;
import net.minecraft.client.resources.I18n;

/** Form measurements are in scaled GUI coordinates, with the footer attached to the content. */
final class PlayFormLayout {
   final GuiScreen screen;
   final boolean compact;
   final int left, width, titleY, firstY, footerY, controlH, gap, half;

   PlayFormLayout(GuiScreen screen, int normalBody, int compactBody) {
      this.screen = screen;
      this.compact = screen.height < 310;
      this.width = Math.min(344, screen.width - 32);
      this.left = (screen.width - width) / 2;
      this.controlH = compact ? 20 : 25;
      this.gap = compact ? 5 : 8;
      this.half = (width - gap) / 2;
      int heading = compact ? 40 : 56;
      int body = compact ? compactBody : normalBody;
      this.titleY = (screen.height - heading - body - controlH) / 2;
      this.firstY = titleY + heading;
      this.footerY = firstY + body;
   }

   void draw(String titleKey) {
      PlaySelectionLayout.drawHeader(screen, text(titleKey), titleY, compact);
   }

   static String text(String key) {
      return I18n.format(key, new Object[0]);
   }

   GuiTextField field(int id, int y, String value, int limit, GuiTextField previous) {
      GuiTextField field = new GuiTextField(id, screen.fontRendererObj, left, y, width, controlH);
      field.setCustomFont(ClientMenuTab.menuBodyFont());
      field.setMaxStringLength(limit);
      field.setText(previous == null ? value : previous.getText());
      if (previous != null) {
         field.setCursorPosition(previous.getCursorPosition());
         field.setSelectionPos(previous.getSelectionEnd());
         field.setFocused(previous.isFocused());
      }
      return field;
   }

   void label(String key, int y) {
      ClientMenuTab.menuText(ClientMenuTab.menuFit(text(key), width), left, y - (compact ? 13 : 16), 0xFFF5F3FE);
   }

   void hint(String value, int y, boolean error) {
      ClientMenuTab.menuSmallText(FontManager.uiFit(ClientMenuTab.menuSmallFont(), value, width),
            left, y, error ? 0xFFFFA9AD : 0xFFD5D6E5);
   }

   GlassMenuButton button(int id, int x, int y, int w, String label, LucideIcon icon) {
      GlassMenuButton button = new GlassMenuButton(id, x, y, w, controlH, label);
      if (icon != null && ClientMenuTab.menuTextWidth(label) + 34 <= w) button.withIcon(icon);
      screen.buttonList.add(button);
      return button;
   }

   GlassMenuButton footer(String submit, LucideIcon icon) {
      GlassMenuButton primary = button(0, left + half + gap, footerY, width - half - gap, text(submit), icon)
            .withVariant(GlassMenuButton.Variant.PRIMARY);
      button(1, left, footerY, half, text("gui.cancel"), LucideIcon.ARROW_LEFT);
      return primary;
   }
}
