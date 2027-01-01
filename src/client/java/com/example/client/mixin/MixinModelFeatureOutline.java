package com.example.client.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.compat.OutlineCopies;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Figuren und Ruestungen: merkt sich ihre Eckpunkte und benutzt sie fuer den Umriss noch einmal. */
@Environment(EnvType.CLIENT)
@Mixin(ModelFeatureRenderer.class)
public abstract class MixinModelFeatureOutline extends RenderTypeFeatureRenderer<ModelFeatureRenderer.Submit<?>> {
   @Unique
   private OutlineCopies.Buffer vexor$into;
   @Unique
   private int vexor$before;

   @Inject(method = "prepareModel", at = @At("HEAD"), cancellable = true)
   private void vexor$outlineFromModel(ModelFeatureRenderer.Submit<?> submit, CallbackInfo ci) {
      this.vexor$into = null;
      RenderType type = submit.renderType();
      if (type.isOutline()) {
         OutlineCopies.outlineSeen();
         OutlineCopies.Range range = ((OutlineCopies.Source)(Object)submit.pose()).vexor$range();
         if (range != null && range.shape() == submit.model() && range.state() == submit.state()) {
            VertexConsumer out = this.getVertexBuilder(type);
            if (OutlineCopies.CHECK) {
               this.vexor$into = out instanceof OutlineCopies.Buffer buffer ? buffer : null;
               this.vexor$before = this.vexor$into == null ? 0 : this.vexor$into.vexor$count();
               return;
            }

            if (out instanceof OutlineCopies.Buffer buffer && buffer.vexor$copy(range, submit.tintedColor())) {
               OutlineCopies.copied++;
               ci.cancel();
               return;
            }
         }

         OutlineCopies.computed++;
      } else if (OutlineCopies.active()
         && submit.sheetedDecalPose() == null
         && type.canConsolidateConsecutiveGeometry()
         && this.getVertexBuilder(type) instanceof OutlineCopies.Buffer buffer) {
         this.vexor$into = buffer;
         this.vexor$before = buffer.vexor$count();
      }
   }

   @Inject(method = "prepareModel", at = @At("TAIL"))
   private void vexor$rememberModel(ModelFeatureRenderer.Submit<?> submit, CallbackInfo ci) {
      OutlineCopies.Buffer buffer = this.vexor$into;
      if (buffer != null) {
         this.vexor$into = null;
         OutlineCopies.Source source = (OutlineCopies.Source)(Object)submit.pose();
         if (OutlineCopies.CHECK && submit.renderType().isOutline()) {
            OutlineCopies.compare(source.vexor$range(), buffer, buffer.vexor$count() - this.vexor$before, submit.model().getClass().getSimpleName());
         } else {
            source.vexor$range(buffer.vexor$last(buffer.vexor$count() - this.vexor$before, submit.model(), submit.state()));
         }
      }
   }
}