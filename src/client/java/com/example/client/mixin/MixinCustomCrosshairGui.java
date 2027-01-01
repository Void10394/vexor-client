package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.CustomCrosshairModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Hud.class)
public abstract class MixinCustomCrosshairGui {
   @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
   private void vexor$hideVanillaCrosshair(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      try {
         this.vexor$hideVanillaCrosshair$vb(graphics, deltaTracker, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinCustomCrosshairGui.vexor$hideVanillaCrosshair");
      }
   }

   private void vexor$hideVanillaCrosshair$vb(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
      Diag.hit("MixinCustomCrosshairGui.vexor$hideVanillaCrosshair");
      if (CustomCrosshairModule.active != null) {
         ci.cancel();
      }
   }
}
