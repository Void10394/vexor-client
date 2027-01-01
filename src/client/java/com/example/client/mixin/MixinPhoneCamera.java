package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zoom und Selfie der Handykamera. Ohne offene Kamera-App bleibt alles, wie es ist. */
@Environment(EnvType.CLIENT)
@Mixin(value = Camera.class, priority = 1100)
public abstract class MixinPhoneCamera {
   @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
   private float vexor$phoneZoom(float fov) {
      return ((Camera)(Object)this).isPanoramicMode() ? fov : Lens.fov(fov);
   }

   @Shadow
   protected abstract void move(float forwards, float up, float right);

   @Inject(method = "alignWithEntity", at = @At("RETURN"))
   private void vexor$phoneLower(float partial, CallbackInfo ci) {
      float lower = Lens.lower();
      if (lower != 0.0F) {
         this.move(0.0F, -lower, 0.0F);
      }
   }

   @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
   private float vexor$phoneSelfie(float distance) {
      return Lens.distance(distance);
   }
}
