package com.example.client.mixin;

import com.vexor.phone.Phone;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Handytaste zaehlt einmal je Druecken, auch wenn man sie laenger haelt, und merkt sich, ob Umschalt dabei war. */
@Environment(EnvType.CLIENT)
@Mixin(value = KeyboardHandler.class, priority = 900)
public abstract class MixinPhoneKeys {
   @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
   private void vexor$phoneKey(long handle, int action, KeyEvent event, CallbackInfo ci) {
      if (Phone.key(action, event)) {
         ci.cancel();
      }
   }
}
