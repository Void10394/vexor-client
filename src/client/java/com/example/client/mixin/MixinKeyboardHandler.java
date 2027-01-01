package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.vexor.compat.Diag;
import com.vexor.compat.Keys;
import com.vexor.vk.VkImGui;
import net.vexor.client.VexorClientMod;
import net.vexor.client.event.impl.KeyInputEvent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(KeyboardHandler.class)
public abstract class MixinKeyboardHandler {
   @WrapMethod(method = "keyPress")
   private void vexor$openGuiFirst(long window, int action, KeyEvent event, Operation<Void> original) {
      boolean guiKey = action != 0 && VkImGui.usable() && VexorClientMod.isGuiKey(window, event);
      if (!guiKey || action != 1 || !VexorClientMod.toggleGuiFromKey()) {
         original.call(new Object[]{window, action, event});
         if (guiKey) {
            VexorClientMod.dropGuiClicks();
         }
      }
   }

   @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
   private void vexor$onKeyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
      try {
         this.vexor$onKeyPress$vb(window, action, event, ci);
      } catch (Throwable var7) {
         Diag.report(var7, "MixinKeyboardHandler.vexor$onKeyPress");
      }
   }

   private void vexor$onKeyPress$vb(long window, int action, KeyEvent event, CallbackInfo ci) {
      Diag.hit("MixinKeyboardHandler.vexor$onKeyPress");
      if (VkImGui.inputReady()) {
         Keys.track(event, action);
      }

      if (KeyInputEvent.dispatch(Keys.key(event), Keys.scancode(event), action, Keys.modifiers(event))) {
         ci.cancel();
      }
   }
}
