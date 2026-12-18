package net.augustus.config.share;

import java.io.IOException;
import net.augustus.clickgui.components.TextFieldComponent;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.settings.StringInputMode;
import net.augustus.ui.config.ConfigSystemPanel;
import net.augustus.ui.modern.components.ModernButton;
import net.augustus.ui.modern.components.ModernTextInput;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.render.KawaseBlurEngine;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;

/**
 * Modal "import a shared config" dialog: paste a {@code AUG1.…} code, a bare Base64/JSON payload, or an
 * {@code http(s)} link and it becomes a <b>new</b> config. The link is what Share hands out now, so it is the
 * expected input; a bare code still works because it is what the link resolves to.
 *
 * <p>WHY its own screen instead of a row inside the ClickGUI: the configs tab is painted inside
 * {@code MainClickGuiWindow}, which owns the mouse and the scissor for that area, so a text field drawn there
 * would have to be re-laid out and hit-tested by that class. A modal screen keeps the whole flow - field,
 * focus, Ctrl+V, Enter, error line, async download - in one place and works the same whether it is opened
 * from the ClickGUI tab or from the detached configs window. It is also the same pattern "Create Config"
 * already uses ({@code CreateConfigScreen}), so the glass popup, the blur invalidation and the
 * "return to the previous screen" behaviour match what the panel already looks like.
 *
 * <p>Nothing here decodes, downloads or writes on the render thread: {@link ConfigShareCodec#resolveAsync}
 * does the work and calls back on the Minecraft thread, where {@link ConfigSystemPanel#importSharedConfigJson}
 * writes the file and this dialog only shows the outcome.
 */
public class ConfigShareImportScreen extends GuiScreen {
   private static final float DIALOG_WIDTH = 392.0F;
   private static final float DIALOG_HEIGHT = 164.0F;
   private static final float PADDING = 16.0F;
   private static final float FIELD_HEIGHT = 28.0F;

   /**
    * How much pasted text is moved into the field automatically when the dialog opens. A real code can be
    * very long, but filling the field with megabytes of unrelated clipboard is not a shortcut, it is a stall.
    */
   private static final int CLIPBOARD_PREFILL_LIMIT = 1024 * 1024;

   private final GuiScreen parentScreen;
   private final ConfigSystemPanel configPanel;
   private final TextFieldComponent input = new TextFieldComponent("", StringInputMode.DEFAULT);
   private final ModernTextInput inputSkin = new ModernTextInput();
   private final ModernButton importButton = new ModernButton();
   private final ModernButton cancelButton = new ModernButton();

   private boolean busy;
   private String previewJson;
   private boolean clipboardOffered;
   private String statusText;
   private int statusColor = UiTheme.secondaryTextColor();

   public ConfigShareImportScreen(GuiScreen parentScreen, ConfigSystemPanel configPanel) {
      this.parentScreen = parentScreen;
      this.configPanel = configPanel;
   }

   @Override
   public void initGui() {
      super.initGui();
      Keyboard.enableRepeatEvents(true);
      this.input.setFocused(!this.busy && this.previewJson == null);
      // initGui also runs on a window resize, so the clipboard may only be read once: a second pass would
      // wipe whatever the user had already typed (or pasted) into the field.
      if (this.clipboardOffered) {
         return;
      }
      this.clipboardOffered = true;
      // The usual flow is "copy a code in Discord, click Import", so the clipboard is offered as a prefill -
      // but only when it actually looks like something this dialog can resolve.
      String clipboard = GuiScreen.getClipboardString();
      if (clipboard != null) {
         String trimmed = clipboard.trim();
         if (!trimmed.isEmpty()
            && trimmed.length() <= CLIPBOARD_PREFILL_LIMIT
            && (ConfigShareCodec.isShareCode(trimmed) || ConfigShareCodec.looksLikeUrl(trimmed) || trimmed.charAt(0) == '{')) {
            this.input.setText(trimmed);
            this.setStatus("Pulsa Vista previa o Enter para revisar la config", UiTheme.secondaryTextColor());
         }
      }
   }

   @Override
   public void onGuiClosed() {
      Keyboard.enableRepeatEvents(false);
      super.onGuiClosed();
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      UiAnimation.beginFrame();
      net.augustus.ui.icons.IconManager.beginFrame();
      KawaseBlurEngine.invalidateFrame();

      float x = this.dialogX();
      float y = this.dialogY();

      GlassRenderer.drawFloatingGlassPopup(
         x, y, DIALOG_WIDTH, DIALOG_HEIGHT, UiTheme.WINDOW_RADIUS, UiTheme.THICK_BORDER_THICKNESS, UiTheme.GLASS_BORDER_STRONG
      );

      FontManager.interBold.drawString("Import Config", (double)(x + PADDING), (double)(y + 14.0F), UiTheme.TEXT_PRIMARY);
      GlassRenderer.drawSeparator(x + PADDING, y + 36.0F, x + DIALOG_WIDTH - PADDING, y + 36.0F, UiTheme.SEPARATOR_THICKNESS, UiTheme.GLASS_DIVIDER);

      this.inputSkin.render(
         x + PADDING,
         y + 46.0F,
         DIALOG_WIDTH - PADDING * 2.0F,
         FIELD_HEIGHT,
         this.input,
         "Código AUG1… o enlace o código de la config",
         LucideIcon.LINK,
         mouseX,
         mouseY,
         FontManager.interMedium
      );

      FontManager.interRegular.drawString(
         fit(FontManager.interRegular, "Crea una config nueva; nunca sobrescribe una existente.", DIALOG_WIDTH - PADDING * 2.0F),
         (double)(x + PADDING),
         (double)(y + 82.0F),
         UiTheme.scaleAlpha(UiTheme.mutedTextColor(), 0.92F)
      );

      if (this.statusText != null) {
         FontManager.interMedium.drawString(
            fit(FontManager.interMedium, this.statusText, DIALOG_WIDTH - PADDING * 2.0F),
            (double)(x + PADDING),
            (double)(y + 98.0F),
            this.statusColor
         );
      }

      float buttonWidth = (DIALOG_WIDTH - PADDING * 2.0F - 8.0F) * 0.5F;
      float buttonY = y + DIALOG_HEIGHT - 40.0F;
      this.cancelButton.render(
         x + PADDING, buttonY, buttonWidth, 26.0F, "Cancelar", LucideIcon.CLOSE, ModernButton.Variant.GLASS, mouseX, mouseY
      );
      this.importButton.setEnabled(!this.busy);
      this.importButton.render(
         x + PADDING + buttonWidth + 8.0F,
         buttonY,
         buttonWidth,
         26.0F,
          this.busy ? "Leyendo…" : this.previewJson == null ? "Vista previa" : "Importar y cargar",
         this.busy ? LucideIcon.REFRESH_CW : LucideIcon.DOWNLOAD,
         ModernButton.Variant.PRIMARY,
         mouseX,
         mouseY
      );

      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      // Escape/Enter are handled here and never forwarded: GuiScreen.keyTyped would close us to our
      // parentScreen field instead of the screen we were opened from.
      if (keyCode == Keyboard.KEY_ESCAPE) {
         this.close();
         return;
      }
      if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
         this.confirm();
         return;
      }
      if (!this.busy && this.previewJson == null) this.input.keyTyped(typedChar, keyCode);
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      if (mouseButton != 0) {
         return;
      }
      float x = this.dialogX();
      float y = this.dialogY();
      if (!RenderUtil.isHovered(x, y, DIALOG_WIDTH, DIALOG_HEIGHT, mouseX, mouseY)) {
         // Clicking away from the dialog cancels it, like every other popup in the client.
         this.close();
         return;
      }
      if (this.inputSkin.isHovered(mouseX, mouseY)) {
         if (this.busy) return;
         this.previewJson = null;
         this.statusText = null;
         this.input.setFocused(true);
         // The field's own click handling only moves the caret when the click lands on the text itself; the
         // explicit setFocused above is what makes "click anywhere in the well and paste" work.
         this.input.mouseClicked(mouseX, mouseY, mouseButton);
         return;
      }
      this.input.setFocused(false);
      if (this.cancelButton.isHovered(mouseX, mouseY)) {
         this.close();
         return;
      }
      if (this.importButton.isHovered(mouseX, mouseY)) {
         this.confirm();
      }
   }

   /**
    * Starts the resolution. From here on the dialog only reacts to the codec's callbacks; the Import button
    * is disabled so a second click cannot start a second download.
    */
   private void confirm() {
      if (this.busy) {
         return;
      }
      if (this.previewJson != null) {
         this.importPreview();
         return;
      }
      String text = this.input.getText().trim();
      if (text.isEmpty()) {
         this.setStatus("Pega un código o un enlace primero", UiTheme.DANGER_ACCENT);
         return;
      }
      this.busy = true;
      this.input.setFocused(false);
      this.setStatus(
         ConfigShareCodec.looksLikeUrl(text) ? "Descargando el enlace…" : "Leyendo el código…",
         UiTheme.secondaryTextColor()
      );
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
      ConfigShareCodec.resolveAsync(text, this::onResolved, this::onFailed);
   }

   /**
    * Main thread (guaranteed by {@link ConfigShareCodec#resolveAsync}). The panel owns the write so the
    * naming rules ("never overwrite", sanitising, suffix) live in one place and the list/selection refresh
    * happens through the panel's own reload path.
    */
   private void onResolved(String json) {
      this.busy = false;
      if (this.mc.currentScreen != this) {
         // The dialog was closed while the download was in flight; do not write files from a dead dialog.
         return;
      }
      try {
         this.setStatus(this.configPanel.previewSharedConfig(json), UiTheme.TEXT_PRIMARY);
         this.previewJson = json;
      } catch (RuntimeException invalid) {
         this.onFailed("No se encontraron módulos válidos en esta config.");
      }
   }

   private void importPreview() {
      try {
         String name = this.configPanel.importSharedConfigJson(this.previewJson);
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
         ConfigSystemPanel.notifyConfigStatus("Config importada: §d" + name, NotificationLevel.INFO);
         this.configPanel.onShareImported(name);
         this.close();
      } catch (IllegalArgumentException invalid) {
         this.setStatus(invalid.getMessage(), UiTheme.DANGER_ACCENT);
      } catch (Throwable unexpected) {
         this.setStatus("No se pudo importar la config: " + unexpected.getClass().getSimpleName(), UiTheme.DANGER_ACCENT);
      }
   }

   private void onFailed(String message) {
      this.busy = false;
      if (this.mc.currentScreen != this) {
         return;
      }
      this.setStatus(message == null || message.isEmpty() ? "El código no es válido" : message, UiTheme.DANGER_ACCENT);
   }

   private void close() {
      this.input.setFocused(false);
      this.mc.displayGuiScreen(this.parentScreen);
   }

   private void setStatus(String text, int color) {
      this.statusText = text;
      this.statusColor = color;
   }

   private float dialogX() {
      ScaledResolution resolution = new ScaledResolution(this.mc);
      return ((float)resolution.getScaledWidth() - DIALOG_WIDTH) * 0.5F;
   }

   private float dialogY() {
      ScaledResolution resolution = new ScaledResolution(this.mc);
      return ((float)resolution.getScaledHeight() - DIALOG_HEIGHT) * 0.5F;
   }

   /** Trims a line to the dialog width; CustomFontUtil has no "fit to width" helper of its own. */
   private static String fit(CustomFontUtil font, String text, float maxWidth) {
      if (text == null) {
         return "";
      }
      if (font.getStringWidth(text) <= maxWidth) {
         return text;
      }
      String ellipsis = "...";
      float budget = maxWidth - font.getStringWidth(ellipsis);
      int end = text.length();
      while (end > 0 && font.getStringWidth(text.substring(0, end)) > budget) {
         end--;
      }
      return text.substring(0, end) + ellipsis;
   }
}
