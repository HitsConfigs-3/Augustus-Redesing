package net.augustus.ui.modern.components;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.augustus.ClientManagers;
import net.augustus.modules.render.CustomCape;
import net.augustus.settings.Setting;
import net.augustus.ui.account.AccountEntry;
import net.augustus.ui.account.AccountManagerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EnumPlayerModelParts;

/**
 * Organizes Skin Customization into interactive 3D preview tabs:
 * Body Layers ({@link EnumPlayerModelParts}), Cape Studio ({@link CustomCape}),
 * and 3D Preview &amp; Arm Model controls.
 */
public final class SkinViewHelper {
   public static final int TAB_LAYERS = 0;
   public static final int TAB_CAPE_STUDIO = 1;
   public static final int TAB_PREVIEW_SETTINGS = 2;

   public enum SkinItemKind {
      MODEL_PART,
      SHOW_CAPES_OPT,
      CAPE_TOGGLE,
      CAPE_TYPE_GROUP,
      CAPE_DESIGN_COMBO,
      CAPE_PHYSICS_TOGGLE,
      CAPE_CLIENT_SETTING,
      CAPE_ACTIONS,
      ARM_STYLE_GROUP,
      POSE_GROUP,
      AUTO_SPIN_SWITCH,
      SKIN_USER_DROPDOWN
   }

   public static final class SkinItem {
      public final String id;
      public final String label;
      public final String description;
      public final SkinItemKind kind;
      public final EnumPlayerModelParts modelPart;
      public final Setting clientSetting;
      public final ClientSettingsCatalog.ItemKind clientKind;

      public SkinItem(
         String id,
         String label,
         String description,
         SkinItemKind kind,
         EnumPlayerModelParts modelPart,
         Setting clientSetting,
         ClientSettingsCatalog.ItemKind clientKind
      ) {
         this.id = id;
         this.label = label;
         this.description = description;
         this.kind = kind;
         this.modelPart = modelPart;
         this.clientSetting = clientSetting;
         this.clientKind = clientKind;
      }
   }

   public static final class SkinSection {
      public final String id;
      public final String title;
      public final List<SkinItem> items = new ArrayList<>();

      public SkinSection(String id, String title) {
         this.id = id;
         this.title = title;
      }
   }

   private SkinViewHelper() {
   }

   public static String tabDisplayName(int tab) {
      switch (tab) {
         case TAB_CAPE_STUDIO:
            return "Cape Studio";
         case TAB_PREVIEW_SETTINGS:
            return "Model & Pose";
         case TAB_LAYERS:
         default:
            return "Body Layers";
      }
   }

   public static void setAllModelParts(GameSettings gs, boolean enabled) {
      if (gs == null) {
         return;
      }
      for (EnumPlayerModelParts part : EnumPlayerModelParts.values()) {
         gs.setModelPartEnabled(part, enabled);
      }
      gs.saveOptions();
   }

   public static void invertModelParts(GameSettings gs) {
      if (gs == null) {
         return;
      }
      for (EnumPlayerModelParts part : EnumPlayerModelParts.values()) {
         gs.switchModelPartEnabled(part);
      }
      gs.saveOptions();
   }

   public static List<String> availablePreviewUsernames(Minecraft mc) {
      Set<String> names = new LinkedHashSet<>();
      if (mc != null && mc.getSession() != null && mc.getSession().getUsername() != null && !mc.getSession().getUsername().trim().isEmpty()) {
         names.add(mc.getSession().getUsername().trim());
      }
      if (mc != null && mc.thePlayer != null && mc.thePlayer.getName() != null && !mc.thePlayer.getName().trim().isEmpty()) {
         names.add(mc.thePlayer.getName().trim());
      }
      try {
         for (Object obj : (Iterable<?>)AccountManagerScreen.accounts) {
            if (obj instanceof AccountEntry) {
               String u = ((AccountEntry)obj).getUsername();
               if (u != null && !u.trim().isEmpty()) {
                  names.add(u.trim());
               }
            }
         }
      } catch (Throwable ignored) {
      }
      names.add("Steve");
      names.add("Alex");
      return new ArrayList<>(names);
   }

   public static List<SkinSection> buildSections(int tab, String searchQuery) {
      List<SkinSection> out = new ArrayList<>();
      String needle = searchQuery == null ? "" : searchQuery.trim().toLowerCase();
      boolean searching = !needle.isEmpty();

      if (searching || tab == TAB_LAYERS) {
         SkinSection upper = new SkinSection("sk_upper", "Head & Torso");
         addIfMatches(upper, partItem(EnumPlayerModelParts.HAT, "Enables or hides the 3D outer Hat / Hair layer on the head."), needle);
         addIfMatches(upper, partItem(EnumPlayerModelParts.JACKET, "Enables or hides the 3D outer Jacket overlay across the chest and back."), needle);
         if (!upper.items.isEmpty()) {
            out.add(upper);
         }

         SkinSection limbs = new SkinSection("sk_limbs", "Sleeves & Trousers");
         addIfMatches(limbs, partItem(EnumPlayerModelParts.LEFT_SLEEVE, "Shows or hides the outer 3D overlay on your left arm."), needle);
         addIfMatches(limbs, partItem(EnumPlayerModelParts.RIGHT_SLEEVE, "Shows or hides the outer 3D overlay on your right arm."), needle);
         addIfMatches(limbs, partItem(EnumPlayerModelParts.LEFT_PANTS_LEG, "Shows or hides the outer 3D overlay on your left leg."), needle);
         addIfMatches(limbs, partItem(EnumPlayerModelParts.RIGHT_PANTS_LEG, "Shows or hides the outer 3D overlay on your right leg."), needle);
         if (!limbs.items.isEmpty()) {
            out.add(limbs);
         }

         SkinSection capeVis = new SkinSection("sk_cape_vis", "Cape Layer");
         addIfMatches(capeVis, partItem(EnumPlayerModelParts.CAPE, "Toggles visibility of your equipped Mojang, OptiFine, or Augustus Cape."), needle);
         addIfMatches(
            capeVis,
            new SkinItem(
               "sk_show_capes",
               "Render Capes Global",
               "Master switch for rendering player capes across the world and preview.",
               SkinItemKind.SHOW_CAPES_OPT,
               EnumPlayerModelParts.CAPE,
               null,
               null
            ),
            needle
         );
         if (!capeVis.items.isEmpty()) {
            out.add(capeVis);
         }
      }

      if (searching || tab == TAB_CAPE_STUDIO) {
         CustomCape cc = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.customCape : null;
         SkinSection capeSec = new SkinSection("sk_cape_mod", "Augustus Custom Cape");
         if (cc != null) {
            addIfMatches(
               capeSec,
               new SkinItem("sk_cc_on", "Enable Custom Cape", "Applies custom Augustus / Mojang / LabyMod capes on your skin and 3D preview.", SkinItemKind.CAPE_TOGGLE, EnumPlayerModelParts.CAPE, null, null),
               needle
            );
            addIfMatches(
               capeSec,
               new SkinItem("sk_cc_type", "Cape Source", cc.type.getDescription(), SkinItemKind.CAPE_TYPE_GROUP, EnumPlayerModelParts.CAPE, cc.type, ClientSettingsCatalog.ItemKind.BUTTON_GROUP),
               needle
            );
            boolean isLaby = "LabyMod".equals(cc.type.getSelectedValue());
            addIfMatches(
               capeSec,
               new SkinItem(
                  "sk_cc_design",
                  isLaby ? "Custom Cape Design" : "Mojang Cape Design",
                  "Selects the cape texture rendered on your back and in the 3D preview.",
                  SkinItemKind.CAPE_DESIGN_COMBO,
                  EnumPlayerModelParts.CAPE,
                  isLaby ? cc.labyModCapes : cc.mojangCapes,
                  ClientSettingsCatalog.ItemKind.DROPDOWN
               ),
               needle
            );
            addIfMatches(
               capeSec,
               new SkinItem("sk_cc_actions", "Cape Utilities", "Open your customcapes folder or configure your OptiFine cape.", SkinItemKind.CAPE_ACTIONS, EnumPlayerModelParts.CAPE, null, null),
               needle
            );
         }
         if (!capeSec.items.isEmpty()) {
            out.add(capeSec);
         }

         SkinSection physSec = new SkinSection("sk_cape_phys", "Cape Physics & Simulation");
         if (cc != null) {
            addIfMatches(physSec, new SkinItem("sk_cp_on", "Wavey Physics", "Smooth cloth simulation when moving and turning in-game.", SkinItemKind.CAPE_PHYSICS_TOGGLE, EnumPlayerModelParts.CAPE, cc.capePhysics, ClientSettingsCatalog.ItemKind.SWITCH), needle);
            addIfMatches(physSec, new SkinItem("sk_cp_style", "Mesh Style", "Switches between smooth curved cloth and classic blocky segments.", SkinItemKind.CAPE_CLIENT_SETTING, EnumPlayerModelParts.CAPE, cc.style, ClientSettingsCatalog.ItemKind.BUTTON_GROUP), needle);
            addIfMatches(physSec, new SkinItem("sk_cp_mov", "Movement Mode", "Choose Wavey physics simulation or classic vanilla cape motion.", SkinItemKind.CAPE_CLIENT_SETTING, EnumPlayerModelParts.CAPE, cc.movement, ClientSettingsCatalog.ItemKind.BUTTON_GROUP), needle);
            addIfMatches(physSec, new SkinItem("sk_cp_wind", "Wind Effect", "Adds continuous wind waves across the cape cloth.", SkinItemKind.CAPE_CLIENT_SETTING, EnumPlayerModelParts.CAPE, cc.wind, ClientSettingsCatalog.ItemKind.BUTTON_GROUP), needle);
            addIfMatches(physSec, new SkinItem("sk_cp_grav", "Gravity", "Controls how strongly gravity pulls the cape downwards.", SkinItemKind.CAPE_CLIENT_SETTING, EnumPlayerModelParts.CAPE, cc.gravity, ClientSettingsCatalog.ItemKind.SLIDER_STEPPER), needle);
            addIfMatches(physSec, new SkinItem("sk_cp_h", "Height Scale", "Adjusts cape stiffness multiplier while jumping and falling.", SkinItemKind.CAPE_CLIENT_SETTING, EnumPlayerModelParts.CAPE, cc.heightMultiplier, ClientSettingsCatalog.ItemKind.SLIDER_STEPPER), needle);
         }
         if (!physSec.items.isEmpty()) {
            out.add(physSec);
         }
      }

      if (searching || tab == TAB_PREVIEW_SETTINGS) {
         SkinSection prevSec = new SkinSection("sk_prev_cfg", "3D Stage & Character");
         addIfMatches(prevSec, new SkinItem("sk_arm_model", "Arm Geometry", "Preview Classic (4px wide) or Slim / Alex (3px) arms.", SkinItemKind.ARM_STYLE_GROUP, null, null, null), needle);
         addIfMatches(prevSec, new SkinItem("sk_pose", "Animation Pose", "Switch live animation pose to inspect every skin angle.", SkinItemKind.POSE_GROUP, null, null, null), needle);
         addIfMatches(prevSec, new SkinItem("sk_spin", "Auto Turntable", "Slowly rotates the 3D preview model continuously.", SkinItemKind.AUTO_SPIN_SWITCH, null, null, null), needle);
         addIfMatches(prevSec, new SkinItem("sk_user", "Preview Player Skin", "Test layers & capes on your account or another saved profile.", SkinItemKind.SKIN_USER_DROPDOWN, null, null, null), needle);
         if (!prevSec.items.isEmpty()) {
            out.add(prevSec);
         }
      }

      return out;
   }

   private static SkinItem partItem(EnumPlayerModelParts part, String desc) {
      return new SkinItem(
         "sk_part_" + part.getPartName(),
         part.getName().getFormattedText(),
         desc,
         SkinItemKind.MODEL_PART,
         part,
         null,
         null
      );
   }

   private static void addIfMatches(SkinSection sec, SkinItem item, String needle) {
      if (needle.isEmpty()
         || item.label.toLowerCase().contains(needle)
         || (item.description != null && item.description.toLowerCase().contains(needle))) {
         sec.items.add(item);
      }
   }
}
