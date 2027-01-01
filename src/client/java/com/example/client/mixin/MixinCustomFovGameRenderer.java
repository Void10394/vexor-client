package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.CustomFovModule;
import net.vexor.client.module.impl.render.ZoomModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 26.3 port: the world FOV is Camera.calculateFov, the first-person hand FOV is Camera.calculateHudFov
 * (fixed 70 in vanilla). 1.21.11 also applied Zoom here.
 */
@Environment(EnvType.CLIENT)
@Mixin(Camera.class)
public abstract class MixinCustomFovGameRenderer {
   @Shadow
   public abstract boolean isPanoramicMode();

   @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
   private float vexor$customFov(float original) {
      try {
         if (this.isPanoramicMode()) {
            return original;
         }

         CustomFovModule module = CustomFovModule.active;
         float fov = module != null ? module.fov() : original;
         return ZoomModule.fov(fov);
      } catch (Throwable t) {
         Diag.report(t, "MixinCustomFovGameRenderer.vexor$customFov");
         return original;
      }
   }

   @ModifyReturnValue(method = "calculateHudFov", at = @At("RETURN"))
   private float vexor$customHandFov(float original) {
      try {
         CustomFovModule module = CustomFovModule.active;
         float fov = module != null && !this.isPanoramicMode() ? original * module.handFov() / 70.0F : original;
         CustomFovModule.hudFovApplied(original, fov);
         return fov;
      } catch (Throwable t) {
         Diag.report(t, "MixinCustomFovGameRenderer.vexor$customHandFov");
         return original;
      }
   }
}
