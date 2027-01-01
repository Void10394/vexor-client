package com.example.client.mixin;

import net.vexor.client.module.impl.client.PerformanceModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.render.GuiItemAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bewegte Gegenstaende in der Oberflaeche (Verzauberungsglanz, Uhr, Kompass) zeichnet das Spiel in jedem Bild neu in seinen
 * Zwischenspeicher. Bei 1000 Bildern pro Sekunde sieht das niemand; 60-mal pro Sekunde reicht. Solange die Felder am Bildende nicht
 * freigegeben werden, gelten sie als fertig und werden nur noch kopiert.
 */
@Environment(EnvType.CLIENT)
@Mixin(GuiItemAtlas.class)
public abstract class MixinFastItemAtlas {
   @Unique
   private static final long VEXOR$PAUSE = 16_000_000L;
   @Unique
   private long vexor$released;

   @Inject(method = "endFrame", at = @At("HEAD"), cancellable = true)
   private void vexor$keepAnimated(CallbackInfo ci) {
      if (PerformanceModule.optimizationsEnabled()) {
         long now = System.nanoTime();
         if (now - this.vexor$released < VEXOR$PAUSE) {
            ci.cancel();
         } else {
            this.vexor$released = now;
         }
      }
   }
}