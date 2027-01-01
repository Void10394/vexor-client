package net.vexor.client.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Sammelt die farbigen Quads der 3D-Module eines Bildes und gibt sie gesammelt an Vanilla. */
@Environment(EnvType.CLIENT)
public final class WorldQuads {
   private static final int MAX_QUADS = 64000;
   private static final int MIN_ALPHA = 3;
   private static final int[] TWICE = new int[256];
   private static final WorldQuads TESTED = new WorldQuads();
   private static final WorldQuads TOP = new WorldQuads();
   private static double originX;
   private static double originY;
   private static double originZ;
   private WorldQuads.Batch filling = new WorldQuads.Batch();
   private WorldQuads.Batch drawing = new WorldQuads.Batch();

   static {
      for (int a = 0; a < 256; a++) {
         float gap = 1.0F - a / 255.0F;
         TWICE[a] = Math.round((1.0F - gap * gap) * 255.0F) << 24;
      }
   }

   private WorldQuads() {
   }

   public static WorldQuads layer(boolean onTop) {
      return onTop ? TOP : TESTED;
   }

   public static void beginFrame(Vec3 camera) {
      originX = camera.x;
      originY = camera.y;
      originZ = camera.z;
      TESTED.filling.count = 0;
      TOP.filling.count = 0;
   }

   /** Uebergibt alles seit beginFrame an Vanilla. Gezeichnet wird noch im selben Weltbild, bis dahin bleibt der Puffer unberuehrt. */
   public static void submit(SubmitNodeCollector collector, PoseStack poseStack) {
      TESTED.hand(collector, poseStack);
      TOP.hand(collector, poseStack);
   }

   private void hand(SubmitNodeCollector collector, PoseStack poseStack) {
      if (this.filling.count > 0) {
         WorldQuads.Batch ready = this.filling;
         this.filling = this.drawing;
         this.drawing = ready;
         this.filling.count = 0;
         collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), ready);
      }
   }

   public boolean quad(
      double ax, double ay, double az, double bx, double by, double bz, double cx, double cy, double cz, double dx, double dy, double dz, int argb
   ) {
      WorldQuads.Batch batch = this.filling;
      if (argb >>> 24 >= MIN_ALPHA && batch.reserve(1)) {
         int p = batch.count * 12;
         float[] out = batch.corners;
         out[p] = (float)(ax - originX);
         out[p + 1] = (float)(ay - originY);
         out[p + 2] = (float)(az - originZ);
         out[p + 3] = (float)(bx - originX);
         out[p + 4] = (float)(by - originY);
         out[p + 5] = (float)(bz - originZ);
         out[p + 6] = (float)(cx - originX);
         out[p + 7] = (float)(cy - originY);
         out[p + 8] = (float)(cz - originZ);
         out[p + 9] = (float)(dx - originX);
         out[p + 10] = (float)(dy - originY);
         out[p + 11] = (float)(dz - originZ);
         batch.colors[batch.count++] = argb;
         return true;
      } else {
         return false;
      }
   }

   public void quads(double[] positions, int[] argb, int count) {
      WorldQuads.Batch batch = this.filling;
      int room = Math.min(count, MAX_QUADS - batch.count);
      if (room > 0 && batch.reserve(room)) {
         float[] out = batch.corners;
         int w = batch.count * 12;
         int kept = 0;

         for (int i = 0; i < room; i++) {
            int color = argb[i];
            if (color >>> 24 >= MIN_ALPHA) {
               int r = i * 12;

               for (int k = 0; k < 12; k += 3) {
                  out[w + k] = (float)(positions[r + k] - originX);
                  out[w + k + 1] = (float)(positions[r + k + 1] - originY);
                  out[w + k + 2] = (float)(positions[r + k + 2] - originZ);
               }

               batch.colors[batch.count + kept] = color;
               kept++;
               w += 12;
            }
         }

         batch.count += kept;
      }
   }

   /** Rest der alten Schnittstelle: gezeichnet wird ueber submit(). */
   public static void render(Matrix4f viewRotation, Matrix4f projection) {
   }

   private static final class Batch implements SubmitNodeCollector.CustomGeometryRenderer {
      private float[] corners = new float[3072];
      private int[] colors = new int[256];
      private int count;

      private boolean reserve(int more) {
         int needed = this.count + more;
         if (needed <= this.colors.length) {
            return true;
         }

         if (needed > MAX_QUADS) {
            return false;
         }

         int grown = Math.min(MAX_QUADS, Math.max(this.colors.length * 2, needed));
         this.colors = Arrays.copyOf(this.colors, grown);
         this.corners = Arrays.copyOf(this.corners, grown * 12);
         return true;
      }

      /**
       * Der RenderType zeichnet beide Seiten. Frueher kam jedes Quad deshalb zweimal uebereinander, einmal je Richtung.
       * Einmal mit der Deckkraft 1-(1-a)² ergibt dasselbe Bild mit halb so vielen Eckpunkten und Pixeln.
       */
      @Override
      public void render(PoseStack.Pose pose, VertexConsumer out) {
         float[] c = this.corners;

         for (int q = 0; q < this.count; q++) {
            int argb = this.colors[q];
            argb = TWICE[argb >>> 24] | argb & 0xFFFFFF;
            int p = q * 12;
            out.addVertex(pose, c[p], c[p + 1], c[p + 2]).setColor(argb);
            out.addVertex(pose, c[p + 3], c[p + 4], c[p + 5]).setColor(argb);
            out.addVertex(pose, c[p + 6], c[p + 7], c[p + 8]).setColor(argb);
            out.addVertex(pose, c[p + 9], c[p + 10], c[p + 11]).setColor(argb);
         }
      }
   }
}
