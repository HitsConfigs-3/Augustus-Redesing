package net.augustus.config;

import net.augustus.ClientManagers;
import net.augustus.modules.AbstractFeature;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.property.ConfigProperty;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.UnaryFunction;
import net.augustus.utils.audio.ClientSounds;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;

/**
 * Clipboard import/export used by the ClickGUI "Import Settings"/"Export Settings" actions.
 *
 * <p>WHY every import goes through {@link LegacyConfigPort#migrateFragment} now: the clipboard payload is the
 * same {@code {ModuleOrCategoryName, Values}} shape the client has used for years, so payloads copied by older
 * builds (b4.20.x) still land here carrying legacy module and setting names ("Entities", "RoudedBackGround",
 * "RenderPotion"...). Feeding them straight to the codec skipped every unknown name without a word and still
 * printed a success line, which is exactly the "it says it imported but nothing changed" report. Imports now
 * (1) map the payload onto the current schema, (2) apply with merge semantics - settings the payload does not
 * carry keep their current value instead of being reset to their default - and (3) report how many settings
 * were really applied, so a useless payload fails loudly.</p>
 *
 * <p>WHY the appearance modules are no longer filtered out here: ClickGui, Blur and CustomClientColor are
 * protected from generic config saves so combat presets cannot overwrite the theme, but a user explicitly
 * importing a visual payload wants exactly those three. {@link VisualsConfigFile#saveNow()} persists them
 * right after the import.</p>
 */
public class ClipboardConfigCodec {
   private static final FeatureListJsonCodec CODEC = new FeatureListJsonCodec();

   public static boolean importSettingGroup(Module module, SettingGroup group, String payload) {
      JsonObject doc = parseDocument(payload);
      if (doc == null) {
         return false;
      }
      return applyPayload(
         doc,
         module.getName(),
         Collections.singletonList(module),
         "group " + group.getDisplayName(),
         obj -> belongsToSettingGroup(group, (ConfigProperty)obj)
      );
   }

   public static boolean importSettingGroupFromClipboard(Module module, SettingGroup group) {
      try {
         return importSettingGroup(module, group, GuiScreen.getClipboardString());
      } catch (Exception e) {
         return false;
      }
   }

   public static boolean importCategory(Categorys category) {
      JsonObject doc = readClipboardDocument();
      if (doc == null) {
         return false;
      }
      return applyPayload(doc, null, category.getDisplayModules(), category.name(), obj -> true);
   }

   public static boolean importModule(Module module) {
      JsonObject doc = readClipboardDocument();
      if (doc == null) {
         return false;
      }
      return applyPayload(doc, module.getName(), Collections.singletonList(module), module.getName(), obj -> true);
   }

   /**
    * Applies a clipboard payload that is not tied to one ClickGUI target: the module map is read from the
    * fragment itself. Used by the Config Migrator tab so the same payload works from both entry points.
    *
    * @return the migration counters, or {@code null} when nothing could be applied
    */
   public static LegacyConfigPort.FragmentResult importFragmentDocument(JsonObject doc) {
      try {
         if (doc == null) {
            return null;
         }
         JsonObject values = LegacyConfigPort.isFragmentDocument(doc) ? doc.getAsJsonObject("Values") : doc;
         String declared = LegacyConfigPort.readFragmentTargetName(doc);
         LegacyConfigPort.FragmentResult frag = LegacyConfigPort.migrateFragment(declared, values);
         if (frag.isEmpty()) {
            ChatUtil.sendChat("Fragment import failed: nothing in the payload matches this build");
            return null;
         }
         List features = new ArrayList();
         for (Module module : (Iterable<Module>)(ClientManagers.moduleManager.getModules())) {
            if (frag.values.has(module.getName())) {
               features.add(module);
            }
         }
         if (features.isEmpty()) {
            ChatUtil.sendChat("Fragment import failed: no loaded module matches the payload");
            return null;
         }
         CODEC.setFeatures(features);
         if (!CODEC.deserializeFromObject(frag.values, false, obj -> true)) {
            ChatUtil.sendChat("Fragment import failed while applying the payload");
            return null;
         }
         VisualsConfigFile.saveNow();
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
         ChatUtil.sendChat(describeImport(frag, declared != null ? declared : "fragment"));
         return frag;
      } catch (Exception e) {
         return null;
      }
   }

   /**
    * Migrates {@code doc} and merges it onto {@code features}.
    *
    * @param ownerModuleName module used to detect a module-shaped payload (null for whole categories)
    */
   private static boolean applyPayload(
      JsonObject doc, String ownerModuleName, List features, String label, UnaryFunction filter
   ) {
      JsonObject values = LegacyConfigPort.isFragmentDocument(doc) ? doc.getAsJsonObject("Values") : doc;
      String declared = LegacyConfigPort.readFragmentTargetName(doc);

      // Shape hint: a module/setting-group payload only names its group, so fall back to the owning module.
      String hint = declared;
      if (ownerModuleName != null && LegacyConfigPort.isKnownModule(ownerModuleName)
         && (hint == null || !LegacyConfigPort.isKnownModule(hint))) {
         hint = ownerModuleName;
      }
      LegacyConfigPort.FragmentResult frag = LegacyConfigPort.migrateFragment(hint, values);
      if (frag.isEmpty() && ownerModuleName != null && !ownerModuleName.equals(hint)) {
         frag = LegacyConfigPort.migrateFragment(ownerModuleName, values);
      }
      if (frag.isEmpty()) {
         ChatUtil.sendChat("Import failed: nothing in the clipboard matches " + label + " in this build");
         return false;
      }

      CODEC.setFeatures(features);
      if (!CODEC.deserializeFromObject(frag.values, false, filter)) {
         ChatUtil.sendChat("Import failed while applying " + label);
         return false;
      }
      VisualsConfigFile.saveNow();
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      ChatUtil.sendChat(describeImport(frag, label));
      return true;
   }

   private static String describeImport(LegacyConfigPort.FragmentResult frag, String label) {
      StringBuilder sb = new StringBuilder("Imported ").append(label).append(": ")
         .append(frag.settings).append(frag.settings == 1 ? " setting" : " settings");
      if (frag.renamedSettings > 0) {
         sb.append(" (").append(frag.renamedSettings).append(" migrated)");
      }
      if (!frag.droppedModules.isEmpty()) {
         sb.append(", ").append(frag.droppedModules.size()).append(" unknown module(s) skipped");
      }
      return sb.toString();
   }

   private static JsonObject readClipboardDocument() {
      try {
         return parseDocument(GuiScreen.getClipboardString());
      } catch (Exception e) {
         return null;
      }
   }

   private static JsonObject parseDocument(String payload) {
      String decoded = decodePayload(payload);
      JsonObject json = GsonConstants.GSON.fromJson(decoded, JsonObject.class);
      if (json == null) {
         ChatUtil.sendChat("Import failed: clipboard does not contain settings JSON");
      }
      return json;
   }

   private static String decodePayload(String input) {
      if (input == null) {
         return "";
      }
      byte[] bytes = null;
      if (input.startsWith("Name_")) {
         int underscores = 0;
         for (int i = 0; i < input.length(); i++) {
            if (input.charAt(i) == '_' && ++underscores >= 2) {
               bytes = Base64.getDecoder().decode(input.substring(i + 1));
               break;
            }
         }
      }
      if (bytes == null) {
         bytes = input.getBytes(StandardCharsets.UTF_8);
      }
      return ModuleConfigStorage.decryptConfigBytes(bytes);
   }

   private static String encodePayload(String name, String json) {
      String b64 = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
      return "Name_" + name + "_" + b64;
   }

   public static boolean exportCategory(Categorys category) {
      CODEC.setFeatures(category.getDisplayModules());
      JsonObject json = new JsonObject();
      String name = category.name();
      json.addProperty("ModuleOrCategoryName", name);
      JsonObject values = CODEC.serializeToObject(obj -> shouldExportCategoryProperty((ConfigProperty)obj));
      if (values == null) {
         return false;
      }
      json.add("Values", values);
      GuiScreen.setClipboardString(encodePayload(name, GsonConstants.GSON.toJson(json)));
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      ChatUtil.sendChat("Exported " + category.name() + " successfully to clipboard");
      return true;
   }

   private static Boolean shouldExportCategoryProperty(ConfigProperty prop) {
      return !(prop.getFeatureBase() instanceof Module)
         || (prop.getName().equals("M_T") && prop.getFeatureBase() instanceof Module)
         || prop instanceof AbstractFeature;
   }

   public static String encodeSettingGroup(Module module, SettingGroup group) {
      CODEC.setFeatures2(new Module[]{module});
      JsonObject json = new JsonObject();
      String name = group.getName();
      json.addProperty("ModuleOrCategoryName", name);
      JsonObject values = CODEC.serializeToObject(obj -> belongsToSettingGroup(group, (ConfigProperty)obj));
      if (values == null) {
         return null;
      }
      json.add("Values", values);
      return encodePayload(name, GsonConstants.GSON.toJson(json));
   }

   private static Boolean belongsToSettingGroup(SettingGroup group, ConfigProperty prop) {
      if (prop.getFeatureBase() instanceof Module && !(prop instanceof AbstractFeature)) {
         return false;
      }
      return prop == group
         || prop.getFeatureBase() == group
         || (prop instanceof Setting && isNestedSetting((Setting)prop, group))
         || (prop.getFeatureBase() instanceof Setting && isNestedSetting((Setting)prop.getFeatureBase(), group));
   }

   private static boolean isNestedSetting(Setting setting, SettingGroup group) {
      for (Setting child : (Iterable<Setting>)group.getChildren()) {
         if (child instanceof SettingGroup && isNestedSetting(setting, (SettingGroup)child)) {
            return true;
         }
         if (setting.getName().equals(child.getName())) {
            return true;
         }
      }
      return false;
   }

   public static boolean exportSettingGroup(Module module, SettingGroup group) {
      String encoded = encodeSettingGroup(module, group);
      if (encoded == null) {
         return false;
      }
      GuiScreen.setClipboardString(encoded);
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      ChatUtil.sendChat("Exported " + group.getDisplayName() + " successfully to clipboard");
      return true;
   }

   public static boolean exportModule(Module module) {
      CODEC.setFeatures2(new Module[]{module});
      JsonObject json = new JsonObject();
      String name = module.getName();
      json.addProperty("ModuleOrCategoryName", name);
      UnaryFunction filter = obj -> !(((ConfigProperty)obj).getFeatureBase() instanceof Module) || obj instanceof AbstractFeature;
      JsonObject values = CODEC.serializeToObject(filter);
      if (values == null) {
         return false;
      }
      json.add("Values", values);
      GuiScreen.setClipboardString(encodePayload(name, GsonConstants.GSON.toJson(json)));
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
      ChatUtil.sendChat("Exported " + module.getName() + " successfully to clipboard");
      return true;
   }
}