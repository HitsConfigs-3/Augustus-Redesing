package net.augustus.commands.impl;


import net.augustus.ClientManagers;
import net.augustus.commands.Command;
import net.augustus.modules.world.Fucker;

public class FuckerCommand extends Command {

   public void commandAction(String[] args, String rawMessage) {
      Fucker fucker = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.fucker : null;
      if (fucker == null) {
         this.sendChat("§cFucker module is not available.");
         return;
      }

      if (args.length > 1) {
         if (args[1].equalsIgnoreCase("set") && args.length >= 3) {
            try {
               int id = Integer.parseInt(args[2]);
               fucker.customID.setValue(id);
               // Selecting "Custom" is what actually makes the ID take effect; without this the module
               // kept breaking beds while the user thought the command had done nothing.
               fucker.block.setSelectedValue("Custom");
               this.sendChat("Set Fucker block ID to §2" + id + "§r (Block: §2Custom§r).");
               return;
            } catch (NumberFormatException e) {
               this.sendChat("§c\"" + args[2] + "\" is not a valid block ID.");
               return;
            }
         } else if (args[1].equalsIgnoreCase("get")) {
            this.sendChat("Fucker block: §2" + fucker.block.getSelectedValue()
               + "§r, ID: §2" + (int)fucker.customID.getValue());
            return;
         }
      }

      this.sendUsageMessage();
   }

   public FuckerCommand() {
      super("fucker");
   }

   public void sendUsageMessage() {
      this.sendChat("§7" + this.getCommand() + " [§cset/get§7] [§2BlockID§7]");
   }

   public void helpMessage() {
      this.sendChat("§c" + this.getCommand() + "§7 (Get or set the blockID for custom mode)");
   }

}