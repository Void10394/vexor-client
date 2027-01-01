package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.TimeChangerModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.ClientClockManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3 replacement for MixinTimeChangerClientLevel: server time now arrives as clock updates. */
@Environment(EnvType.CLIENT)
@Mixin(ClientClockManager.class)
public abstract class MixinTimeChangerClockManager {
   @Inject(method = "handleUpdates", at = @At("TAIL"))
   private void vexor$timeChangerServerClock(CallbackInfo ci) {
      try {
         Diag.hit("MixinTimeChangerClientLevel.vexor$timeChangerServerDayTime");
         TimeChangerModule timeChanger = TimeChangerModule.active;
         ClientLevel level = Minecraft.getInstance().level;
         if (timeChanger != null && level != null && level.clockManager() == (Object)this) {
            timeChanger.afterServerClockUpdate(level);
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinTimeChangerClientLevel.vexor$timeChangerServerDayTime");
      }
   }
}