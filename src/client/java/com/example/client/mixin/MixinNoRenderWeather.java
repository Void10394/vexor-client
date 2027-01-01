package com.example.client.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(WeatherEffectRenderer.class)
public abstract class MixinNoRenderWeather {
   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private void vexor$hideWeather(WeatherRenderState state, RenderPass pass, CallbackInfo ci) {
      if (NoRenderModule.hideWeather()) {
         ci.cancel();
      }
   }

   /** Ohne das berechnete das Spiel bei Regen in jedem Bild hunderte Regensaeulen (rund 0,2 ms), die dann niemand zeichnet. */
   @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
   private void vexor$skipHiddenWeather(ClientLevel level, float partialTicks, Vec3 cameraPos, WeatherRenderState renderState, CallbackInfo ci) {
      if (NoRenderModule.hideWeather()) {
         ci.cancel();
      }
   }

}