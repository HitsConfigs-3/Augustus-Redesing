package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.TextInputSetting;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.EventLoadWorld;
import net.augustus.Augustus;
import net.augustus.settings.SettingChangeListener;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.StringValue;

public class CustomName extends Module implements LoadWorldListener {
   public final StringValue modes;
   public final StringValue nameFormatting;
   public final TextInputSetting customName;
   public final String pcUserName;
   public String customDisplayName;

   public CustomName() {
       super("CustomName", "KundenspezifischerName", new Color(63, 21, 21), Categorys.RENDER);
      this.modes = (StringValue)new StringValue(this, "Modes", "AugustusName", new String[]{"AugustusName", "IngameName", "PCName", "Custom"}).withChangeListener(() -> this.refreshCustomName());
      this.nameFormatting = (StringValue)new StringValue(
         this, "Name-Formatting", "Xanax", new String[]{"Xanax", "Xanax2", "Centaurus", "Centaurus2", "Skid", "Simple"}
      ).withChangeListener(() -> this.refreshCustomName());
      this.customName = (TextInputSetting)new TextInputSetting(this, "Custom name", "Example Name").withVisibility(() -> this.isCustomNameVisible());
      this.pcUserName = System.getProperty("user.name");
   }

   @Override
   public void onEnable() {
      this.refreshCustomName();
   }

   @Override
   public void onDisable() {
   }

   /**
    * The name the local player's nametag should render, styled by the selected format preset. Falls back
    * to the session name when the chosen mode has not been resolved yet (e.g. the module was toggled on
    * mid-session without a world reload).
    */
   public String getStyledName() {
      String base;
      switch (this.modes.getSelectedValue()) {
         case "AugustusName":
            base = Augustus.getInstance().getUsername();
            break;
         case "PCName":
            base = this.pcUserName;
            break;
         case "Custom":
            base = this.customName.getValue();
            break;
         case "IngameName":
         default:
            base = mc.getSession() != null ? mc.getSession().getUsername() : "Player";
      }
      if (base == null || base.isEmpty()) {
         base = mc.getSession() != null ? mc.getSession().getUsername() : "Player";
      }
      switch (this.nameFormatting.getSelectedValue()) {
         case "Xanax":
            return "§7[§b" + base + "§7]";
         case "Xanax2":
            return "§b" + base;
         case "Centaurus":
            return "§7[§d" + base + "§7]";
         case "Centaurus2":
            return "§d" + base;
         case "Skid":
            return "§4§l" + base;
         default:
            return base;
      }
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(17);
   }

   public void refreshCustomName() {
      switch (this.modes.getSelectedValue()) {
         case "AugustusName":
            this.customDisplayName = Augustus.getInstance().getUsername();
            break;
         case "IngameName":
            this.customDisplayName = mc.getSession().getUsername();
            break;
         case "PCName":
            this.customDisplayName = this.pcUserName;
            break;
         case "Custom":
            this.customDisplayName = this.customName.getValue();
      }
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.refreshCustomName();
   }

   private boolean isCustomNameVisible() {
      return this.modes.getSelectedValue().equals("Custom");
   }

}
