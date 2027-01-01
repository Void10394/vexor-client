package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.vexor.client.module.impl.render.PinkWater;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.block.FluidRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 26.3 replacement for MixinLiquidBlockRenderer: LiquidBlockRenderer became FluidRenderer, getLightColor became
 * getLightCoords and vertex(...) now takes one packed ARGB colour instead of setColor(r, g, b, a).
 */
@Environment(EnvType.CLIENT)
@Mixin(FluidRenderer.class)
public abstract class MixinFluidRendererPinkWater {
   @ModifyReturnValue(method = "getLightCoords", at = @At("RETURN"))
   private int vexor$pinkWaterGlow(int light) {
      return PinkWater.light(light);
   }
}