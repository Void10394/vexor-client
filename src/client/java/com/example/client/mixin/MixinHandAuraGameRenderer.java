package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.vexor.compat.Diag;
import com.vexor.phone.cam.Lens;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.vexor.client.module.impl.render.HandAuraModule;
import net.vexor.client.module.impl.render.HandAuraPass;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 replacement for MixinHandAuraItemInHandRenderer: first-person hands are drawn in GameRenderer.renderItemInHand
 * in their own "Item in hand" render pass. While Hand Aura captures, that pass draws into the capture target, and the
 * aura is composed onto the main target once the method returns.
 */
@Environment(EnvType.CLIENT)
@Mixin(GameRenderer.class)
public abstract class MixinHandAuraGameRenderer {
   @Shadow
   @Final
   private List<PostChain> appliedPostEffects;

   @WrapOperation(
      method = "renderItemInHand",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"
      )
   )
   private RenderPass vexor$handAuraPass(
      CommandEncoder encoder,
      Supplier<String> label,
      GpuTextureView color,
      Optional<?> clearColor,
      GpuTextureView depth,
      OptionalDouble clearDepth,
      Operation<RenderPass> original
   ) {
      boolean capture = false;
      try {
         capture = HandAuraModule.active != null && !Lens.big() && HandAuraModule.beginCapture();
      } catch (Throwable t) {
         Diag.report(t, "MixinHandAuraGameRenderer.vexor$handAuraPass");
      }

      if (capture) {
         return original.call(encoder, label, HandAuraPass.captureColor(), HandAuraPass.CLEAR_COLOR, HandAuraPass.captureDepth(), HandAuraPass.CLEAR_DEPTH);
      }

      return original.call(encoder, label, color, clearColor, depth, clearDepth);
   }

   @Inject(method = "renderItemInHand", at = @At("RETURN"))
   private void vexor$handAuraCompose(CallbackInfo ci) {
      try {
         Diag.hit("MixinHandAuraGameRenderer.vexor$handAuraCompose");
         if (HandAuraPass.capturing()) {
            HandAuraModule.endCapture(true);
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinHandAuraGameRenderer.vexor$handAuraCompose");
      }
   }

   // Die Hand darf auf den Durchgang von Motion Blur warten. Zeichnet das Spiel vorher noch etwas ueber das Bild oder liest
   // es, muss sie davor hinein: Feuer und Wasser vor den Augen, das Fadenkreuz aus F3, Nachbearbeitung, das Weltbild.

   @Inject(
      method = "render3dHud",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"
      )
   )
   private void vexor$handBeforeScreenEffects(CallbackInfo ci) {
      HandAuraPass.flush();
   }

   @Inject(
      method = "render3dHud",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/DebugCrosshairRenderer;render(Lnet/minecraft/client/renderer/state/level/CameraRenderState;ILcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"
      )
   )
   private void vexor$handBeforeDebugCrosshair(CallbackInfo ci) {
      HandAuraPass.flush();
   }

   @Inject(method = "applyPostEffects", at = @At("HEAD"))
   private void vexor$handBeforePostEffects(CallbackInfo ci) {
      if (!this.appliedPostEffects.isEmpty()) {
         HandAuraPass.flush();
      }
   }

   @Inject(method = "takeAutoScreenshot", at = @At("HEAD"))
   private void vexor$handBeforeWorldImage(CallbackInfo ci) {
      HandAuraPass.flush();
   }
}