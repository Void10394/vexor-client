package com.example.client.mixin;

import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3: Regenspritzer und Regengeraeusch wohnen hier, vorher in WeatherEffectRenderer.tickRainParticles. */
@Environment(EnvType.CLIENT)
@Mixin(ClientLevel.class)
public abstract class MixinNoRenderRain {
   @Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true)
   private void vexor$hideRainSplashes(CallbackInfo ci) {
      if (NoRenderModule.hideWeather()) {
         ci.cancel();
      }
   }
}
