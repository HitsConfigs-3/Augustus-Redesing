package net.augustus.config;

import net.augustus.ui.account.AccountEntry;
import net.augustus.ui.account.AccountManagerScreen;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public class AccountConfigStorage extends JsonConfigFile {

   public void deserializeAccounts(JsonArray array) {
      AccountManagerScreen.accounts.clear();
      AccountEntry lastSession = null;
      for (JsonElement elem : array) {
         AccountEntry entry = loadAccountEntry(elem);
         if (entry != null) lastSession = entry;
      }
      // Only restore once, after all entries exist, even if an older file marked multiple rows.
      if (lastSession != null) lastSession.authenticateAsync();
   }

   private static AccountEntry loadAccountEntry(JsonElement elem) {

      try {
         JsonObject asJsonObject = elem.getAsJsonObject();
         AccountEntry accountEntry = new AccountEntry();
         accountEntry.fromJson(asJsonObject);
         AccountManagerScreen.accounts.add(accountEntry);
         if (asJsonObject.has("LoggedIn") && asJsonObject.get("LoggedIn").getAsBoolean()) return accountEntry;
      } catch (Exception e) {
         e.printStackTrace();
         System.err.println("Failed to load alt-account");
      }
      return null;
   }

   @Override
   public boolean alwaysReserializeOnSave() {
      return true;
   }

   public JsonArray serializeAccounts() {
      JsonArray array = new JsonArray();

      for (AccountEntry accountEntry : (Iterable<AccountEntry>)(AccountManagerScreen.accounts)) {
         try {
            array.add(accountEntry.toJson());
         } catch (Exception e) {
         }
      }

      return array;
   }

   @Override
   public Class getJsonType() {
      return JsonArray.class;
   }

   @Override
   public void deserialize(JsonElement elem) {
      this.deserializeAccounts((JsonArray)elem);
   }

   @Override
   public boolean markLoadedEvenIfEmpty() {
      return true;
   }

   @Override
   public JsonElement serialize() {
      return this.serializeAccounts();
   }

   @Override
   public String getSubDirectory() {
      return "settings";
   }

   @Override
   public String getName() {
      return "Accounts";
   }

}
