package net.minecraft.client.gui;

import net.augustus.ui.VanillaScreenText;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.UiTheme;
import net.minecraft.client.network.LanServerDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;

public class ServerListEntryLanDetected implements GuiListExtended.IGuiListEntry {
   private final GuiMultiplayer screen;
   public final Minecraft mc;
   public final LanServerDetector.LanServer lanServer;
   private long lastClickTime = 0L;

   @Override
   public void drawEntry(int n, int n2, int n3, int n4, int n5, int n6, int n7, boolean flag) {
      float rowX = (float)(n2 - 2);
      float rowY = (float)n3;
      float rowW = (float)n4;
      float rowH = (float)n5;
      String hoverKey = "augustus.multiplayer.lan." + n;
        PlaySelectionLayout.row(rowX, rowY, rowW, rowH, this.screen.getSelectedSlotIndex() == n,
              UiTheme.smoothState(hoverKey, flag ? 1.0F : 0.0F));
        n2 += 8;
        n3 += 4;
       LucideIcon.GLOBE.drawCentered(n2 + 15, n3 + rowH * 0.5F, 14, ClientMenuTab.TEXT_SUB);
       VanillaScreenText.drawSmallString(I18n.format("lanServer.title", new Object[0]), n2 + 35, n3 + 3, ClientMenuTab.TEXT_SUB);
        ClientMenuTab.menuText(ClientMenuTab.menuFit(this.lanServer.getServerMotd(), rowW - 58),
             n2 + 35, n3 + 12, ClientMenuTab.TEXT_BASE);
      if (this.mc.gameSettings.hideServerAddress) {
          VanillaScreenText.drawSmallString(I18n.format("selectServer.hiddenAddress", new Object[0]), n2 + 35, n3 + 24, ClientMenuTab.TEXT_SUB);
      } else {
          VanillaScreenText.drawSmallString(this.lanServer.getServerIpPort(), n2 + 35, n3 + 24, ClientMenuTab.TEXT_SUB);
      }
   }

   @Override
   public void mouseReleased(int n, int n2, int n3, int n4, int n5, int n6) {
   }

   @Override
   public void setSelected(int n, int n2, int n3) {
   }

   public ServerListEntryLanDetected(GuiMultiplayer guiMultiplayer, LanServerDetector.LanServer lanServer2) {
      this.screen = guiMultiplayer;
      this.lanServer = lanServer2;
      this.mc = Minecraft.getMinecraft();
   }

   public LanServerDetector.LanServer getLanServer() {
      return this.lanServer;
   }

   @Override
   public boolean mousePressed(int n, int n2, int n3, int n4, int n5, int n6) {
      boolean selected = this.screen.getSelectedSlotIndex() == n;
      this.screen.selectServer(n);
      if (selected && Minecraft.getSystemTime() - this.lastClickTime < 250L) {
         this.screen.connectToSelected();
      }

      this.lastClickTime = Minecraft.getSystemTime();
      return false;
   }
}
