package com.example.client.mixin;

import com.vexor.phone.Phone;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vexor Phone vor dem Gesicht: ganz zuletzt, nach Anzeigen und Clickgui. Hoehere Nummer = spaeter als MixinGameRenderer. */
@Environment(EnvType.CLIENT)
@Mixin(value = Minecraft.class, priority = 1100)
public abstract class MixinPhoneFrame {
   /** Die Handykamera zeichnet ihr eigenes Bild, bevor das Spiel seines ausrichtet. */
   @Inject(
      method = "renderFrame",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;update(Lnet/minecraft/client/DeltaTracker;)V")
   )
   private void vexor$phoneLens(boolean advance, CallbackInfo ci) {
      if (advance) {
         Phone.beforeWorld();
      }
   }

   @Inject(
      method = "renderFrame",
      at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=swapchainBlit")
   )
   private void vexor$phoneOnTop(boolean advance, CallbackInfo ci) {
      Phone.beforeBlit();
   }
}
