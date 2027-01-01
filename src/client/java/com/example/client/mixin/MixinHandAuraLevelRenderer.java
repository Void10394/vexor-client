package com.example.client.mixin;

import net.vexor.client.module.impl.render.HandAuraPass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Umrisse von Figuren liegen im Spiel ueber der Hand; sie muss also vorher im Bild sein, siehe MixinHandAuraGameRenderer. */
@Environment(EnvType.CLIENT)
@Mixin(LevelRenderer.class)
public abstract class MixinHandAuraLevelRenderer {
   @Shadow
   private boolean currentFrameRendersEntityOutline;

   @Inject(method = "blitEntityOutline", at = @At("HEAD"))
   private void vexor$handBeforeOutline(CallbackInfo ci) {
      if (this.currentFrameRendersEntityOutline) {
         HandAuraPass.flush();
      }
   }
}