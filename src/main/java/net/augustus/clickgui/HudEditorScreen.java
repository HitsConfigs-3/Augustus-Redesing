package net.augustus.clickgui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.config.VisualsConfigFile;
import net.augustus.font.FontManager;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.quickmenu.HudEditorKit;
import net.minecraft.client.gui.GuiScreen;

/**
 * The AUGUSTUS HUD editor (opened from the ClickGUI).
 *
 * <p>Every movable element is a {@link HudEditorKit} handle: a glass card with a Minecraft preview, a name
 * tab, a status pip and - when the module owns a scale setting - a resize grip. Left-drag moves it with
 * centre/edge alignment guides and light snapping, the grip resizes it, right-click toggles the module and
 * Esc returns to the ClickGUI.</p>
 */
public class HudEditorScreen extends GuiScreen {
   public HudEditorScreen() {
      this(null);
   }

   public HudEditorScreen(GuiScreen parent) {
      super(parent);
   }

   private void returnToMenu() {
      this.mc.displayGuiScreen(this.parentScreen != null ? this.parentScreen : Augustus.getInstance().getClickGui());
   }

   private static final float RADIUS = 9.0F;

   private final List<HudEditorKit.Widget> widgets = new ArrayList<HudEditorKit.Widget>();
   private HudEditorKit.Widget dragging;
   private HudEditorKit.Widget resizing;
   private HudEditorKit.Widget selected;
   private float dragOffsetX;
   private float dragOffsetY;
   private float resizeStartMouse;
   private float resizeStartFraction;
   private float guideX = -1.0F;
   private float guideY = -1.0F;
   private float age;

   @Override
   public void initGui() {
      super.initGui();
      this.allowUserInput = true;
      this.age = 0.0F;
      this.widgets.clear();
      this.widgets.addAll(HudEditorKit.build());
   }

   @Override
   public boolean doesGuiPauseGame() {
      return false;
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiAnimation.beginFrame();
      net.augustus.ui.icons.IconManager.beginFrame();
      this.age += UiAnimation.dt();
      drawRect(0, 0, this.width, this.height, 0x30000000);
      int accent = UiTheme.accentColor();

      for (int i = 0; i < this.widgets.size(); i++) {
         HudEditorKit.Widget w = this.widgets.get(i);
         float env = UiAnimation.easeOutCubic(UiAnimation.clamp01((this.age - (float)i * 0.05F) / 0.30F));
         HudEditorKit.drawFrame(w, w.screenX((float)this.width), w.screenY((float)this.height),
            (float)this.width, (float)this.height, w == this.dragging || w == this.selected, env, mouseX, mouseY);
      }
      if (this.dragging != null && !this.dragging.isActive()) {
         this.dragging = null;
      }
      if (this.selected != null && !this.selected.isActive()) {
         this.selected = null;
      }

      // Alignment guides while dragging.
      if (this.guideX >= 0.0F) {
         drawRect((int)this.guideX, 0, (int)this.guideX + 1, this.height, UiTheme.withAlpha(accent, 170));
      }
      if (this.guideY >= 0.0F) {
         drawRect(0, (int)this.guideY, this.width, (int)this.guideY + 1, UiTheme.withAlpha(accent, 170));
      }

      this.drawToolbar();
      this.drawBackPill(mouseX, mouseY);
      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void drawToolbar() {
      float x = 16.0F;
      float y = 14.0F;
      float w = Math.min((float)this.width - 32.0F, 322.0F);
      float h = 46.0F;
      GlassRenderer.drawSoftShadow(x, y, w, h, RADIUS, 12.0F, 4.0F, 0x66000000);
      GlassRenderer.drawMenuGlassBox(x, y, w, h, RADIUS,
         UiTheme.menuPillFillTopArgb(), UiTheme.menuPillFillBottomArgb(),
         UiTheme.GLASS_BORDER_STRONG, UiTheme.BORDER_THICKNESS, -9999.0F, -9999.0F, 0.0F, 1.0F, 0);
      GlassRenderer.drawCircle(x + 20.0F, y + 23.0F, 13.0F,
         UiTheme.withAlpha(UiTheme.accentColor(), 40), UiTheme.withAlpha(UiTheme.accentColor(), 150), 1.0F);
      LucideIcon.EDIT_HUD.drawCentered(x + 20.0F, y + 23.0F, 14.0F,
         UiTheme.lerpArgb(UiTheme.accentColor(), 0xFFFFFFFF, 0.35F), false);

      InterFontUtil bold = FontManager.interBold != null ? FontManager.interBold : FontManager.body();
      InterFontUtil body = FontManager.body();
      if (bold != null) {
         bold.drawStringAtSize("Editor de HUD", x + 40.0F, y + 10.0F, 13.0F, UiTheme.TEXT_PRIMARY, false);
      }
      if (body != null) {
         body.drawStringAtSize("Arrastra para mover · clic derecho activa · rueda del borde redimensiona",
            x + 14.0F, y + 30.0F, 8.5F, UiTheme.mutedTextColor(), false);
      }

      int activeCount = 0;
      for (HudEditorKit.Widget wg : this.widgets) {
         if (wg.isActive()) {
            activeCount++;
         }
      }
      String count = activeCount + " / " + this.widgets.size() + " activos";
      if (body != null) {
         float fs = 9.0F;
         float tw = body.getStringWidth(count) * (fs / Math.max(1.0F, body.getEffectiveSize()));
         float chipW = tw + 18.0F;
         float chipX = x + w - chipW - 10.0F;
         GlassRenderer.drawRoundedRect(chipX, y + h * 0.5F - 10.0F, chipW, 20.0F, 10.0F,
            UiTheme.withAlpha(UiTheme.accentColor(), 34));
         GlassRenderer.drawRoundedOutline(chipX, y + h * 0.5F - 10.0F, chipW, 20.0F, 10.0F, 1.0F,
            UiTheme.withAlpha(UiTheme.accentColor(), 120));
         body.drawStringAtSize(count, chipX + 9.0F, y + h * 0.5F - fs * 0.48F, fs, UiTheme.TEXT_SECONDARY, false);
      }
   }

   private void drawBackPill(int mouseX, int mouseY) {
      InterFontUtil face = FontManager.body();
      String text = "Volver al ClickGUI";
      float tw = textWidth(face, text, 10.0F);
      float pillW = tw + 40.0F;
      float pillH = 24.0F;
      float pillX = ((float)this.width - pillW) * 0.5F;
      float pillY = (float)this.height - 38.0F;
      boolean hovered = mouseX >= pillX && mouseX <= pillX + pillW && mouseY >= pillY && mouseY <= pillY + pillH;
      float h = UiTheme.smoothState("hud.back", hovered ? 1.0F : 0.0F);
      int accent = UiTheme.accentColor();

      GlassRenderer.drawSoftShadow(pillX, pillY, pillW, pillH, pillH * 0.5F, 9.0F, 3.0F, 0x66000000);
      GlassRenderer.drawMenuGlassBox(pillX, pillY, pillW, pillH, pillH * 0.5F,
         UiTheme.lerpArgb(UiTheme.menuPillFillTopArgb(), accent, 0.58F + 0.14F * h),
         UiTheme.lerpArgb(UiTheme.menuPillFillBottomArgb(), UiTheme.accentDeep(), 0.56F + 0.14F * h),
         UiTheme.withAlpha(UiTheme.lerpArgb(UiTheme.GLASS_BORDER_STRONG, accent, 0.6F + 0.3F * h), 210),
         UiTheme.BORDER_THICKNESS, (float)mouseX, (float)mouseY, 0.10F * h, pillW,
         UiTheme.lerpArgb(accent, 0xFFFFFFFF, 0.5F));
      LucideIcon.ARROW_LEFT.drawCentered(pillX + 16.0F, pillY + pillH * 0.5F, 11.0F, UiTheme.TEXT_PRIMARY, false);
      if (face != null) {
         face.drawStringAtSize(text, pillX + 28.0F, pillY + (pillH - 10.0F * 0.96F) * 0.5F, 10.0F, UiTheme.TEXT_PRIMARY, false);
      }
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      InterFontUtil face = FontManager.body();
      String text = "Volver al ClickGUI";
      float tw = textWidth(face, text, 10.0F);
      float pillW = tw + 40.0F;
      float pillH = 24.0F;
      float pillX = ((float)this.width - pillW) * 0.5F;
      float pillY = (float)this.height - 38.0F;
      if (mouseButton == 0 && mouseX >= pillX && mouseX <= pillX + pillW && mouseY >= pillY && mouseY <= pillY + pillH) {
         this.returnToMenu();
         return;
      }

      for (int i = this.widgets.size() - 1; i >= 0; i--) {
         HudEditorKit.Widget w = this.widgets.get(i);
         if (!w.isActive()) {
            continue;
         }
         float wx = w.screenX((float)this.width);
         float wy = w.screenY((float)this.height);
         if (mouseButton == 0 && HudEditorKit.isOverResizeGrip(w, wx, wy, mouseX, mouseY)) {
            this.resizing = w;
            this.selected = w;
            this.resizeStartMouse = (float)mouseX;
            this.resizeStartFraction = w.scaleFraction();
            return;
         }
         if (mouseX >= wx && mouseX <= wx + w.width() && mouseY >= wy && mouseY <= wy + w.height()) {
            this.selected = w;
            if (mouseButton == 0) {
               this.dragging = w;
               this.dragOffsetX = (float)mouseX - wx;
               this.dragOffsetY = (float)mouseY - wy;
            } else if (mouseButton == 1) {
               w.module.toggle();
            }
            return;
         }
      }
      this.selected = null;
      super.mouseClicked(mouseX, mouseY, mouseButton);
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      if (clickedMouseButton == 0 && this.resizing != null) {
         float span = Math.max(60.0F, this.resizing.width());
         float f = this.resizeStartFraction + ((float)mouseX - this.resizeStartMouse) / span;
         this.resizing.setScaleFromFraction(f);
      } else if (clickedMouseButton == 0 && this.dragging != null) {
         float nx = (float)mouseX - this.dragOffsetX;
         float ny = (float)mouseY - this.dragOffsetY;
         nx = Math.max(0.0F, Math.min((float)this.width - this.dragging.width(), nx));
         ny = Math.max(0.0F, Math.min((float)this.height - this.dragging.height(), ny));
         float[] snapped = this.snap(nx, ny, this.dragging);
         this.dragging.setFromScreen(snapped[0], snapped[1], (float)this.width, (float)this.height);
      }
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
   }

   /** Snaps a dragged handle to the screen centre and to the other handles, publishing the guide lines. */
   private float[] snap(float nx, float ny, HudEditorKit.Widget w) {
      this.guideX = -1.0F;
      this.guideY = -1.0F;
      float fbW = (float)this.width;
      float fbH = (float)this.height;
      float ww = w.width();
      float hh = w.height();
      float th = 5.0F;
      float cx = nx + ww * 0.5F;
      float cy = ny + hh * 0.5F;

      if (Math.abs(cx - fbW * 0.5F) < th) {
         nx = fbW * 0.5F - ww * 0.5F;
         this.guideX = fbW * 0.5F;
      }
      if (Math.abs(cy - fbH * 0.5F) < th) {
         ny = fbH * 0.5F - hh * 0.5F;
         this.guideY = fbH * 0.5F;
      }
      for (HudEditorKit.Widget o : this.widgets) {
         if (o == w) {
            continue;
         }
         float ox = o.screenX(fbW);
         float oy = o.screenY(fbH);
         float ocx = ox + o.width() * 0.5F;
         float ocy = oy + o.height() * 0.5F;
         if (this.guideX < 0.0F && Math.abs(nx + ww * 0.5F - ocx) < th) {
            nx = ocx - ww * 0.5F;
            this.guideX = ocx;
         }
         if (this.guideY < 0.0F && Math.abs(ny + hh * 0.5F - ocy) < th) {
            ny = ocy - hh * 0.5F;
            this.guideY = ocy;
         }
         if (this.guideX < 0.0F && Math.abs(nx - ox) < th) {
            nx = ox;
            this.guideX = ox;
         }
         if (this.guideY < 0.0F && Math.abs(ny - oy) < th) {
            ny = oy;
            this.guideY = oy;
         }
      }
      return new float[]{nx, ny};
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      if (state == 0 && (this.dragging != null || this.resizing != null)) {
         this.dragging = null;
         this.resizing = null;
         this.guideX = -1.0F;
         this.guideY = -1.0F;
         VisualsConfigFile.saveNow();
      }
      super.mouseReleased(mouseX, mouseY, state);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == 1) {
         this.returnToMenu();
         return;
      }
      super.keyTyped(typedChar, keyCode);
   }

   @Override
   public void onGuiClosed() {
      VisualsConfigFile.saveNow();
      super.onGuiClosed();
   }

   private static float textWidth(InterFontUtil face, String text, float size) {
      if (face == null) {
         return 0.0F;
      }
      float eff = Math.max(1.0F, face.getEffectiveSize());
      return face.getStringWidth(text) * (size / eff);
   }
}
