package com.example.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Older builds registered the menu key as 344, GLFW's number for the right Shift key. 26.3 counts keys by SDL scancodes,
 * where 344 is no key at all, so the menu could not be opened. The default is right now (see GlRedirect in the build
 * tools); this turns a 344 that is already saved in options.txt into the right Shift key as well.
 */
@Environment(EnvType.CLIENT)
@Mixin(KeyMapping.class)
public abstract class MixinMenuKeyNumber {
   @Shadow
   public abstract String getName();

   @ModifyVariable(method = "setKey", at = @At("HEAD"), argsOnly = true)
   private InputConstants.Key vexor$pressableMenuKey(InputConstants.Key key) {
      return key.getType() == InputConstants.Type.KEYBOARD && key.getValue() == 344 && "key.vexor.open_gui".equals(this.getName())
         ? InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_RSHIFT)
         : key;
   }
}
