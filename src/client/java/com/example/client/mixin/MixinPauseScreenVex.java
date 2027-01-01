package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.gui.VexPause;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vexor 2.0 pause menu: re-layout + card (see VexPause). Vanilla and mod buttons stay what they are. */
@Environment(EnvType.CLIENT)
@Mixin(PauseScreen.class)
public abstract class MixinPauseScreenVex {
   @Inject(method = "init", at = @At("TAIL"))
   private void vexor$vexInit(CallbackInfo ci) {
      try {
         Diag.hit("MixinPauseScreenVex.vexor$vexInit");
         VexPause.onInit((PauseScreen)(Object)this);
      } catch (Throwable t) {
         Diag.report(t, "MixinPauseScreenVex.vexor$vexInit");
      }
   }

   @Inject(method = "extractRenderState", at = @At("HEAD"))
   private void vexor$vexFrame(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
      try {
         VexPause.frame((PauseScreen)(Object)this);
      } catch (Throwable t) {
         Diag.report(t, "MixinPauseScreenVex.vexor$vexFrame");
      }
   }

   @Inject(method = "extractBackground", at = @At("TAIL"))
   private void vexor$vexCard(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
      try {
         VexPause.drawCard((PauseScreen)(Object)this, graphics);
      } catch (Throwable t) {
         Diag.report(t, "MixinPauseScreenVex.vexor$vexCard");
      }
   }
}
