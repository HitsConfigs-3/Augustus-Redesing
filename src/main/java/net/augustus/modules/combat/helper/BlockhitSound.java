package net.augustus.modules.combat.helper;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.EventManager;
import net.augustus.events.EventTick;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Module;
import net.augustus.modules.combat.KillAura;
import net.augustus.modules.legit.AutoBlock;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.utils.interfaces.MC;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

public final class BlockhitSound implements MC, TickListener, LoadWorldListener {
   private static final int BLOCK_MEMORY_TICKS = 6;
   private static final int SWING_CONFIRM_TICKS = 14;
   private static final double MELEE_RANGE_SQ = 16.0;
   private static final Map<String, ResourceLocation> SOUNDS = new LinkedHashMap<>();

   static {
      SOUNDS.put("Anvil", new ResourceLocation("random.anvil_land"));
      SOUNDS.put("Hitmarker", new ResourceLocation("augustus:sounds/mlg/hitmarker.ogg"));
      SOUNDS.put("Orb", new ResourceLocation("random.orb"));
      SOUNDS.put("Pling", new ResourceLocation("note.pling"));
      SOUNDS.put("Break", new ResourceLocation("random.break"));
      SOUNDS.put("IronGolem", new ResourceLocation("mob.irongolem.hit"));
      SOUNDS.put("Pop", new ResourceLocation("random.pop"));
      SOUNDS.put("Ghostly", new ResourceLocation("augustus:sounds/ghostly.ogg"));
   }

   public static final class Settings {
      private final BooleanValue enabled;
      private final StringValue type;
      private final DoubleValue volume;

      public Settings(Module module, SettingGroup group) {
         this.enabled = new BooleanValue(module, "BlockhitSound", false, group);
         this.type = new StringValue(module, "BlockhitSoundType", "Anvil", SOUNDS.keySet().toArray(new String[0]), group);
         this.type.withVisibility(this.enabled::getValue);
         this.volume = new DoubleValue(module, "BlockhitSoundVolume", 0.8, 0.0, 2.0, 2, group).visibleWhen(this.enabled::getValue);
      }

      private void play(EntityPlayer player) {
         float gain = (float)this.volume.getValue();
         if (gain <= 0.0F) {
            return;
         }
         ResourceLocation sound = SOUNDS.getOrDefault(this.type.getSelectedValue(), SOUNDS.get("Anvil"));
         float pitch = 0.9F + mc.theWorld.rand.nextFloat() * 0.2F;
         mc.getSoundHandler().playSound(new PositionedSoundRecord(sound, gain, pitch, (float)player.posX, (float)player.posY, (float)player.posZ));
      }
   }

   private final KillAura killAura;
   private final AutoBlock autoBlock;
   private final Map<EntityPlayer, Swing> swings = new IdentityHashMap<>();
   private EntityPlayer localPlayer;
   private long tick;
   private long blockedUntil;
   private long lastDamageTick;
   private int lastHurtTime;
   private float lastHealth;

   private BlockhitSound(KillAura killAura, AutoBlock autoBlock) {
      this.killAura = killAura;
      this.autoBlock = autoBlock;
   }

   public static void register(KillAura killAura, AutoBlock autoBlock) {
      BlockhitSound listener = new BlockhitSound(killAura, autoBlock);
      EventManager.getEventBus().subscribe(EventTick.ID, listener);
      EventManager.getEventBus().subscribe(EventLoadWorld.ID, listener);
   }

   private Settings activeSettings() {
      boolean aura = this.killAura.isToggled() && this.killAura.blockhitSound.enabled.getValue();
      boolean auto = this.autoBlock.isToggled() && this.autoBlock.blockhitSound.enabled.getValue();
      if (auto && (!aura || this.autoBlock.isKillAuraNotBlocking())) {
         return this.autoBlock.blockhitSound;
      }
      return aura ? this.killAura.blockhitSound : null;
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.reset();
   }

   private void reset() {
      this.localPlayer = null;
      this.swings.clear();
      this.tick = 0;
      this.blockedUntil = 0;
      this.lastDamageTick = -3;
   }

   @Override
   public void onLateTick() {
      Settings settings = this.activeSettings();
      EntityPlayer player = mc.thePlayer;
      if (settings == null || player == null || mc.theWorld == null) {
         if (this.localPlayer != null) {
            this.reset();
         }
         return;
      }

      float health = player.getCurrentHealth();
      if (player != this.localPlayer) {
         this.reset();
         this.localPlayer = player;
         this.lastHurtTime = player.hurtTime;
         this.lastHealth = health;
      }
      ++this.tick;
      if (player.isBlocking()) {
         this.blockedUntil = this.tick + BLOCK_MEMORY_TICKS;
      }
      boolean hurt = player.hurtTime > this.lastHurtTime || health < this.lastHealth;
      this.lastHurtTime = player.hurtTime;
      this.lastHealth = health;
      boolean nearbySwing = this.updateSwings(player);
      // The hurt animation and health update for one hit can arrive on separate ticks.
      if (hurt && this.tick - this.lastDamageTick > 2) {
         this.lastDamageTick = this.tick;
         if (this.tick <= this.blockedUntil && nearbySwing) {
            settings.play(player);
         }
      }
   }

   private boolean updateSwings(EntityPlayer player) {
      boolean nearby = false;
      for (Object entry : mc.theWorld.playerEntities) {
         if (entry == player || !(entry instanceof EntityPlayer)) {
            continue;
         }
         EntityPlayer other = (EntityPlayer)entry;
         Swing swing = this.swings.computeIfAbsent(other, key -> new Swing());
         if (other.isSwingInProgress && (!swing.swinging || other.swingProgressInt < swing.progress)) {
            swing.validUntil = this.tick + SWING_CONFIRM_TICKS;
         }
         swing.swinging = other.isSwingInProgress;
         swing.progress = other.swingProgressInt;
         swing.lastSeen = this.tick;
         if (this.tick <= swing.validUntil && other.getDistanceSqToEntity(player) <= MELEE_RANGE_SQ) {
            nearby = true;
         }
      }
      this.swings.values().removeIf(swing -> swing.lastSeen != this.tick);
      return nearby;
   }

   private static final class Swing {
      boolean swinging;
      int progress;
      long validUntil;
      long lastSeen;
   }
}
