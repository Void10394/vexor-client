package com.example.client.mixin;

import net.vexor.client.event.impl.KeyInputEvent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Verhindert, dass Vexor-Tastenkombinationen ausgeloest werden, waehrend im Chat
 * (oder in einem anderen Textfeld) getippt wird. Die Taste wird dann normal als Text verarbeitet.
 */
@Environment(EnvType.CLIENT)
@Mixin(KeyInputEvent.class)
public abstract class MixinKeybindsWhileTyping {
   @Inject(method = "dispatch", at = @At("HEAD"), cancellable = true)
   private static void vexor$skipWhileTyping(int key, int scancode, int action, int mods, CallbackInfoReturnable<Boolean> cir) {
      try {
         Screen screen = Minecraft.getInstance().gui.screen();
         if (screen == null) {
            return;
         }
         if (screen instanceof ChatScreen || screen.getFocused() instanceof EditBox) {
            cir.setReturnValue(false);
         }
      } catch (Throwable ignored) {
      }
   }
}
