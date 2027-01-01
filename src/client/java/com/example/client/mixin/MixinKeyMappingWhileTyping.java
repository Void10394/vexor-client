package com.example.client.mixin;

import com.example.client.input.TypingGuard;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zentrale Sperre fuer alle Tastenkombinationen (Vanilla, Vexor und Mods wie MAA): Solange im Chat
 * oder einem Textfeld getippt wird, meldet jede Taste "nicht gedrueckt" und loest nichts aus.
 * consumeClick() wird trotzdem ausgefuehrt, damit gespeicherte Druecke verbraucht werden.
 */
@Environment(EnvType.CLIENT)
@Mixin(KeyMapping.class)
public abstract class MixinKeyMappingWhileTyping {
   @Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
   private void vexor$noDownWhileTyping(CallbackInfoReturnable<Boolean> cir) {
      if (TypingGuard.isTyping()) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "consumeClick", at = @At("RETURN"), cancellable = true)
   private void vexor$noClickWhileTyping(CallbackInfoReturnable<Boolean> cir) {
      if (TypingGuard.isTyping()) {
         cir.setReturnValue(false);
      }
   }
}
