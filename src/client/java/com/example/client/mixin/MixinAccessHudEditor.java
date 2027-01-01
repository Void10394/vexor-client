package com.example.client.mixin;

import com.vexor.access.HudGate;
import net.vexor.client.gui.HudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Der HUD-Editor zeigt keine Vorschau von Teilen, die nicht freigeschaltet sind. */
@Mixin(value = HudRenderer.class, remap = false)
public abstract class MixinAccessHudEditor {
   @Inject(method = "drawSpotify", at = @At("HEAD"), cancellable = true, remap = false)
   private void vexor$spotify(CallbackInfo ci) {
      stop("spotify", ci);
   }

   private static void stop(String element, CallbackInfo ci) {
      if (!HudGate.allowed(element)) {
         ci.cancel();
      }
   }
}
