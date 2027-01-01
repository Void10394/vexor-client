package com.example.client.mixin;

import com.mojang.blaze3d.platform.Lighting;
import com.vexor.phone.cam.Glow;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nur im eigenen Bild der Selfie-Kamera: das Licht auf den Figuren kommt von vorn. */
@Environment(EnvType.CLIENT)
@Mixin(Lighting.class)
public abstract class MixinPhoneLight {
   @Inject(method = "setupFor", at = @At("HEAD"), cancellable = true)
   private void vexor$selfie(Lighting.Entry entry, CallbackInfo ci) {
      if (entry == Lighting.Entry.LEVEL && Glow.use()) {
         ci.cancel();
      }
   }
}
