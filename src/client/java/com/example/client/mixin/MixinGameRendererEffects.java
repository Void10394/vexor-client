package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class MixinGameRendererEffects {
   @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
   private void vexor$cancelTotemAnimation(ItemStack stack, CallbackInfo ci) {
      try {
         this.vexor$cancelTotemAnimation$vb(stack, ci);
      } catch (Throwable var4) {
         Diag.report(var4, "MixinGameRendererEffects.vexor$cancelTotemAnimation");
      }
   }

   @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"))
   private float vexor$cancelNauseaWobble(float portal, float nausea, Operation<Float> original) {
      return NoRenderModule.hideNauseaPortal() ? 0.0F : (Float)original.call(new Object[]{portal, nausea});
   }

   private void vexor$cancelTotemAnimation$vb(ItemStack stack, CallbackInfo ci) {
      Diag.hit("MixinGameRendererEffects.vexor$cancelTotemAnimation");
      if (NoRenderModule.hideTotemAnimation()) {
         ci.cancel();
      }
   }
}
