package net.vexor.client.module.impl.render;

import net.vexor.client.event.Stage;
import net.vexor.client.event.impl.TickEvent;
import net.vexor.client.module.ClientModule;
import net.vexor.client.module.ModuleCategory;
import net.vexor.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.ClientClockManager;
import net.minecraft.core.Holder;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import java.util.Optional;
import com.example.client.mixin.AccessorClientClockInstance;

@Environment(EnvType.CLIENT)
public final class TimeChangerModule extends ClientModule {
   public static volatile TimeChangerModule active;
   private final NumberSetting time = this.addSetting("time", new NumberSetting("Time", 0.0F, -20000.0F, 20000.0F).step(1.0F));
   private ClientLevel trackedLevel;
   private long serverDayTime;
   private long appliedDayTime;

   public TimeChangerModule() {
      super("time-changer", "Time Changer", "Makes you able to set a custom time.", ModuleCategory.RENDER);
   }

   @Override
   protected void onEnable() {
      active = this;
      this.on(TickEvent.TYPE, Stage.POST, this::onPostTick);
      ClientLevel level = Minecraft.getInstance().level;
      if (level != null) {
         this.applyForcedTime(level);
      }
   }

   @Override
   protected void onDisable() {
      active = null;
      ClientLevel level = Minecraft.getInstance().level;
      if (level != null && level == this.trackedLevel) {
         writeDayTime(level, this.currentServerDayTime(level));
      }

      this.trackedLevel = null;
   }

   private void onPostTick(TickEvent event) {
      ClientLevel level = Minecraft.getInstance().level;
      if (level == null) {
         this.trackedLevel = null;
      } else {
         this.applyForcedTime(level);
      }
   }

   private void applyForcedTime(ClientLevel level) {
      this.serverDayTime = level == this.trackedLevel ? this.currentServerDayTime(level) : level.getOverworldClockTime();
      this.trackedLevel = level;
      this.appliedDayTime = this.forcedDayTime();
      writeDayTime(level, this.appliedDayTime);
   }

   private static void writeDayTime(ClientLevel level, long dayTime) {
      // 26.3: there is no ClientLevelData.setDayTime any more; the day cycle is the overworld WorldClock.
      if (level.getOverworldClockTime() != dayTime) {
         Optional<? extends Holder<WorldClock>> clock = level.registryAccess().get(WorldClocks.OVERWORLD);
         if (clock.isPresent()) {
            AccessorClientClockInstance instance = (AccessorClientClockInstance)(Object)((ClientClockManager)level.clockManager()).getInstance(clock.get());
            instance.vexor$setTotalTicks(dayTime);
            instance.vexor$setPartialTick(0.0F);
            level.environmentAttributes().invalidateTickCache();
         }
      }
   }

   /** Called after the server sent new clock values (MixinTimeChangerClockManager). */
   public void afterServerClockUpdate(ClientLevel level) {
      this.trackedLevel = level;
      this.serverDayTime = level.getOverworldClockTime();
      this.appliedDayTime = this.forcedDayTime();
      writeDayTime(level, this.appliedDayTime);
   }

   private long currentServerDayTime(ClientLevel level) {
      return this.serverDayTime + (level.getOverworldClockTime() - this.appliedDayTime);
   }

   public long interceptServerDayTime(ClientLevel level, long dayTime) {
      this.trackedLevel = level;
      this.serverDayTime = dayTime;
      this.appliedDayTime = this.forcedDayTime();
      return this.appliedDayTime;
   }

   private long forcedDayTime() {
      return (long)this.time.get();
   }
}
