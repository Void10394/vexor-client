package com.example.client.mixin;

import com.mojang.renderpearl.backend.opengl.DirectStateAccess;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLCapabilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Environment(EnvType.CLIENT)
@Mixin(DirectStateAccess.class)
public class MixinGlDevice {
   @Redirect(method = "create", at = @At(value = "FIELD", target = "Lorg/lwjgl/opengl/GLCapabilities;GL_ARB_direct_state_access:Z", opcode = 180))
   private static boolean vexor$blockDsaForAmd(GLCapabilities var0) {
      String var1 = GL11.glGetString(7937);
      return var0.GL_ARB_direct_state_access && (var1 == null || !var1.contains("AMD"));
   }
}
