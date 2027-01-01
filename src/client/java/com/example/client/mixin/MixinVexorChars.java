package com.example.client.mixin;

import com.vexor.compat.Keys;
import com.vexor.vk.VkImGui;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class MixinVexorChars {
   @Inject(method = "charTyped", at = @At("HEAD"))
   private void vexor$char(long var1, CharacterEvent var3, CallbackInfo var4) {
      if (VkImGui.inputReady()) {
         Keys.charTyped(var3);
      }
   }
}
