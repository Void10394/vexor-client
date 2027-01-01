package com.vexor.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;

/** Schreibt fertige Eckpunkte im Format ENTITY direkt in den Puffer (Adresse von {@link OutlineCopies.Buffer#vexor$entity}). */
public final class FastVertices {
   /** Je Flaeche: Normale (3), dann viermal Position und Textur (5). */
   public static final int PER_QUAD = 23;
   /** Nur der Render-Thread schreibt Figuren. */
   private static final ThreadLocal<Vector3f> SCRATCH = ThreadLocal.withInitial(Vector3f::new);

   private FastVertices() {
   }

   /** Leer, wenn der Quader keine gewoehnlichen Vierecke hat; dann bleibt es beim Original. */
   public static float[] points(ModelPart.Polygon[] polygons) {
      float[] out = new float[polygons.length * PER_QUAD];
      int at = 0;

      for (ModelPart.Polygon polygon : polygons) {
         if (polygon == null || polygon.vertices().length != 4) {
            return new float[0];
         }

         out[at++] = polygon.normal().x();
         out[at++] = polygon.normal().y();
         out[at++] = polygon.normal().z();

         for (ModelPart.Vertex vertex : polygon.vertices()) {
            out[at++] = vertex.worldX();
            out[at++] = vertex.worldY();
            out[at++] = vertex.worldZ();
            out[at++] = vertex.u();
            out[at++] = vertex.v();
         }
      }

      return out;
   }

   public static void cube(long to, float[] points, PoseStack.Pose pose, int light, int overlay, int color) {
      Matrix4f m = pose.pose();
      float m00 = m.m00(), m01 = m.m01(), m02 = m.m02();
      float m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
      float m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
      float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
      int abgr = ARGB.toABGR(color);
      Vector3f scratch = SCRATCH.get();

      for (int at = 0; at < points.length;) {
         Vector3f n = pose.transformNormal(points[at], points[at + 1], points[at + 2], scratch);
         int normal = normal(n.x, n.y, n.z);
         at += 3;

         for (int i = 0; i < 4; i++) {
            float x = points[at];
            float y = points[at + 1];
            float z = points[at + 2];
            MemoryUtil.memPutFloat(to, m00 * x + m10 * y + m20 * z + m30);
            MemoryUtil.memPutFloat(to + 4L, m01 * x + m11 * y + m21 * z + m31);
            MemoryUtil.memPutFloat(to + 8L, m02 * x + m12 * y + m22 * z + m32);
            MemoryUtil.memPutInt(to + 12L, abgr);
            MemoryUtil.memPutFloat(to + 16L, points[at + 3]);
            MemoryUtil.memPutFloat(to + 20L, points[at + 4]);
            MemoryUtil.memPutInt(to + 24L, overlay);
            MemoryUtil.memPutInt(to + 28L, light);
            MemoryUtil.memPutInt(to + 32L, normal);
            to += OutlineCopies.Buffer.ENTITY_BYTES;
            at += 5;
         }
      }
   }

   public static void quad(long to, PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
      Matrix4f m = pose.pose();
      Vector3fc direction = quad.direction().getUnitVec3f();
      Vector3f n = pose.transformNormal(direction.x(), direction.y(), direction.z(), SCRATCH.get());
      int normal = normal(n.x, n.y, n.z);
      int emission = quad.materialInfo().lightEmission();
      int overlay = instance.overlayCoords();

      for (int i = 0; i < 4; i++) {
         Vector3fc p = quad.position(i);
         float x = p.x();
         float y = p.y();
         float z = p.z();
         long uv = quad.packedUV(i);
         MemoryUtil.memPutFloat(to, m.m00() * x + m.m10() * y + m.m20() * z + m.m30());
         MemoryUtil.memPutFloat(to + 4L, m.m01() * x + m.m11() * y + m.m21() * z + m.m31());
         MemoryUtil.memPutFloat(to + 8L, m.m02() * x + m.m12() * y + m.m22() * z + m.m32());
         MemoryUtil.memPutInt(to + 12L, ARGB.toABGR(instance.getColor(i)));
         MemoryUtil.memPutFloat(to + 16L, UVPair.unpackU(uv));
         MemoryUtil.memPutFloat(to + 20L, UVPair.unpackV(uv));
         MemoryUtil.memPutInt(to + 24L, overlay);
         MemoryUtil.memPutInt(to + 28L, instance.getLightCoordsWithEmission(i, emission));
         MemoryUtil.memPutInt(to + 32L, normal);
         to += OutlineCopies.Buffer.ENTITY_BYTES;
      }
   }

   private static int normal(float x, float y, float z) {
      return axis(x) | axis(y) << 8 | axis(z) << 16;
   }

   /** Eine Achse in einem Byte, gerundet wie in BufferBuilder. */
   private static int axis(float v) {
      return (int)(Math.max(-1.0F, Math.min(1.0F, v)) * 127.0F) & 0xFF;
   }
}