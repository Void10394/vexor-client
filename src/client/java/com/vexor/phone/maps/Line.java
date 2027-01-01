package com.vexor.phone.maps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.phone.cam.Lens;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Zeichnet den Weg auf den Boden: blaues Band mit hellem Rand, wandernde Pfeile darauf, am Ziel eine Nadel. Bloecke davor verdecken es. */
public final class Line {
   private static final Identifier WHITE = Identifier.fromNamespaceAndPath("vexor", "textures/entity/vexor_white.png");
   private static final int BRIGHT = 0xF000F0;
   private static final int EDGE = 0xFFFFFFFF;
   private static final int CORE = 0xFF2F7BFF;
   private static final int ARROW = 0xFFFFFFFF;
   private static final int PIN = 0xFFFF4D6D;
   private static final double SIGHT = 72.0;
   private static final float WIDE = 0.33F;
   private static final float RIM = 0.07F;
   /** Umriss der Nadel von unten nach oben: Radius, Hoehe. */
   private static final float[][] SHAPE = {{0.0F, 0.0F}, {0.10F, 0.24F}, {0.27F, 0.62F}, {0.38F, 0.92F}, {0.42F, 1.14F}, {0.36F, 1.36F}, {0.21F, 1.51F}, {0.0F, 1.56F}};
   private static int color;

   private Line() {
   }

   public static void install() {
      LevelRenderEvents.COLLECT_SUBMITS.register(Line::collect);
   }

   private static void collect(LevelRenderContext context) {
      Spot goal = Route.target();
      Minecraft mc = Minecraft.getInstance();
      // Auf Fotos und in Anrufen ist nur die Welt zu sehen.
      if (goal == null || mc.player == null || mc.level == null || !goal.here() || Lens.big()) {
         return;
      }

      Vec3 eye = context.levelState().cameraRenderState.pos;
      Way way = Route.way();
      if (way != null) {
         int from = Route.at();
         context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(WHITE), (pose, out) -> band(pose, out, way, from, eye));
      }

      double gx = goal.x + 0.5;
      double gz = goal.z + 0.5;
      if (Math.hypot(gx - eye.x, gz - eye.z) < 160.0) {
         double y = way != null && way.whole ? way.y[way.count - 1] : new Ground(mc.level).surface(goal.x, goal.z);
         if (!Double.isNaN(y)) {
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entityCutout(WHITE), (pose, out) -> pin(pose, out, gx - eye.x, y - eye.y, gz - eye.z));
         }
      }
   }

   // ------------------------------------------------------------ Band

   private static void band(PoseStack.Pose pose, VertexConsumer out, Way w, int from, Vec3 eye) {
      int n = w.count;
      int last = from;
      while (last < n - 1 && w.away(last + 1, eye.x, eye.z) < SIGHT) {
         last++;
      }

      if (last - from < 2) {
         return;
      }

      for (int layer = 0; layer < 2; layer++) {
         color = layer == 0 ? EDGE : CORE;
         float half = layer == 0 ? WIDE + RIM : WIDE;
         double lift = layer == 0 ? 0.012 : 0.026;
         double[] a = side(w, from, half, from, last);
         for (int i = from; i < last; i++) {
            double[] b = side(w, i + 1, half, from, last);
            double x0 = w.x[i] - eye.x;
            double z0 = w.z[i] - eye.z;
            double x1 = w.x[i + 1] - eye.x;
            double z1 = w.z[i + 1] - eye.z;
            double y0 = w.y[i] + lift - eye.y;
            double y1 = w.y[i + 1] + lift - eye.y;
            quad(pose, out, x0 + a[0], y0, z0 + a[1], x0 - a[0], y0, z0 - a[1], x1 - b[0], y0, z1 - b[1], x1 + b[0], y0, z1 + b[1], 0.0F, 1.0F, 0.0F);
            if (Math.abs(y1 - y0) > 0.004) {
               // Eine Stufe: das Band laeuft senkrecht an ihr hoch oder herunter, eine Spur vor dem Block.
               double len = Math.max(1.0E-6, Math.hypot(x1 - x0, z1 - z0));
               double s = (y1 > y0 ? -1.0 : 1.0) * lift / len;
               double ex = (x1 - x0) * s;
               double ez = (z1 - z0) * s;
               quad(pose, out, x1 + b[0] + ex, y0, z1 + b[1] + ez, x1 - b[0] + ex, y0, z1 - b[1] + ez, x1 - b[0] + ex, y1, z1 - b[1] + ez, x1 + b[0] + ex, y1, z1 + b[1] + ez, 0.0F, 1.0F, 0.0F);
            }

            a = b;
         }
      }

      color = ARROW;
      double move = System.nanoTime() / 1.0E9 * 1.5 % 1.75;
      // Die Pfeile haengen an der Strecke bis zum Ende: so springen sie nicht, wenn man weitergeht.
      double rest = (n - 1) * Way.STEP % 1.75;
      for (double s = Math.ceil((from * Way.STEP + 1.0) / 1.75) * 1.75 + rest + move - 1.75; s < last * Way.STEP - 1.0; s += 1.75) {
         if (s > from * Way.STEP + 0.6) {
            arrow(pose, out, w, s, eye);
         }
      }
   }

   /** Halbe Breite quer zum Weg an diesem Punkt; vorne und hinten laeuft das Band spitz zu. */
   private static double[] side(Way w, int i, float half, int from, int last) {
      int a = Math.max(0, i - 2);
      int b = Math.min(w.count - 1, i + 2);
      double dx = w.x[b] - w.x[a];
      double dz = w.z[b] - w.z[a];
      double len = Math.max(1.0E-6, Math.hypot(dx, dz));
      double k = half * Math.min(1.0, Math.min((i - from + 1) / 5.0, (last - i) / (last == w.count - 1 ? 3.0 : 40.0)));
      return new double[]{-dz / len * k, dx / len * k};
   }

   private static void arrow(PoseStack.Pose pose, VertexConsumer out, Way w, double s, Vec3 eye) {
      int i = (int)(s / Way.STEP);
      int a = i - 1;
      int b = i + 2;
      if (a < 0 || b >= w.count || Math.abs(w.y[a] - w.y[b]) > 0.01 || Math.abs(w.y[i] - w.y[b]) > 0.01) {
         return;
      }

      double t = s / Way.STEP - i;
      double x = w.x[i] + (w.x[i + 1] - w.x[i]) * t - eye.x;
      double z = w.z[i] + (w.z[i + 1] - w.z[i]) * t - eye.z;
      double y = w.y[i] + 0.04 - eye.y;
      double dx = w.x[b] - w.x[a];
      double dz = w.z[b] - w.z[a];
      double len = Math.max(1.0E-6, Math.hypot(dx, dz));
      dx /= len;
      dz /= len;
      for (int e = -1; e <= 1; e += 2) {
         double qx = -dz * 0.20 * e;
         double qz = dx * 0.20 * e;
         quad(
            pose, out,
            x + dx * 0.13, y, z + dz * 0.13,
            x + qx - dx * 0.05, y, z + qz - dz * 0.05,
            x + qx - dx * 0.16, y, z + qz - dz * 0.16,
            x + dx * 0.02, y, z + dz * 0.02,
            0.0F, 1.0F, 0.0F
         );
      }
   }

   // ------------------------------------------------------------ Nadel

   private static void pin(PoseStack.Pose pose, VertexConsumer out, double x, double y, double z) {
      double t = System.nanoTime() / 1.0E9;
      double far = Math.sqrt(x * x + y * y + z * z);
      // Weit weg waechst sie mit, damit man sie noch findet.
      double k = 1.1 * Math.max(1.0, far / 26.0);
      double base = y + 0.10 + 0.09 * Math.sin(t * 2.4);
      color = PIN;
      int n = 16;
      for (int i = 0; i < n; i++) {
         double a = Math.PI * 2.0 * i / n;
         double b = Math.PI * 2.0 * (i + 1) / n;
         float nx = (float)Math.cos((a + b) * 0.5);
         float nz = (float)Math.sin((a + b) * 0.5);
         for (int j = 0; j < SHAPE.length - 1; j++) {
            double r0 = SHAPE[j][0] * k;
            double r1 = SHAPE[j + 1][0] * k;
            double y0 = base + SHAPE[j][1] * k;
            double y1 = base + SHAPE[j + 1][1] * k;
            float ny = (float)(r0 - r1) / (float)Math.max(1.0E-6, Math.hypot(r1 - r0, y1 - y0));
            float side = (float)Math.sqrt(Math.max(0.0F, 1.0F - ny * ny));
            quad(
               pose, out,
               x + Math.cos(a) * r0, y0, z + Math.sin(a) * r0,
               x + Math.cos(a) * r1, y1, z + Math.sin(a) * r1,
               x + Math.cos(b) * r1, y1, z + Math.sin(b) * r1,
               x + Math.cos(b) * r0, y0, z + Math.sin(b) * r0,
               nx * side, ny, nz * side
            );
         }
      }

      // Der weisse Punkt schaut immer zum Betrachter.
      double cy = base + 1.10 * k;
      double len = Math.max(1.0E-6, Math.hypot(x, z));
      double fx = -x / len;
      double fz = -z / len;
      double ox = x + fx * 0.44 * k;
      double oz = z + fz * 0.44 * k;
      color = EDGE;
      double r = 0.17 * k;
      for (int i = 0; i < 6; i++) {
         double a = Math.PI * (i / 6.0) - Math.PI / 2.0;
         double b = Math.PI * ((i + 1) / 6.0) - Math.PI / 2.0;
         double ca = Math.cos(a) * r;
         double cb = Math.cos(b) * r;
         double sa = Math.sin(a) * r;
         double sb = Math.sin(b) * r;
         quad(
            pose, out,
            ox - fz * ca, cy + sa, oz + fx * ca,
            ox + fz * ca, cy + sa, oz - fx * ca,
            ox + fz * cb, cy + sb, oz - fx * cb,
            ox - fz * cb, cy + sb, oz + fx * cb,
            0.0F, 1.0F, 0.0F
         );
      }
   }

   private static void quad(
      PoseStack.Pose p, VertexConsumer out,
      double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3,
      float nx, float ny, float nz
   ) {
      // Das Spiel beleuchtet Vorder- und Rueckseite verschieden: die Seite mit der Normalen muss vorne sein.
      double cx = (y2 - y0) * (z3 - z1) - (z2 - z0) * (y3 - y1);
      double cy = (z2 - z0) * (x3 - x1) - (x2 - x0) * (z3 - z1);
      double cz = (x2 - x0) * (y3 - y1) - (y2 - y0) * (x3 - x1);
      boolean front = cx * nx + cy * ny + cz * nz >= 0.0;
      point(p, out, x0, y0, z0, 0.0F, 0.0F, nx, ny, nz);
      if (front) {
         point(p, out, x1, y1, z1, 0.0F, 1.0F, nx, ny, nz);
         point(p, out, x2, y2, z2, 1.0F, 1.0F, nx, ny, nz);
         point(p, out, x3, y3, z3, 1.0F, 0.0F, nx, ny, nz);
      } else {
         point(p, out, x3, y3, z3, 1.0F, 0.0F, nx, ny, nz);
         point(p, out, x2, y2, z2, 1.0F, 1.0F, nx, ny, nz);
         point(p, out, x1, y1, z1, 0.0F, 1.0F, nx, ny, nz);
      }
   }

   private static void point(PoseStack.Pose p, VertexConsumer out, double x, double y, double z, float u, float v, float nx, float ny, float nz) {
      out.addVertex(p, (float)x, (float)y, (float)z)
         .setColor(color)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(BRIGHT)
         .setNormal(p, nx, ny, nz);
   }
}
