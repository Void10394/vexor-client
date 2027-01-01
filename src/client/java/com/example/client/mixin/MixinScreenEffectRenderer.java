package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.CustomFovModule;
import net.vexor.client.module.impl.render.NoRenderModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 port: renderScreenEffect became submit(float, SubmitNodeCollector, PlayerRenderState, CameraRenderState, boolean)
 * and getViewBlockingState became the extracted PlayerRenderState.blockOverlay.
 */
@Environment(EnvType.CLIENT)
@Mixin(ScreenEffectRenderer.class)
public abstract class MixinScreenEffectRenderer {
   @ModifyExpressionValue(method = "submit", at = @At(value = "NEW", target = "()Lcom/mojang/blaze3d/vertex/PoseStack;"))
   private PoseStack vexor$undoCustomFov(PoseStack poseStack) {
      float scale = CustomFovModule.screenEffectScale();
      if (scale != 1.0F) {
         poseStack.last().pose().scale(scale, scale, 1.0F);
      }

      return poseStack;
   }

   @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
   private static void vexor$cancelFireOverlay(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
      try {
         Diag.hit("MixinScreenEffectRenderer.vexor$cancelFireOverlay");
         if (NoRenderModule.hideFireOverlay()) {
            ci.cancel();
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinScreenEffectRenderer.vexor$cancelFireOverlay");
      }
   }
}