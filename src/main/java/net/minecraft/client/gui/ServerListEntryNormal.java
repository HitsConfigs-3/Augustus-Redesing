package net.minecraft.client.gui;

import com.google.common.base.Charsets;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.base64.Base64;
import java.awt.image.BufferedImage;
import java.net.UnknownHostException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.Consumer;
import net.augustus.ui.menu.HomeServerStatus;
import net.augustus.ui.modern.render.LucideIcon;
import net.augustus.ui.modern.render.MenuScreenSkin;
import net.augustus.ui.menu.ClientMenuTab;
import net.augustus.ui.modern.render.UiAnimation;
import net.augustus.ui.modern.render.UiTheme;
import net.augustus.ui.multiplayer.ServerListHost;
import net.augustus.Augustus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.lang3.Validate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ServerListEntryNormal implements GuiListExtended.IGuiListEntry {
   private static final Logger LOGGER = LogManager.getLogger();
   private static final ThreadPoolExecutor EXECUTOR = new ScheduledThreadPoolExecutor(
      5, new ThreadFactoryBuilder().setNameFormat("Server Pinger #%d").setDaemon(true).build()
   );
   private static final ResourceLocation UNKNOWN_SERVER = new ResourceLocation("textures/misc/unknown_server.png");
   private static final ResourceLocation SERVER_SELECTION_BUTTONS = new ResourceLocation("textures/gui/server_selection.png");
   private final ServerListHost owner;
   private final Minecraft mc;
   private final ServerData serverData;
   private final ResourceLocation serverIcon;
   private String lastIconB64;
   private DynamicTexture icon;
   private long lastClickTime;
   private Consumer onPingComplete;
   private final String shortcutName;
   private static final int ICON_PAD = 8;
   private static final int ICON_TOP = 6;

   public ServerData getServerData() {
      return this.serverData;
   }

   public void setOnPingComplete(Consumer consumer) {
      this.onPingComplete = consumer;
   }

   public ServerListEntryNormal(ServerListHost serverListHost, ServerData serverData2) {
      this.owner = serverListHost;
      this.serverData = serverData2;
      this.mc = Minecraft.getMinecraft();
      this.shortcutName = serverListHost instanceof GuiMultiplayer ? HomeServerStatus.displayName(serverData2) : serverData2.serverName;
      this.serverIcon = new ResourceLocation("servers/" + serverData2.serverIP + "/icon");
      this.icon = (DynamicTexture)this.mc.getTextureManager().getTexture(this.serverIcon);
   }

   @Override
   public void mouseReleased(int n, int n2, int n3, int n4, int n5, int n6) {
   }

   private ResourceLocation getAccountStatusIcon(String str) {
      return Minecraft.getMinecraft().getSession().getAccountEntry().isBannedOnServer(str)
         ? GuiMultiplayer.AUGUSTUS_TEXTURE2
         : (Minecraft.getMinecraft().getSession().getAccountEntry().isUnbannedOnServer(str) ? GuiMultiplayer.AUGUSTUS_TEXTURE : GuiMultiplayer.AUGUSTUS_TEXTURE3);
   }

   private boolean canJoin() {
      return true;
   }

   @Override
   public void setSelected(int n, int n2, int n3) {
   }

   private void prepareServerIcon() {
      if (this.serverData.getBase64EncodedIconData() == null) {
         this.mc.getTextureManager().deleteTexture(this.serverIcon);
         this.icon = null;
      } else {
         ByteBuf buf = Unpooled.copiedBuffer(this.serverData.getBase64EncodedIconData(), Charsets.UTF_8);
         ByteBuf buf2 = null;

         BufferedImage image;
         try {
            buf2 = Base64.decode(buf);
            image = TextureUtil.readBufferedImage(new ByteBufInputStream(buf2));
            Validate.validState(image.getWidth() == 64, "Must be 64 pixels wide", new Object[0]);
            Validate.validState(image.getHeight() == 64, "Must be 64 pixels high", new Object[0]);
         } catch (Throwable e) {
            LOGGER.error("Invalid icon for server " + this.serverData.serverName + " (" + this.serverData.serverIP + ")", e);
            this.serverData.setBase64EncodedIconData((String)null);
            return;
         } finally {
            buf.release();
            if (buf2 != null) buf2.release();
         }

         if (this.icon == null) {
            this.icon = new DynamicTexture(image.getWidth(), image.getHeight());
            this.mc.getTextureManager().loadTexture(this.serverIcon, this.icon);
         }

         try {
            image.getRGB(0, 0, image.getWidth(), image.getHeight(), this.icon.getTextureData(), 0, image.getWidth());
         } catch (Throwable e2) {
         }

         this.icon.updateDynamicTexture();
      }
   }

   @Override
   public void drawEntry(int n, int n2, int n3, int n4, int n5, int n6, int n7, boolean flag) {
      if (!this.serverData.pinged) {
         this.serverData.pinged = true;
         this.serverData.pingToServer = -2L;
         this.serverData.serverMOTD = "";
         this.serverData.populationInfo = "";
         if (Augustus.getInstance().getModuleManager().clientSettings.fastServerPining1.getValue()) {
            CompletableFuture.runAsync(() -> {
               try {
                  this.owner.getOldServerPinger().ping(this.serverData);
               } catch (UnknownHostException e) {
                  this.serverData.pingToServer = -1L;
                  this.serverData.serverMOTD = EnumChatFormatting.DARK_RED + "Can't resolve hostname";
               } catch (Exception e2) {
                  this.serverData.pingToServer = -1L;
                  this.serverData.serverMOTD = EnumChatFormatting.DARK_RED + "Can't connect to server.";
               }
            });
         } else {
            EXECUTOR.submit(() -> {
               try {
                  this.owner.getOldServerPinger().ping(this.serverData);
               } catch (UnknownHostException e3) {
                  this.serverData.pingToServer = -1L;
                  this.serverData.serverMOTD = EnumChatFormatting.DARK_RED + "Can't resolve hostname";
               } catch (Exception e4) {
                  this.serverData.pingToServer = -1L;
                  this.serverData.serverMOTD = EnumChatFormatting.DARK_RED + "Can't connect to server.";
               }
            });
         }
      }

      // The server is an option of this screen, so it wears the option material: one plate, one accent
      // ring, the cursor light under the pointer. The row's box is the list box (GuiListExtended hit-tests
      // it at [left + (width - getListWidth())/2, +getListWidth()]), while the x this entry receives is
      // inset by the 2 px the legacy slot padding used; hence n2 - 2 with the full list width, so the plate
      // ends exactly on the list edge instead of overhanging it by 2 px.
      float rowX = (float)(n2 - 2);
      float rowY = (float)n3;
      float rowW = (float)n4;
      float rowH = (float)n5;
      String hoverKey = "augustus.multiplayer.server." + n;
      boolean playMenu = this.owner instanceof GuiMultiplayer && this.mc.currentScreen == this.owner;
      String banMode = this.mc.getSession() != null && this.mc.getSession().getAccountEntry() != null
            ? Augustus.getInstance().getModuleManager().clientSettings.banStatistics.getSelectedValue() : "None";
      int leftPad = playMenu ? ICON_PAD + ("Left".equals(banMode) ? 25 : 0) : 0;
      if (playMenu) {
         boolean selected = ((GuiMultiplayer)this.owner).getSelectedSlotIndex() == n;
         PlaySelectionLayout.row(rowX, rowY, rowW, rowH, selected,
               UiTheme.smoothState(hoverKey, flag ? 1.0F : 0.0F));
         n2 += leftPad;
         n3 += ICON_TOP;
         n4 -= leftPad + 7 + ("Right".equals(banMode) ? 26 : 0);
      } else MenuScreenSkin.drawOptionSurface(
         rowX,
         rowY,
         rowW,
         rowH,
         MenuScreenSkin.optionRadius(rowW, rowH),
         UiTheme.smoothState(hoverKey, flag ? 1.0F : 0.0F),
         UiTheme.smoothPress(hoverKey + ".press", 0.0F, flag && UiAnimation.isPrimaryMouseDown()),
         true,
         (float)n6,
         (float)n7,
         UiTheme.accentColor()
      );
      // Selection is the row's own business now that GuiSlot no longer paints the stock grey/black
      // rectangles: the selected server wears the same accent ring plus rail the client's account list uses
      // (AccountEntry). WHY it is asked of the screen rather than read from `flag`: the boolean this entry
      // receives is the HOVER state ("is the pointer over me"), not the selection - the selection index
      // lives on ServerSelectionList, and GuiMultiplayer.getSelectedSlotIndex() is the read-only bridge.

      boolean flag2 = this.serverData.version > 47;
      boolean flag3 = this.serverData.version < 47;
      boolean flag4 = flag2 || flag3;

      String str = flag4
         ? EnumChatFormatting.DARK_RED + (this.serverData.gameVersion == null ? "1.8.8" : this.serverData.gameVersion)
         : (this.serverData.populationInfo == null ? "" : this.serverData.populationInfo);
      if (playMenu) {
         str = EnumChatFormatting.getTextWithoutFormattingCodes(str);
         // Some networks report a maximum of zero when the player cap is undisclosed.
         str = str.replaceFirst("\\s*/\\s*0$", "");
         str = ClientMenuTab.menuFit(str, n4 * 0.34F);
      }
      int stringWidth = playMenu ? (int)Math.ceil(ClientMenuTab.menuTextWidth(str)) : this.mc.fontRendererObj.getStringWidth(str);
      int rightBadgeX = n2 + n4 - stringWidth - 18;
      if (playMenu) {
         ClientMenuTab.menuText(str, rightBadgeX, n3, flag4 ? 0xFFFFADB5 : ClientMenuTab.TEXT_SUB);
      } else {
         this.mc.fontRendererObj.drawString(str, rightBadgeX, n3 + 3, 8421504);
      }

      int textLeft = n2 + 36;
      int nameMaxW = Math.max(40, rightBadgeX - textLeft - 6);
      String serverName = this.serverData.serverName == null ? "" : this.serverData.serverName;
      if (!playMenu && this.mc.fontRendererObj.getStringWidth(serverName) > nameMaxW) {
         serverName = this.mc.fontRendererObj.trimStringToWidth(serverName, nameMaxW - this.mc.fontRendererObj.getStringWidth("...")) + "...";
      }
      if (playMenu) {
         boolean hideAddress = this.mc.gameSettings.hideServerAddress;
         String name = ClientMenuTab.menuFit(hideAddress ? serverName : this.shortcutName, nameMaxW);
         ClientMenuTab.menuText(name, textLeft, n3, 0xFFF8FAFC);
         float addressX = textLeft + ClientMenuTab.menuTextWidth(name) + 9;
         if (!hideAddress && !name.equals(this.serverData.serverIP) && rightBadgeX - addressX > 55) {
            ClientMenuTab.menuSmallText(ClientMenuTab.menuFit(ClientMenuTab.menuSmallFont(), this.serverData.serverIP,
                  rightBadgeX - addressX - 6), addressX, n3 + 1, ClientMenuTab.TEXT_SUB);
         }
      } else {
         this.mc.fontRendererObj.drawString(serverName, textLeft, n3 + 3, 16777215);
      }

      long ping = this.serverData.pingToServer;
      boolean checking = ping == -2 || ping < 0 && "Pinging...".equals(this.serverData.serverMOTD);
      int motdMaxW = Math.max(60, n4 - (playMenu ? 98 : 44));
      if (playMenu && ping < 0) {
         String message = PlaySelectionLayout.label(checking ? "checking" : "retry");
         ClientMenuTab.menuSmallText(ClientMenuTab.menuFit(ClientMenuTab.menuSmallFont(), message, motdMaxW),
               textLeft, n3 + 19, ClientMenuTab.TEXT_SUB);
      } else {
         List list = this.mc.fontRendererObj.listFormattedStringToWidth(this.serverData.serverMOTD == null ? "" : this.serverData.serverMOTD, motdMaxW);
         for (int i = 0; i < Math.min(list.size(), 2); i++) {
            this.mc.fontRendererObj.drawString((String)list.get(i), textLeft, n3 + 14 + this.mc.fontRendererObj.FONT_HEIGHT * i, 8421504);
         }
      }
      byte b = 0;
      String str2 = null;
      int n8;
      String str3;
      if (flag4) {
         n8 = 5;
         str3 = flag2 ? "Client out of date!" : "Server out of date!";
         str2 = this.serverData.playerList;
      } else if (this.serverData.pinged && !checking) {
         if (this.serverData.pingToServer < 0L) {
            n8 = 5;
         } else if (this.serverData.pingToServer < 150L) {
            n8 = 0;
         } else if (this.serverData.pingToServer < 300L) {
            n8 = 1;
         } else if (this.serverData.pingToServer < 600L) {
            n8 = 2;
         } else if (this.serverData.pingToServer < 1000L) {
            n8 = 3;
         } else {
            n8 = 4;
         }

         if (this.serverData.pingToServer < 0L) {
            str3 = "(no connection)";
         } else {
            str3 = this.serverData.pingToServer + "ms";
            str2 = this.serverData.playerList;
         }
      } else {
         b = 1;
         n8 = (int)(Minecraft.getSystemTime() / 100L + (long)(n * 2) & 7L);
         if (n8 > 4) {
            n8 = 8 - n8;
         }

         str3 = "Pinging...";
      }

      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      this.mc.getTextureManager().bindTexture(Gui.icons);
      Gui.drawModalRectWithCustomSizedTexture(n2 + n4 - 15, n3 + (playMenu ? 1 : 0), (float)(b * 10), (float)(176 + n8 * 8), 10, 8, 256.0F, 256.0F);
      if (playMenu) {
         String state = checking ? "..." : ping < 0 ? PlaySelectionLayout.label("offline") : ping + " ms";
         int color = checking ? ClientMenuTab.TEXT_SUB : ping < 0 ? 0xFFFFADB5 : ping < 150 ? 0xFF8CE4C4 : 0xFFFFD28B;
         ClientMenuTab.menuSmallText(state, n2 + n4 - 5 - ClientMenuTab.menuSmallFont().getStringWidth(state), n3 + 19, color);
      }
      if (this.serverData.getBase64EncodedIconData() != null && !this.serverData.getBase64EncodedIconData().equals(this.lastIconB64)) {
         this.lastIconB64 = this.serverData.getBase64EncodedIconData();
         this.prepareServerIcon();
         ServerList serverList = this.owner.getServerList();
         if (serverList != null) {
            serverList.saveServerList();
         }
      }

      if (this.icon != null) {
         this.drawTextureAt(n2, n3, 30.0F, 30.0F, this.serverIcon);
      } else if (playMenu) {
         LucideIcon.SERVER.drawCentered(n2 + 15, n3 + 16, 17, ClientMenuTab.TEXT_SUB);
      } else {
         this.drawTextureAt(n2, n3, 30.0F, 30.0F, UNKNOWN_SERVER);
      }

      int n9 = n6 - n2;
      int n10 = n7 - n3;
      if ((!playMenu || flag) && n9 >= n4 - 15 && n9 <= n4 - 5 && n10 >= 0 && n10 <= 10) {
         if (this.serverData.gameVersion != null && !flag4) {
            str3 = str3 + "\n" + this.serverData.gameVersion;
         }

         this.owner.setHoveringText(str3);
      } else if ((!playMenu || flag) && n9 >= n4 - stringWidth - 18 && n9 <= n4 - 18 && n10 >= 0 && n10 <= 10) {
         this.owner.setHoveringText(str2);
      }

      if (this.mc.gameSettings.touchscreen || flag) {
         this.mc.getTextureManager().bindTexture(SERVER_SELECTION_BUTTONS);
         Gui.drawRect(n2, n3, n2 + 32, n3 + 32, -1601138544);
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         int n11 = n6 - n2;
         int n12 = n7 - n3;
         if (this.canJoin()) {
            if (n11 < 32 && n11 > 16) {
               Gui.drawModalRectWithCustomSizedTexture(n2, n3, 0.0F, 32.0F, 32, 32, 256.0F, 256.0F);
            } else {
               Gui.drawModalRectWithCustomSizedTexture(n2, n3, 0.0F, 0.0F, 32, 32, 256.0F, 256.0F);
            }
         }

         if (this.owner.canMoveUp(this, n)) {
            if (n11 < 16 && n12 < 16) {
               Gui.drawModalRectWithCustomSizedTexture(n2, n3, 96.0F, 32.0F, 32, 32, 256.0F, 256.0F);
            } else {
               Gui.drawModalRectWithCustomSizedTexture(n2, n3, 96.0F, 0.0F, 32, 32, 256.0F, 256.0F);
            }
         }

         if (this.owner.canMoveDown(this, n)) {
            if (n11 < 16 && n12 > 16) {
               Gui.drawModalRectWithCustomSizedTexture(n2, n3, 64.0F, 32.0F, 32, 32, 256.0F, 256.0F);
            } else {
               Gui.drawModalRectWithCustomSizedTexture(n2, n3, 64.0F, 0.0F, 32, 32, 256.0F, 256.0F);
            }
         }
      }

      if (this.onPingComplete != null && this.serverData.populationInfo != null && !this.serverData.populationInfo.isEmpty()) {
         this.onPingComplete.accept(this.serverData);
         this.onPingComplete = null;
      }

      if (Minecraft.getMinecraft() != null
         && Minecraft.getMinecraft().getSession() != null
         && this.serverData != null
         && Minecraft.getMinecraft().getSession().getAccountEntry() != null) {
         switch (Augustus.getInstance().getModuleManager().clientSettings.banStatistics.getSelectedValue()) {
            case "Icon":
               GlStateManager.color(1.0F, 1.0F, 1.0F, 0.6F);
               this.drawTextureAt(n2 + 4, n3 + 4, 22.0F, 22.0F, this.getAccountStatusIcon(this.serverData.serverIP));
               break;
            case "Left":
               GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                this.drawTextureAt(n2 - (playMenu ? 25 : 31), n3 + 4, 22.0F, 22.0F, this.getAccountStatusIcon(this.serverData.serverIP));
               break;
            case "Right":
               GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                this.drawTextureAt(n2 + (playMenu ? n4 + 2 : 314), n3 + 4, 22.0F, 22.0F, this.getAccountStatusIcon(this.serverData.serverIP));
         }
      }
   }

   @Override
   public boolean mousePressed(int n, int n2, int n3, int n4, int n5, int n6) {
      boolean selected = true;
      if (this.owner instanceof GuiMultiplayer) {
         selected = ((GuiMultiplayer)this.owner).getSelectedSlotIndex() == n;
         boolean left = this.mc.getSession() != null && this.mc.getSession().getAccountEntry() != null
               && "Left".equals(Augustus.getInstance().getModuleManager().clientSettings.banStatistics.getSelectedValue());
         n5 -= ICON_PAD + (left ? 25 : 0);
         n6 -= ICON_TOP;
      }
      if (n5 >= 0 && n5 < 32 && n6 >= 0 && n6 < 32) {
         if (n5 < 32 && n5 > 16 && this.canJoin()) {
            this.owner.selectServer(n);
            this.owner.connectToSelected();
            return true;
         }

         if (n5 < 16 && n6 < 16 && this.owner.canMoveUp(this, n)) {
            this.owner.moveServerUp(this, n, GuiScreen.isShiftKeyDown());
            return true;
         }

         if (n5 < 16 && n6 > 16 && this.owner.canMoveDown(this, n)) {
            this.owner.moveServerDown(this, n, GuiScreen.isShiftKeyDown());
            return true;
         }
      }

      this.owner.selectServer(n);
      if (selected && Minecraft.getSystemTime() - this.lastClickTime < 250L) {
         this.owner.connectToSelected();
      }

      this.lastClickTime = Minecraft.getSystemTime();
      return false;
   }

   public void drawTextureAt(int n, int n2, float f, float f2, ResourceLocation location) {
      this.mc.getTextureManager().bindTexture(location);
      GlStateManager.enableBlend();
      Gui.drawModalRectWithCustomSizedTexture(n, n2, 0.0F, 0.0F, (int)f, (int)f2, f, f2);
      GlStateManager.disableBlend();
   }

}
