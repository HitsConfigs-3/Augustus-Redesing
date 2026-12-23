package net.augustus.modules.modes.fastladder;

import net.augustus.events.EventMotion;
import net.augustus.events.listeners.MotionListener;
import net.augustus.modules.movement.FastLadder;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;

public class PolarFastLadderMode extends FastLadderMode implements MotionListener {
   public final DoubleValue polarMotionY;

   public PolarFastLadderMode(FastLadder fastLadder, SettingGroup settingGroup) {
      super(fastLadder, settingGroup, "Polar");
      DoubleValue setting = new DoubleValue(this.parentModule, "PolarMotionY", 0.4, 0.2, 0.6, 3, this.modeSetting);
      setting = setting.named("PolarY");
      this.polarMotionY = setting.visibleWhen(() -> this.isSelected());
   }

   @Override
   public void onPreMotion(EventMotion event) {
      if (!((FastLadder)this.parentModule).isClimbing()) {
         return;
      }

      event.setOnGround(true);
      mc.thePlayer.motionY = this.polarMotionY.getValue();
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)18);
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }
}
