package net.augustus.ui;

import java.awt.Color;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import net.augustus.Augustus;
import net.augustus.font.FontManager;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.menu.MenuBackdrop;
import net.augustus.ui.modern.font.InterFontUtil;
import net.augustus.ui.modern.render.GlassBackdrop;
import net.augustus.ui.modern.render.GlassRenderer;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.utils.render.BlurComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;

/** Shared Options navigation, page bounds, feedback and keyboard hints. */
public class TabbedMenuScreen extends AugustusGuiScreen {
    public static final int TAB_BUTTON_HEIGHT = 24;
    public static final int HEADER_HEIGHT = 44;
    public static final int TAB_SPACING = 4;
    public static final int SIDEBAR_WIDTH = 152;

    private static final float TOP_BAR_H = 30.0F;
    private static final float MAX_PAGE_WIDTH = 1240.0F;
    private float viewportScale = 1.0F;
    private boolean navigationClick;

    private final List tabs;
    private final MenuBackdrop backdrop = MenuBackdrop.getShared();
    private final List subTabRects = new java.util.ArrayList();
    private int selectedTabIndex;

    private static TabbedMenuScreen activeFrame;
    private static float layoutPad = 14.0F;
    private static float layoutGap = 10.0F;
    private static float layoutRow = 24.0F;
    private static float layoutHeaderTop = 12.0F;
    private static float layoutRailX = 14.0F;
    private static float layoutRailW = 0.0F;
    private static float layoutRailTop = 52.0F;
    private static float layoutContentX = 14.0F;
    private static float layoutContentW = 900.0F;
    private static float layoutHeaderY = 12.0F;
    private static float layoutUnit = 1.0F;
    private static float layoutTabY = 46.0F;
    private static float layoutTabH = 34.0F;
    private static float layoutSubTabY = 0.0F;
    private static float layoutSubTabH = 0.0F;
    private static float layoutBodyTop = 90.0F;
    private static float layoutBodyBottom = 520.0F;
    private static float layoutMouseX = -9999.0F;
    private static float layoutMouseY = -9999.0F;

    public static float pad() {
        return layoutPad;
    }

    public static float gap() {
        return layoutGap;
    }

    public static float rowH() {
        return layoutRow;
    }

    public static float railX() {
        return layoutRailX;
    }

    public static float railW() {
        return layoutRailW;
    }

    public static float railTop() {
        return layoutRailTop;
    }

    public static float contentX() {
        return layoutContentX;
    }

    public static float contentW() {
        return layoutContentW;
    }

    public static float headerY() {
        return layoutHeaderY;
    }

    public static float tabY() {
        return layoutTabY;
    }

    public static float tabH() {
        return layoutTabH;
    }

    public static float bodyTop() {
        return layoutBodyTop;
    }

    public static float bodyBottom() {
        return layoutBodyBottom;
    }

    public static float mouseX() {
        return layoutMouseX;
    }

    public static float mouseY() {
        return layoutMouseY;
    }

    public static MenuBackdrop backdrop() {
        return activeFrame == null ? null : activeFrame.backdrop;
    }

    public TabbedMenuScreen(List list, GuiScreen screen, int n) {
        super(screen);
        this.selectedTabIndex = n;
        this.setParentScreen(screen);
        this.tabs = list;

        for (ClientMenuTab clientMenuTab : (Iterable<ClientMenuTab>)(this.tabs)) {
            if (this.shouldHideTab(clientMenuTab)) {
                list.remove(clientMenuTab);
            }
        }

        this.disableDefaultBackground();
        activeFrame = this;
    }

    public boolean shouldHideTab(ClientMenuTab clientMenuTab) {
        return false;
    }

    private void onTabSelected(ClientMenuTab clientMenuTab, GuiButton button) {
        if (clientMenuTab == this.getSelectedTab()) return;
        if (this.getSelectedTab() != null) this.getSelectedTab().onGuiClosed();
        this.selectedTabIndex = this.getTabs().indexOf(clientMenuTab);
        this.subTabRects.clear();
        this.updateLayout();
        ClientMenuTab selectedTab = this.getSelectedTab();
        selectedTab.onResize(this.mc, this.width, this.height);
    }

    public List getTabs() {
        return this.tabs;
    }

    public ClientMenuTab getSelectedTab() {
        if (this.selectedTabIndex < 0 || this.selectedTabIndex >= this.getTabs().size()) {
            return null;
        }
        return (ClientMenuTab)this.getTabs().get(this.selectedTabIndex);
    }

    @Override
    public void keyTyped(char ch, int key) throws IOException {
        ClientMenuTab tab = this.getSelectedTab();
        if (key == 1 && tab != null && tab.cancelPendingAction()) return;
        if (key == 1 || tab == null) super.keyTyped(ch, key);
        else tab.keyTyped(ch, key);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (this.getSelectedTab() != null) {
            this.getSelectedTab().updateScreen();
        }
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        if (this.getSelectedTab() != null) {
            this.getSelectedTab().onGuiClosed();
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        this.navigationClick = false;
        super.handleMouseInput();
        if (!this.navigationClick && this.getSelectedTab() != null) {
            this.getSelectedTab().handleMouseInput();
        }
    }

    private void updateLayout() {
        float w = this.width <= 0 ? 1366.0F : (float)this.width;
        float h = this.height <= 0 ? 768.0F : (float)this.height;

        layoutUnit = clamp(Math.min(w / 1024.0F, h / 576.0F), 0.72F, 1.25F);
        float pad = Math.round(26.0F * layoutUnit);
        float gap = Math.round(28.0F * layoutUnit);
        float row = clamp(Math.round(24.0F * layoutUnit), 21.0F, 28.0F);
        float composition = Math.min(w - pad * 2.0F, MAX_PAGE_WIDTH);
        float originX = pad + ((w - pad * 2.0F) - composition) * 0.5F;

        layoutPad = pad;
        layoutGap = gap;
        layoutRow = row;
        layoutHeaderTop = Math.round(16.0F * layoutUnit);
        layoutHeaderY = layoutHeaderTop;
        layoutRailX = originX;
        layoutRailW = 0.0F;
        layoutContentX = originX;
        layoutContentW = Math.max(220.0F, composition);
        layoutTabH = Math.max(24.0F, Math.round(28.0F * layoutUnit));
        layoutTabY = layoutHeaderTop + TOP_BAR_H + Math.round(8.0F * layoutUnit);

        ClientMenuTab selected = this.getSelectedTab();
        String[] subs = selected != null ? selected.menuSubTabs() : null;
        if (subs != null && subs.length > 0) {
            layoutSubTabH = row;
            layoutSubTabY = layoutTabY + layoutTabH + Math.round(9.0F * layoutUnit);
            layoutBodyTop = layoutSubTabY + layoutSubTabH + Math.round(14.0F * layoutUnit);
        } else {
            layoutSubTabH = 0.0F;
            layoutSubTabY = layoutTabY + layoutTabH;
            layoutBodyTop = layoutTabY + layoutTabH + gap * 0.7F;
        }
        layoutBodyBottom = h - pad - 26.0F;
        layoutRailTop = layoutBodyTop;
    }

    @Override
    public void setWorldAndResolution(Minecraft mc, int w, int h) {
        // GuiScreen converts native input using width/height. Keep the same logical grid for drawing.
        this.viewportScale = Math.min(1.0F, Math.min(w / 800.0F, h / 470.0F));
        super.setWorldAndResolution(mc, Math.round(w / this.viewportScale), Math.round(h / this.viewportScale));
    }

    public float viewportScale() {
        return this.viewportScale;
    }

    @Override
    public void initContent() {
        super.initContent();
        NO_TOGGLE_SCREENS.add(this);
        this.updateLayout();

        // The hub is closed with ESC; the old bottom-left back button is intentionally removed.
        for (int i = this.buttonList.size() - 1; i >= 0; i--) {
            GuiButton existing = (GuiButton)this.buttonList.get(i);
            if (existing.id == 5 || "<-".equals(existing.displayString)) {
                this.buttonList.remove(i);
            }
        }

        float tabH = layoutTabH;
        float btnX = layoutContentX;
        float btnY = layoutTabY;

        float spacing = Math.round(9.0F * layoutUnit);
        float available = layoutContentW - spacing * (this.tabs.size() - 1);
        float natural = 0.0F;
        for (Object item : this.tabs) natural += tabButtonWidth((ClientMenuTab)item);
        int n = 0;
        for (ClientMenuTab clientMenuTab : (Iterable<ClientMenuTab>)(this.getTabs())) {
            float btnW = tabButtonWidth(clientMenuTab) * available / natural;
            TopTabButton tabBtn = new TopTabButton(
                this.buttonList.size() + 10,
                Math.round(btnX),
                Math.round(btnY),
                Math.round(btnX + btnW) - Math.round(btnX),
                Math.round(tabH),
                clientMenuTab,
                n
            );
            this.addCustomButton(tabBtn, button -> this.onTabSelected(clientMenuTab, button));
            btnX += btnW + spacing;
            n++;
        }

        if (this.getSelectedTab() != null) {
            this.getSelectedTab().setWorldAndResolution(Minecraft.getMinecraft(), this.width, this.height);
        }
    }

    private static float tabButtonWidth(ClientMenuTab tab) {
        InterFontUtil face = ClientMenuTab.menuSmallFont();
        String label = tabLabel(tab);
        float labelW = face != null ? face.getStringWidth(label) : 70.0F;
        float iconW = tab.getTabIcon() != null ? 18.0F : 4.0F;
        float skew = Math.round(5.0F * layoutUnit);
        return clamp(Math.round(labelW + iconW + 20.0F + skew), 88.0F, 200.0F);
    }

    private static String tabLabel(ClientMenuTab tab) {
        String label = tab.getTabTitle().toUpperCase(Locale.ROOT);
        if (layoutContentW >= 940.0F) return label;
        return label.replace("ACCOUNT MANAGER", "ACCOUNTS").replace("PROXY MANAGER", "PROXIES")
            .replace("AUGUSTUS IRC", "IRC").replace("CONFIG MIGRATOR", "MIGRATOR");
    }

    private void drawMenuBackdrop() {
        float w = (float)this.width;
        float h = (float)this.height;
        net.augustus.utils.shader.BackgroundShaderManager bsm = Augustus.getInstance().getBackgroundShaderManager();
        if (bsm != null && bsm.isShaderBackdropActive() && bsm.renderActiveShaderFullscreen()) {
            this.backdrop.invalidateDraw();
        } else if (this.backdrop.isAvailable()) {
            this.backdrop.draw(0.0F, 0.0F, w, h, 1.0F);
        } else {
            this.backdrop.invalidateDraw();
            net.augustus.render.RenderUtil.drawRect(0, 0, this.width, this.height, UiTheme.menuPillFillBottomArgb());
        }

        this.backdrop.drawTransition(0, 0, w, h, false);
        // Exact copy of the redesigned Options backdrop: a full-screen liquid-glass blur over whatever
        // is behind the screen, then the atmospheric glows and the themed scrim.
        GlassBackdrop.beginGlassFrame();
        float base = UiTheme.blurRadius();
        float radius = base > 0.05F ? Math.max(26.0F, Math.min(48.0F, base * 2.4F)) : 34.0F;
        BlurComponent.drawLiquidGlass(0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, 0.0F, radius, 0.0F, 0, 0.0F, 0.0F, 0, 0.0F, 0.0F, 1.16F, 1.0F);
        GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, 0.0F, 0.0F, w * 0.36F, h * 0.38F, 1.7F, 1.7F, UiTheme.withAlpha(0xFF04060C, 166));
        this.drawGradientRect(0, 0, this.width, this.height,
            UiTheme.withAlpha(UiTheme.menuScrimTopArgb(), 92), UiTheme.withAlpha(UiTheme.menuScrimBottomArgb(), 158));
        int accent = UiTheme.accentColor();
        GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.1F, h * 0.06F, w * 0.55F, h * 0.5F, 2.0F, 2.4F, UiTheme.withAlpha(accent, 62));
        GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.94F, h * 0.3F, w * 0.42F, h * 0.42F, 2.0F, 2.0F, UiTheme.withAlpha(0xFFD946EF, 30));
        GlassRenderer.drawRadialGlow(0.0F, 0.0F, w, h, 0.0F, w * 0.14F, h * 0.96F, w * 0.46F, h * 0.34F, 2.0F, 2.0F, UiTheme.withAlpha(0xFF22D3EE, 18));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.scale(this.viewportScale, this.viewportScale, 1.0F);
            this.drawWorkspace((int)(mouseX / this.viewportScale), (int)(mouseY / this.viewportScale), partialTicks);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void drawWorkspace(int mouseX, int mouseY, float partialTicks) {
        this.updateLayout();
        layoutMouseX = (float)mouseX;
        layoutMouseY = (float)mouseY;

        this.drawMenuBackdrop();

        ClientMenuTab tab = this.getSelectedTab();
        if (tab == null) {
            super.drawScreen(mouseX, mouseY, partialTicks);
            return;
        }
        tab.disableDefaultBackground();

        tab.drawChromeBehind();
        tab.drawScreen(mouseX, mouseY, partialTicks);

        // Main tab strip is drawn by its buttons in super.drawScreen, over the page chrome.
        super.drawScreen(mouseX, mouseY, partialTicks);
        this.drawSubTabs(mouseX, mouseY);
        this.drawHeader(tab);
        this.drawHints();
    }

    private void drawSubTabs(int mouseX, int mouseY) {
        this.subTabRects.clear();
        ClientMenuTab tab = this.getSelectedTab();
        if (tab == null || layoutSubTabH <= 0.0F) {
            return;
        }
        String[] labels = tab.menuSubTabs();
        if (labels == null || labels.length == 0) {
            return;
        }
        InterFontUtil face = ClientMenuTab.menuSmallFont();
        if (face == null) {
            return;
        }
        int active = tab.menuActiveSubTab();
        float x = layoutContentX;
        float y = layoutSubTabY;
        float h = layoutSubTabH;
        for (int i = 0; i < labels.length; i++) {
            String label = labels[i].toUpperCase(Locale.ROOT);
            float w = face.getStringWidth(label) + 24.0F;
            this.subTabRects.add(new float[]{x, w});
            boolean hov = (float)mouseX >= x && (float)mouseX <= x + w && (float)mouseY >= y && (float)mouseY <= y + h;
            float act = i == active ? 1.0F : 0.0F;
            float actT = UiAnimation.clamp01(UiTheme.smoothState("framesubA_" + i, act));
            float hv = UiAnimation.clamp01(UiTheme.smoothState("framesubh_" + i, hov ? 1.0F : 0.0F));
            // Active sub-tab: a sharp white rectangle with dark text. Inactive sub-tabs are plain
            // light text links with no plate or border behind them.
            if (actT > 0.02F) {
                GlassRenderer.drawRoundedBox(x, y, w, h, 0.0F,
                    UiTheme.withAlpha(0xFFF1F2F7, Math.round(238.0F * actT)), 0, 0.0F);
            }
            int idle = UiTheme.lerpArgb(0xFFAAB0C4, 0xFFF8FAFC, hv * 0.85F);
            int col = UiTheme.lerpArgb(idle, 0xFF15131E, actT);
            face.drawCenteredStringInBox(label, (double)x, (double)y, (double)w, (double)h, col);
            x += w + 8.0F;
        }
    }

    private void drawHeader(ClientMenuTab tab) {
        if (tab == null) {
            return;
        }
        InterFontUtil titleFace = FontManager.uiTitle();
        float x = layoutContentX;
        float centerY = layoutHeaderTop + TOP_BAR_H * 0.5F;
        String title = "AUGUSTUS OPTIONS";
        float titleRight = x;
        if (titleFace != null) {
            float ty = centerY - titleFace.getFontHeight() * 0.5F;
            titleFace.drawStringWithShadow(title, (double)x, (double)ty, 0xFFF5F3FA);
            titleRight = x + titleFace.getStringWidth(title);
        }

        this.drawStatusLine(layoutContentX + layoutContentW, titleRight + layoutGap, centerY);
    }

    private float drawStatusLine(float rightX, float minLeftX, float centerY) {
        ClientMenuTab tab = this.getSelectedTab();
        if (tab == null) {
            return 0.0F;
        }
        String status = ClientMenuTab.getStatusText(tab);
        InterFontUtil face = ClientMenuTab.menuBodyFont();
        if (status == null || status.isEmpty() || "Waiting...".equals(status) || face == null) {
            return 0.0F;
        }
        Color color = ClientMenuTab.getStatusColor(tab);
        int argb = color == null ? 0xFFF2F0FA : UiTheme.lerpArgb(color.getRGB(), 0xFFFFFFFF, 0.55F);
        float available = rightX - minLeftX;
        if (available < 40.0F) {
            return 0.0F;
        }
        String fitted = ClientMenuTab.menuFit(face, status, available);
        float w = face.getStringWidth(fitted);
        float y = centerY - face.getFontHeight() * 0.5F;
        face.drawStringWithShadow(fitted, (double)(rightX - w), (double)y, argb);
        return w;
    }

    private void drawHints() {
        InterFontUtil cap = ClientMenuTab.menuCaptionFont();
        if (cap == null) {
            return;
        }
        float cy = this.height - layoutPad * 0.5F - 5.0F;
        float right = layoutContentX + layoutContentW;
        float x = this.drawHint(right, cy, "ESC", "BACK", cap);
        x -= 22.0F;
        x = this.drawHint(x, cy, "SCROLL", "NAVIGATE", cap);
        x -= 22.0F;
        this.drawHint(x, cy, "LMB", "SELECT", cap);
        String counter = (this.selectedTabIndex + 1) + " / " + this.getTabs().size();
        cap.drawStringSpaced(counter, layoutContentX, cy - cap.getFontHeight() * 0.5F, 1.2F,
            UiTheme.scaleAlpha(ClientMenuTab.TEXT_SUB, 0.85F));
    }

    private float drawHint(float right, float cy, String key, String label, InterFontUtil cap) {
        float labelW = cap.getStringWidthSpaced(label, 0.6F);
        float keyW = cap.getStringWidth(key) + 12.0F;
        float keyH = 16.0F;
        float labelX = right - labelW;
        float keyX = labelX - 8.0F - keyW;
        GlassRenderer.drawRoundedBox(keyX, cy - keyH * 0.5F, keyW, keyH, 4.0F,
            UiTheme.withAlpha(0xFFFFFFFF, 26), UiTheme.withAlpha(0xFFFFFFFF, 44), 1.0F);
        cap.drawCenteredStringInBox(key, (double)keyX, (double)(cy - keyH * 0.5F), (double)keyW, (double)keyH, 0xFFF8FAFC);
        cap.drawStringSpaced(label, labelX, cy - cap.getFontHeight() * 0.5F, 0.6F,
            UiTheme.scaleAlpha(ClientMenuTab.TEXT_SUB, 0.9F));
        return keyX;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        this.navigationClick = mouseY < layoutBodyTop;
        if (mouseButton == 0 && layoutSubTabH > 0.0F) {
            for (int i = 0; i < this.subTabRects.size(); i++) {
                float[] r = (float[])this.subTabRects.get(i);
                if ((float)mouseX >= r[0] && (float)mouseX <= r[0] + r[1]
                    && (float)mouseY >= layoutSubTabY && (float)mouseY <= layoutSubTabY + layoutSubTabH) {
                    ClientMenuTab tab = this.getSelectedTab();
                    if (tab != null) {
                        tab.onMenuSubTabSelected(i);
                    }
                    return;
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }

    /**
     * Skewed main tab (a parallelogram), the shape the redesigned Options screen uses. The active tab
     * is a solid accent plate with white text; inactive tabs are a faint translucent plate with muted
     * text and a subtle hover lift.
     */
    private final class TopTabButton extends GuiButton {
        private final ClientMenuTab tab;
        private final int tabIndex;
        private float hoverAnim;

        private TopTabButton(int id, int x, int y, int width, int height, ClientMenuTab tab, int tabIndex) {
            super(id, x, y, width, height, tab.getTabTitle());
            this.tab = tab;
            this.tabIndex = tabIndex;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!this.visible) {
                return;
            }
            boolean isActive = this.tabIndex == TabbedMenuScreen.this.selectedTabIndex;
            this.hovered = mouseX >= this.xPosition && mouseY >= this.yPosition
                && mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
            this.hoverAnim = UiTheme.smoothState(this.hoverAnim, this.hovered ? 1.0F : 0.0F);

            float x = (float)this.xPosition;
            float y = (float)this.yPosition;
            float w = (float)this.width;
            float h = (float)this.height;
            float skew = Math.round(5.0F * layoutUnit);
            float hov = this.hoverAnim;
            float act = isActive ? 1.0F : 0.0F;

            int tabTint = UiTheme.lerpArgb(0xFFFFFFFF, 0xFF9A6FC0, 0.32F);
            int baseFill = UiTheme.withAlpha(tabTint, Math.round(34.0F + 26.0F * hov));
            int activeFill = UiTheme.withAlpha(0xFFFFFFFF, 248);
            int fill = UiTheme.lerpArgb(baseFill, activeFill, act);
            int baseBorder = UiTheme.withAlpha(UiTheme.lerpArgb(tabTint, 0xFFFFFFFF, 0.55F), Math.round(70.0F + 50.0F * hov));
            int border = UiTheme.lerpArgb(baseBorder, 0, act);
            if ((border >>> 24) > 2) {
                GlassRenderer.drawSkewedQuad(x - 1.0F, y - 1.0F, w + 2.0F, h + 2.0F, skew, border);
            }
            GlassRenderer.drawSkewedQuad(x, y, w, h, skew, fill);

            int inCol = UiTheme.lerpArgb(0xFFE8E8F0, 0xFFFFFFFF, hov);
            int textColor = UiTheme.lerpArgb(inCol, 0xFF15131E, act);
            InterFontUtil face = ClientMenuTab.menuSmallFont();
            if (face == null) return;
            String label = tabLabel(this.tab);
            float iconSize = 10.0F;
            LucideIcon icon = this.tab.getTabIcon();
            boolean hasIcon = icon != null && icon.isAvailable() && face.getStringWidth(label) + 26.0F <= w;
            float iconSpace = hasIcon ? 15.0F : 0.0F;
            String fitted = ClientMenuTab.menuFit(face, label, w - iconSpace - 8.0F);
            float iconX = x + (w - face.getStringWidth(fitted) - iconSpace) * 0.5F;
            if (hasIcon) {
                icon.drawCentered(iconX + iconSize * 0.5F, y + h * 0.5F, iconSize, textColor, false);
            }

            face.drawVerticallyCenteredString(fitted, iconX + iconSpace, y, h, textColor);
        }
    }
}
