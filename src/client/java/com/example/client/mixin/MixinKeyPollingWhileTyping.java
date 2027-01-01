package com.example.client.mixin;

import com.example.client.input.TypingGuard;
import net.vexor.client.input.VexorKeyPolling;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Die direkte Tastenabfrage (GLFW) ignoriert Bildschirme. Solange im Chat getippt wird,
 * meldet sie deshalb "nicht gedrueckt", damit keine Vexor-Funktion durch Tippen ausgeloest wird.
 */
@Environment(EnvType.CLIENT)
@Mixin(VexorKeyPolling.class)
public abstract class MixinKeyPollingWhileTyping {
   @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
   private static void vexor$noKeyWhileTyping(CallbackInfoReturnable<Boolean> cir) {
      if (TypingGuard.isTyping()) {
         cir.setReturnValue(false);
      }
   }
}
