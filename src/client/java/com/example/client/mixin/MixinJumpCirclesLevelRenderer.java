package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.JumpCirclesModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.3: renderBlockDestroyAnimation(PoseStack, BufferSource, ...) became submitBlockDestroyAnimation(PoseStack, SubmitNodeCollector, ...). */
@Environment(EnvType.CLIENT)
@Mixin(LevelRenderer.class)
public abstract class MixinJumpCirclesLevelRenderer {
   @Inject(method = "submitBlockDestroyAnimation", at = @At("HEAD"))
   private void vexor$jumpCircles(PoseStack poseStack, SubmitNodeCollector collector, LevelRenderState levelRenderState, CallbackInfo ci) {
      try {
         Diag.hit("MixinJumpCirclesLevelRenderer.vexor$jumpCircles");
         if (JumpCirclesModule.active != null) {
            JumpCirclesModule.renderLevel(levelRenderState.cameraRenderState, collector, poseStack);
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinJumpCirclesLevelRenderer.vexor$jumpCircles");
      }
   }
}