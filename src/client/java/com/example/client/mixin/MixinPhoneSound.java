package com.example.client.mixin;

import com.mojang.blaze3d.audio.Library;
import com.vexor.phone.audio.Speaker;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Das Handy klingt immer aus demselben Geraet wie das Spiel, auch wenn waehrend eines Anrufs ein Kopfhoerer eingesteckt wird. */
@Environment(EnvType.CLIENT)
@Mixin(SoundEngine.class)
public abstract class MixinPhoneSound {
   @Shadow
   @Final
   private Library library;

   @Inject(method = "loadLibrary", at = @At("RETURN"))
   private void vexor$phoneSound(CallbackInfo ci) {
      Speaker.device(this.library.currentDeviceName());
   }
}
