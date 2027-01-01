package com.example.client.mixin;

import com.vexor.compat.Diag;
import net.vexor.client.gui.VexPause;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vexor 2.0 pause menu: buttons on it get the Vexor background instead of the vanilla sprite. */
@Environment(EnvType.CLIENT)
@Mixin(AbstractButton.class)
public abstract class MixinAbstractButtonVex {
   @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
   private void vexor$vexButton(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      try {
         AbstractButton self = (AbstractButton)(Object)this;
         if (VexPause.styles(self)) {
            VexPause.drawButton(self, graphics);
            ci.cancel();
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinAbstractButtonVex.vexor$vexButton");
      }
   }
}
