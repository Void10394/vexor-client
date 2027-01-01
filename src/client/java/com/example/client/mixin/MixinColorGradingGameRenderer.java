package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.ColorGradingModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3 port: GameRenderer.render() lost its (DeltaTracker, boolean) parameters; the flag now lives in gameRenderState(). */
@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class MixinColorGradingGameRenderer {
   @Inject(method = "render()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
   private void vexor$colorGrading(CallbackInfo ci) {
      try {
         Diag.hit("MixinColorGradingGameRenderer.vexor$colorGrading");
         if (ColorGradingModule.active != null) {
            ColorGradingModule.afterWorld(((GameRenderer)(Object)this).gameRenderState().shouldRenderLevel);
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinColorGradingGameRenderer.vexor$colorGrading");
      }
   }
}