package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.compat.FastVertices;
import com.vexor.compat.OutlineCopies;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gegenstaende: vier Eckpunkte in einem Zug statt einzeln, wie {@link MixinFastCube}. */
@Environment(EnvType.CLIENT)
@Mixin(ItemFeatureRenderer.class)
public abstract class MixinFastItemQuads {
   @WrapOperation(
      method = "prepareMainSubmit",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;putBakedQuad(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lnet/minecraft/client/resources/model/geometry/BakedQuad;Lcom/mojang/blaze3d/vertex/QuadInstance;)V"
      )
   )
   private void vexor$fast(VertexConsumer out, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance, Operation<Void> original) {
      if (out instanceof OutlineCopies.Buffer buffer) {
         long to = buffer.vexor$entity(4);
         if (to != 0L) {
            FastVertices.quad(to, pose, quad, instance);
            return;
         }
      }

      original.call(out, pose, quad, instance);
   }
}