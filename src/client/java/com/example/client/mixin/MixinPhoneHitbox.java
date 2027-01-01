package com.example.client.mixin;

import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zeichnet der Mod PolyHitbox Rahmen um Figuren, bleiben sie auf Fotos und Videos des Handys weg. Ohne den Mod tut dies nichts. */
@Pseudo
@Environment(EnvType.CLIENT)
@Mixin(targets = "org.polyfrost.polyhitbox.render.HitboxRenderer", remap = false)
public abstract class MixinPhoneHitbox {
   @Inject(
      method = {"submitHitboxes", "prepareWaitingBlends", "drawBlendsBehind", "drawBlendsInFront"},
      at = @At("HEAD"),
      cancellable = true,
      remap = false
   )
   private void vexor$phoneClean(CallbackInfo ci) {
      if (Lens.clean()) {
         ci.cancel();
      }
   }
}