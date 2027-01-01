package net.vexor.client.util;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.compat.World3D;
import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Flaechen und Linien eines Moduls fuer dieses Weltbild. Sieht aus wie Gizmos.rect und Gizmos.line, legt aber nicht fuer jedes
 * Stueck mehrere Objekte an, und eine Linie kann von einer Farbe in die andere laufen.
 */
@Environment(EnvType.CLIENT)
public final class WorldSketch {
   private static final float NEAR = -0.05F;
   private final WorldSketch.Quads quads = new WorldSketch.Quads();
   private final WorldSketch.Lines soft = new WorldSketch.Lines();
   private final WorldSketch.Lines solid = new WorldSketch.Lines();
   private double originX;
   private double originY;
   private double originZ;

   public void begin() {
      Vec3 camera = World3D.origin();
      this.originX = camera.x;
      this.originY = camera.y;
      this.originZ = camera.z;
      this.quads.count = 0;
      this.soft.count = 0;
      this.solid.count = 0;
   }

   public void quad(
      double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz, double dx, double dy, double dz, int argb
   ) {
      if (argb >>> 24 != 0) {
         int p = this.quads.reserve();
         float[] out = this.quads.at;
         this.put(out, p, ax, ay, az);
         this.put(out, p + 3, bx, by, bz);
         this.put(out, p + 6, cx, cy, cz);
         this.put(out, p + 9, dx, dy, dz);
         this.quads.colors[this.quads.count++] = argb;
      }
   }

   public void line(double x0, double y0, double z0, double x1, double y1, double z1, int argb0, int argb1, float width) {
      if ((argb0 >>> 24 | argb1 >>> 24) != 0) {
         WorldSketch.Lines into = (argb0 & argb1) >>> 24 == 255 ? this.solid : this.soft;
         int p = into.reserve();
         this.put(into.at, p, x0, y0, z0);
         this.put(into.at, p + 3, x1, y1, z1);
         into.at[p + 6] = width;
         into.colors[into.count * 2] = argb0;
         into.colors[into.count * 2 + 1] = argb1;
         into.count++;
      }
   }

   private void put(float[] out, int p, double x, double y, double z) {
      out[p] = (float)(x - this.originX);
      out[p + 1] = (float)(y - this.originY);
      out[p + 2] = (float)(z - this.originZ);
   }

   /** Nur waehrend Render3DEvent. Bis zum naechsten begin darf sich nichts mehr aendern: gezeichnet wird spaeter im selben Bild. */
   public void submit() {
      if (this.quads.count > 0) {
         World3D.submit(0, RenderTypes.debugFilledBox(), this.quads);
      }

      if (this.solid.count > 0) {
         World3D.submit(0, RenderTypes.lines(), this.solid);
      }

      if (this.soft.count > 0) {
         // Nach den Flaechen, sonst liegt das Leuchten der Kanten darunter.
         World3D.submit(1, RenderTypes.linesTranslucentNoDepthWrite(), this.soft);
      }
   }

   private static final class Quads implements SubmitNodeCollector.CustomGeometryRenderer {
      private float[] at = new float[12 * 16];
      private int[] colors = new int[16];
      private int count;

      private int reserve() {
         if (this.count == this.colors.length) {
            this.colors = Arrays.copyOf(this.colors, this.count * 2);
            this.at = Arrays.copyOf(this.at, this.count * 24);
         }

         return this.count * 12;
      }

      @Override
      public void render(PoseStack.Pose pose, VertexConsumer out) {
         float[] p = this.at;

         for (int i = 0; i < this.count; i++) {
            int argb = this.colors[i];

            for (int k = i * 12, end = k + 12; k < end; k += 3) {
               out.addVertex(pose, p[k], p[k + 1], p[k + 2]).setColor(argb);
            }
         }
      }
   }

   private static final class Lines implements SubmitNodeCollector.CustomGeometryRenderer {
      private float[] at = new float[7 * 128];
      private int[] colors = new int[2 * 128];
      private int count;

      private int reserve() {
         if (this.count * 2 == this.colors.length) {
            this.colors = Arrays.copyOf(this.colors, this.count * 4);
            this.at = Arrays.copyOf(this.at, this.count * 14);
         }

         return this.count * 7;
      }

      @Override
      public void render(PoseStack.Pose pose, VertexConsumer out) {
         Matrix4f view = RenderSystem.getModelViewMatrixCopy();
         float[] p = this.at;

         for (int i = 0; i < this.count; i++) {
            int k = i * 7;
            float x0 = p[k];
            float y0 = p[k + 1];
            float z0 = p[k + 2];
            float x1 = p[k + 3];
            float y1 = p[k + 4];
            float z1 = p[k + 5];
            int from = this.colors[i * 2];
            int to = this.colors[i * 2 + 1];
            // Wie GizmoFeatureRenderer: was hinter der Kamera liegt, abschneiden, sonst laeuft die Linie quer durchs Bild.
            float depth0 = view.m02() * x0 + view.m12() * y0 + view.m22() * z0 + view.m32();
            float depth1 = view.m02() * x1 + view.m12() * y1 + view.m22() * z1 + view.m32();
            boolean behind0 = depth0 > NEAR;
            boolean behind1 = depth1 > NEAR;
            if (behind0 && behind1) {
               continue;
            }

            if (behind0 || behind1) {
               float t = Math.max(0.0F, Math.min(1.0F, (NEAR - depth0) / (depth1 - depth0)));
               float x = x0 + (x1 - x0) * t;
               float y = y0 + (y1 - y0) * t;
               float z = z0 + (z1 - z0) * t;
               int cut = ARGB.srgbLerp(t, from, to);
               if (behind0) {
                  x0 = x;
                  y0 = y;
                  z0 = z;
                  from = cut;
               } else {
                  x1 = x;
                  y1 = y;
                  z1 = z;
                  to = cut;
               }
            }

            float width = p[k + 6];
            out.addVertex(pose, x0, y0, z0).setNormal(pose, x1 - x0, y1 - y0, z1 - z0).setColor(from).setLineWidth(width);
            out.addVertex(pose, x1, y1, z1).setNormal(pose, x1 - x0, y1 - y0, z1 - z0).setColor(to).setLineWidth(width);
         }
      }
   }
}