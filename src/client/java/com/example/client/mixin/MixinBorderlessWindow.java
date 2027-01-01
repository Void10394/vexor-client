package com.example.client.mixin;

import com.mojang.blaze3d.platform.Window;
import net.vexor.client.gui.BorderlessFullscreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;

@Environment(EnvType.CLIENT)
@Mixin(Window.class)
public abstract class MixinBorderlessWindow implements BorderlessFullscreen.Switchable {
   @Override
   public boolean vexor$isBorderless() {
      return BorderlessFullscreen.wanted();
   }

   @Override
   public void vexor$reapplyMode() {
   }
}
