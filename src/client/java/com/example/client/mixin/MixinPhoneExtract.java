package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vexor.phone.cam.Lens;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Zeichnet das Spiel ein Bild fuer die Handykamera, darf es sich davon nichts merken: der Kartenausschnitt bleibt beim Spieler,
 * Meldungen ueber neue Chunks gehoeren der normalen Ansicht, und Hitboxen kommen nicht aufs Bild.
 */
@Environment(EnvType.CLIENT)
@Mixin(LevelExtractor.class)
public abstract class MixinPhoneExtract implements Lens.Sight {
   @Shadow
   private double prevCamRotX;

   @Override
   public void vexor$lookAgain() {
      this.prevCamRotX = Double.NaN;
   }

   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/SectionUpdateTracker;repositionCamera(Lnet/minecraft/core/SectionPos;)V")
   )
   private void vexor$phoneSections(SectionUpdateTracker tracker, SectionPos pos, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_SECTIONS)) {
         original.call(tracker, pos);
      }
   }

   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientChunkCache;flipUpdateTrackingSets()V")
   )
   private void vexor$phoneChunks(ClientChunkCache cache, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_CHUNKS)) {
         original.call(cache);
      }
   }

   @WrapOperation(
      method = "extract",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/debug/DebugRenderer;emitGizmos(Lnet/minecraft/client/renderer/culling/Frustum;DDDF)V")
   )
   private void vexor$phoneDebug(DebugRenderer renderer, Frustum frustum, double x, double y, double z, float partial, Operation<Void> original) {
      if (!Lens.guard(Lens.GUARD_DEBUG) && !Lens.clean()) {
         original.call(renderer, frustum, x, y, z, partial);
      }
   }
}