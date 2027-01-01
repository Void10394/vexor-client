package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SectionOcclusionGraph;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ChunkLoadingRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Das Bild der Handykamera verschiebt weder den Kartenausschnitt noch die Rechnung, welche Chunks sichtbar sind. */
@Environment(EnvType.CLIENT)
@Mixin(LevelRenderer.class)
public abstract class MixinPhoneLevel implements Lens.Extra {
   @Shadow
   @Final
   private RenderTarget entityOutlineTarget;

   @Override
   public RenderTarget vexor$target() {
      return this.entityOutlineTarget;
   }

   @WrapOperation(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/LevelRenderer;repositionCamera(Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
      )
   )
   private void vexor$phoneView(LevelRenderer renderer, CameraRenderState camera, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_VIEW)) {
         original.call(renderer, camera);
      }
   }

   @WrapOperation(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/SectionOcclusionGraph;update(Lnet/minecraft/client/renderer/state/level/CameraRenderState;ILnet/minecraft/client/renderer/state/level/ChunkLoadingRenderState;)V"
      )
   )
   private void vexor$phoneGraph(SectionOcclusionGraph graph, CameraRenderState camera, int fov, ChunkLoadingRenderState chunks, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_GRAPH)) {
         original.call(graph, camera, fov, chunks);
      }
   }
}