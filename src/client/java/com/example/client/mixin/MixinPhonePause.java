package com.example.client.mixin;

import com.vexor.phone.Phone;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Escape beim Umsehen mit der Handykamera fuehrt zurueck zum Handy statt ins Pausenmenue. */
@Environment(EnvType.CLIENT)
@Mixin(Minecraft.class)
public abstract class MixinPhonePause {
   @Inject(method = "pauseGame", at = @At("HEAD"), cancellable = true)
   private void vexor$phonePause(boolean suppress, CallbackInfo ci) {
      if (Phone.pause()) {
         ci.cancel();
      }
   }
}
