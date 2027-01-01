package com.example.client.mixin;

import com.vexor.compat.OutlineCopies;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gegenstaende in der Hand und am Boden: wie {@link MixinModelFeatureOutline}. */
@Environment(EnvType.CLIENT)
@Mixin(ItemFeatureRenderer.class)
public abstract class MixinItemFeatureOutline extends RenderTypeFeatureRenderer<ItemFeatureRenderer.Submit> {
   @Unique
   private int vexor$before;

   @Inject(method = "prepareMainSubmit", at = @At("TAIL"))
   private void vexor$rememberItem(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
      List<BakedQuad> quads = submit.quads();
      if (OutlineCopies.active() && !quads.isEmpty()) {
         BakedQuad.MaterialInfo material = quads.getLast().materialInfo();
         ItemStackRenderState.FoilType foil = submit.foilType();
         RenderType type = foil == ItemStackRenderState.FoilType.NONE
            ? material.itemRenderType()
            : foil == ItemStackRenderState.FoilType.STANDARD ? material.itemGlintRenderType() : material.itemGlintSpecialRenderType();
         // Wechselt der Typ mitten im Gegenstand, faengt ein neuer Puffer an; der hat dann zu wenige Eckpunkte und liefert null.
         if (type.canConsolidateConsecutiveGeometry() && this.getVertexBuilder(type) instanceof OutlineCopies.Buffer buffer) {
            ((OutlineCopies.Source)(Object)submit.pose()).vexor$range(buffer.vexor$last(quads.size() * 4, quads, null));
         }
      }
   }

   @Inject(method = "prepareOutlineSubmit", at = @At("HEAD"), cancellable = true)
   private void vexor$outlineFromItem(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
      OutlineCopies.outlineSeen();
      this.vexor$before = -1;
      List<BakedQuad> quads = submit.quads();
      OutlineCopies.Range range = ((OutlineCopies.Source)(Object)submit.pose()).vexor$range();
      if (range != null && range.shape() == quads && range.count() == quads.size() * 4) {
         RenderType type = quads.getFirst().materialInfo().itemRenderType().outline().orElse(null);
         if (type != null && this.getVertexBuilder(type) instanceof OutlineCopies.Buffer buffer) {
            if (OutlineCopies.CHECK) {
               this.vexor$before = buffer.vexor$count();
               return;
            }

            if (buffer.vexor$copy(range, submit.outlineColor())) {
               OutlineCopies.copied++;
               ci.cancel();
               return;
            }
         }
      }

      OutlineCopies.computed++;
   }

   @Inject(method = "prepareOutlineSubmit", at = @At("TAIL"))
   private void vexor$checkItem(ItemFeatureRenderer.Submit submit, CallbackInfo ci) {
      if (OutlineCopies.CHECK && this.vexor$before >= 0) {
         RenderType type = submit.quads().getFirst().materialInfo().itemRenderType().outline().orElse(null);
         if (this.getVertexBuilder(type) instanceof OutlineCopies.Buffer buffer) {
            OutlineCopies.compare(((OutlineCopies.Source)(Object)submit.pose()).vexor$range(), buffer, buffer.vexor$count() - this.vexor$before, "Gegenstand");
         }
      }
   }
}