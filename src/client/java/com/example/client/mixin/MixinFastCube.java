package com.example.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.compat.FastVertices;
import com.vexor.compat.OutlineCopies;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Koerperteile von Figuren und Ruestungen: alle Eckpunkte eines Quaders in einem Zug statt einzeln. Das Ergebnis ist dasselbe. */
@Environment(EnvType.CLIENT)
@Mixin(ModelPart.Cube.class)
public abstract class MixinFastCube {
   @Shadow
   @Final
   public ModelPart.Polygon[] polygons;
   @Unique
   private float[] vexor$points;

   @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
   private void vexor$fast(PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color, CallbackInfo ci) {
      if (builder instanceof OutlineCopies.Buffer buffer) {
         float[] points = this.vexor$points;
         if (points == null) {
            this.vexor$points = points = FastVertices.points(this.polygons);
         }

         if (points.length != 0) {
            long to = buffer.vexor$entity(points.length / FastVertices.PER_QUAD * 4);
            if (to != 0L) {
               FastVertices.cube(to, points, pose, light, overlay, color);
               ci.cancel();
            }
         }
      }
   }
}