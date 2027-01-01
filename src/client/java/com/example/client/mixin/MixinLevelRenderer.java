package com.example.client.mixin;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.vexor.compat.Diag;
import com.vexor.phone.cam.Lens;
import net.vexor.client.module.impl.render.SkyFloat;
import net.vexor.client.util.ShaderOverlay;
import net.vexor.client.util.WorldQuads;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 port. LevelRenderer.renderLevel(..., Camera, Matrix4f, Matrix4f) became render(..., CameraRenderState, ...);
 * the world overlays (WorldQuads, floating Sky Lyrics, Iris fallback) now run at its TAIL with the matrices from
 * the camera state. The blindness/darkness sky hook moved to MixinNoRenderSkyCamera. The old
 * addLateDebugPass fog tweak has no 26.3 counterpart and was dropped.
 */
@Environment(EnvType.CLIENT)
@Mixin(LevelRenderer.class)
public abstract class MixinLevelRenderer {
   @Inject(
      method = "render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V",
      at = @At("TAIL")
   )
   private void vexor$overlayAfterLevel(
      GraphicsResourceAllocator allocator,
      boolean renderOutline,
      CameraRenderState cameraState,
      GpuBufferSlice terrainFog,
      Vector4f fogColor,
      boolean shouldRenderSky,
      boolean consistentDepthRequired,
      CallbackInfo ci
   ) {
      try {
         Diag.hit("MixinLevelRenderer.vexor$overlayAfterShaderPack");
         if (cameraState == null || Lens.big()) {
            return;
         }

         WorldQuads.render(cameraState.viewRotationMatrix, cameraState.projectionMatrix);
         SkyFloat.flushOverlay(cameraState.viewRotationMatrix, cameraState.projectionMatrix);
         if (ShaderOverlay.pending()) {
            ShaderOverlay.render(Minecraft.getInstance().gameRenderer.mainCamera(), cameraState.viewRotationMatrix, cameraState.projectionMatrix, terrainFog, terrainFog);
         }

         if (cameraState.fogType != null && cameraState.fogType != FogType.NONE) {
            RenderSystem.setShaderFog(terrainFog);
         }
      } catch (Throwable t) {
         Diag.report(t, "MixinLevelRenderer.vexor$overlayAfterShaderPack");
      }
   }
}