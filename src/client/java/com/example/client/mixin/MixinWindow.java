package com.example.client.mixin;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.Window;
import com.vexor.compat.Diag;
import net.vexor.client.gui.WindowIcon;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.server.packs.PackMetadataResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Window.class)
public abstract class MixinWindow {
   @Shadow
   public abstract long handle();

   @Inject(method = "setIcon", at = @At("TAIL"))
   private void vexor$setIcon(PackMetadataResources resources, IconSet iconSet, CallbackInfo ci) {
      try {
         this.vexor$setIcon$vb(resources, iconSet, ci);
      } catch (Throwable var5) {
         Diag.report(var5, "MixinWindow.vexor$setIcon");
      }
   }

   private void vexor$setIcon$vb(PackMetadataResources resources, IconSet iconSet, CallbackInfo ci) {
      Diag.hit("MixinWindow.vexor$setIcon");
      WindowIcon.apply(this.handle());
   }
}
