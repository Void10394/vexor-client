package com.example.client.mixin;

import com.vexor.compat.Guard;
import net.vexor.client.gui.VexorTitleScreen;
import net.vexor.client.gui.mainmenu.DuskBackdrop;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Screen.class)
public abstract class MixinDuskBackdropScreen {
   @Shadow
   public int width;
   @Shadow
   public int height;

   @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
   private void vexor$duskBackdrop(GuiGraphicsExtractor var1, float var2, CallbackInfo var3) {
      try {
         this.vexor$duskBackdrop$vb(var1, var2, var3);
      } catch (Throwable var5) {
         Guard.report(var5, "MixinDuskBackdropScreen.vexor$duskBackdrop");
      }
   }

   private void vexor$duskBackdrop$vb(GuiGraphicsExtractor var1, float var2, CallbackInfo var3) {
      if (VexorTitleScreen.enabled()) {
         var3.cancel();
         DuskBackdrop.draw(var1, this.width, this.height);
         var1.nextStratum();
      }
   }
}
