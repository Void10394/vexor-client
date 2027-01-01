package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.vexor.compat.Diag;
import net.vexor.client.module.impl.render.character.CharacterModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(LivingEntityRenderer.class)
public abstract class MixinCharacterLivingEntityRenderer {
   @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
   private void vexor$hideModelUnderCharacter(
      LivingEntityRenderState state, boolean bodyVisible, boolean translucent, boolean glowing, CallbackInfoReturnable<RenderType> cir
   ) {
      try {
         this.vexor$hideModelUnderCharacter$vb(state, bodyVisible, translucent, glowing, cir);
      } catch (Throwable var7) {
         Diag.report(var7, "MixinCharacterLivingEntityRenderer.vexor$hideModelUnderCharacter");
      }
   }

   @WrapOperation(
      method = "submit",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"
      )
   )
   private void vexor$hideLayersUnderCharacter(
      RenderLayer<?, ?> layer,
      PoseStack poseStack,
      SubmitNodeCollector collector,
      int light,
      EntityRenderState state,
      float yRot,
      float xRot,
      Operation<Void> original
   ) {
      if (!CharacterModule.hidesLayer(layer, state)) {
         original.call(new Object[]{layer, poseStack, collector, light, state, yRot, xRot});
      }
   }

   private void vexor$hideModelUnderCharacter$vb(
      LivingEntityRenderState state, boolean bodyVisible, boolean translucent, boolean glowing, CallbackInfoReturnable cir
   ) {
      Diag.hit("MixinCharacterLivingEntityRenderer.vexor$hideModelUnderCharacter");
      if (CharacterModule.hidesModel(state)) {
         cir.setReturnValue(null);
      }
   }
}
