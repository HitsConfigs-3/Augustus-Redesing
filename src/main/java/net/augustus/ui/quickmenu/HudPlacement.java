package net.augustus.ui.quickmenu;

/** Visible bounds relative to the HUD's anchor, and the space its percentage-based position reserves. */
public final class HudPlacement {
   public final float left, top, width, height, reserveX, reserveY;

   public HudPlacement(double scale, double left, double top, double width, double height, double reserveX, double reserveY) {
      this.left = (float)(left * scale);
      this.top = (float)(top * scale);
      this.width = (float)(width * scale);
      this.height = (float)(height * scale);
      this.reserveX = (float)(reserveX * scale);
      this.reserveY = (float)(reserveY * scale);
   }
}
