package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.ModuleRegistry;
import net.vexor.client.module.impl.render.FullbrightModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 replacement for MixinLightTexture (Fullbright): the lightmap values are now computed
 * in LightmapRenderStateExtractor.extract into a LightmapRenderState.
 */
@Environment(EnvType.CLIENT)
@Mixin(LightmapRenderStateExtractor.class)
public abstract class MixinLightmapExtractor {
   @Inject(method = "extract", at = @At("TAIL"))
   private void vexor$fullbrightGamma(LightmapRenderState renderState, float partialTicks, CallbackInfo ci) {
      try {
         FullbrightModule fullbright = ModuleRegistry.get(FullbrightModule.class);
         if (fullbright != null && fullbright.isEnabled() && renderState.needsUpdate) {
            renderState.brightness = fullbright.gamma();
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinLightTexture.vexor$fullbrightGamma");
      }
   }
}