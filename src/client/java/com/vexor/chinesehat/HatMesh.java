package com.vexor.chinesehat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vexor.compat.OutlineCopies;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import org.lwjgl.system.MemoryUtil;

/**
 * Eine Detailstufe des Strohhuts. Punkte und Flaechen werden einmal berechnet; pro Hut werden nur die Punkte gedreht und
 * die Flaechen in der richtigen Reihenfolge (hinten zuerst) geschrieben. Ein Sortieren aller Flaechen ist dadurch nicht noetig.
 */
final class HatMesh {
   /** Head space in blocks: y grows downward. The top of the head is at y = -0.5. */
   private static final float BRIM_Y = -0.5F;
   private static final float CROWN_R = 0.40F;
   /** Low, flat crown: style 2 (flat hat with tassel). */
   private static final float CROWN_H = 0.10F;
   static final float BRIM_R = 0.72F;
   private static final float GOLD_RIM = 0.05F;
   private static final float BRIM_GAP = 0.012F;
   private static final float KNOB_R = 0.02F;
   private static final float KNOB_H = 0.03F;
   /** Gold tassel hanging from the front edge of the brim. */
   private static final float TASSEL_LEN = 0.20F;
   private static final float TASSEL_INSET = 0.10F;
   private static final int GOLD = 0xB8E0B040;
   /** Alpha of the straw and the gold trim, so the head shows through the hat. */
   private static final int ALPHA_RED = 0x8C;
   /** How many times the weave texture repeats around the crown and across the brim. */
   private static final float U_REPEAT = 4.0F;
   private static final float V_REPEAT = 3.0F;
   private static final float SHADE_BASE = 0.72F;
   private static final float SHADE_TIP = 1.12F;
   private static final float SHADE_BRIM_UNDER = 0.55F;
   private static final float SHADE_GOLD = -1.0F;
   /** Segmentzahl der feinsten Stufe; das Flechtmuster der Krempe laeuft pro solchem Segment einmal durch. */
   private static final int FINEST = 36;

   /** Punkte: Position und Normale. */
   private final float[] points;
   private final int pointCount;
   /** Je Ecke: Punkt, Texturkoordinaten, Helligkeit (negativ = Gold) und die daraus berechnete Farbe. */
   private final int[] corner;
   private final float[] uv;
   private final float[] shade;
   private final int[] argb;
   /** Ebene der Flaeche (Normale und Abstand), nur fuer Krone und Knauf. */
   private final float[] plane;
   private final int tasselEnd;
   private final int underEnd;
   private final int topEnd;
   private final int crownEnd;
   private final int knobEnd;
   private final float[] world;
   private int[] tinted;
   /** Fuer das direkte Schreiben: Farbe und Texturkoordinaten je Ecke, wie sie im Puffer stehen, und die Normale je Punkt. */
   private final int[] abgr;
   private final long[] uvBits;
   private final int[] normal;
   /** Schreibstelle im Puffer; 0, wenn der Puffer nur einzelne Eckpunkte annimmt. */
   private long at;

   HatMesh(int segments, int rings, int knobSides) {
      Builder b = new Builder();

      // Quaste an der Vorderkante, immer gleich breit
      double first = 0.0;
      double second = Math.PI * 2.0 / FINEST;
      float rT = BRIM_R - TASSEL_INSET;
      float yUnder = BRIM_Y + BRIM_GAP;
      float yTop = BRIM_Y - BRIM_GAP;
      b.quad(
         b.ring(first, rT, yUnder, 0, 1, 0), b.ring(second, rT, yUnder, 0, 1, 0), b.ring(second, rT, yUnder + TASSEL_LEN, 0, 1, 0),
         b.ring(first, rT, yUnder + TASSEL_LEN, 0, 1, 0), 0, 0, 1, 0, 1, 1, 0, 1, SHADE_GOLD, SHADE_GOLD, SHADE_GOLD, SHADE_GOLD
      );
      this.tasselEnd = b.quads;

      float rInner = BRIM_R - GOLD_RIM;
      float vStep = (float)FINEST / segments;
      float uStep = U_REPEAT / FINEST;

      for (int i = 0; i < segments; i++) {
         double a0 = angle(i, segments);
         double a1 = angle(i + 1, segments);
         float u0 = U_REPEAT * i / segments;
         float v0 = i * vStep % 1.0F;
         b.quad(
            b.ring(a1, CROWN_R, yUnder, 0, 1, 0), b.ring(a1, BRIM_R, yUnder, 0, 1, 0), b.ring(a0, BRIM_R, yUnder, 0, 1, 0), b.ring(a0, CROWN_R, yUnder, 0, 1, 0),
            u0, v0, u0 + uStep, v0, u0 + uStep, v0 + vStep, u0, v0 + vStep, SHADE_BRIM_UNDER, SHADE_BRIM_UNDER, SHADE_BRIM_UNDER, SHADE_BRIM_UNDER
         );
      }

      this.underEnd = b.quads;

      for (int i = 0; i < segments; i++) {
         double a0 = angle(i, segments);
         double a1 = angle(i + 1, segments);
         float u0 = U_REPEAT * i / segments;
         float v0 = i * vStep % 1.0F;
         int in0 = b.ring(a0, rInner, yTop, 0, -1, 0);
         int in1 = b.ring(a1, rInner, yTop, 0, -1, 0);
         b.quad(
            b.ring(a0, CROWN_R, yTop, 0, -1, 0), in0, in1, b.ring(a1, CROWN_R, yTop, 0, -1, 0),
            u0, v0, u0 + uStep, v0, u0 + uStep, v0 + vStep, u0, v0 + vStep, 1.08F, 1.0F, 1.0F, 1.08F
         );
         b.quad(
            in0, b.ring(a0, BRIM_R, yTop, 0, -1, 0), b.ring(a1, BRIM_R, yTop, 0, -1, 0), in1,
            0, 0, 1, 0, 1, 1, 0, 1, SHADE_GOLD, SHADE_GOLD, SHADE_GOLD, SHADE_GOLD
         );
      }

      this.topEnd = b.quads;

      // Krone: vom Rand (u = 0) bis zur Spitze (u = 1)
      for (int i = 0; i < segments; i++) {
         double a0 = angle(i, segments);
         double a1 = angle(i + 1, segments);
         float uA = U_REPEAT * i / segments;
         float uB = U_REPEAT * (i + 1) / segments;

         for (int j = 0; j < rings; j++) {
            float r0 = (float)j / rings;
            float r1 = (float)(j + 1) / rings;
            float s0 = SHADE_BASE + (SHADE_TIP - SHADE_BASE) * r0;
            float s1 = SHADE_BASE + (SHADE_TIP - SHADE_BASE) * r1;
            b.quad(
               b.crown(a0, r0), b.crown(a1, r0), b.crown(a1, r1), b.crown(a0, r1),
               uA, V_REPEAT * r0, uB, V_REPEAT * r0, uB, V_REPEAT * r1, uA, V_REPEAT * r1, s0, s0, s1, s1
            );
            crownPlane(b, (a0 + a1) / 2.0, (r0 + r1) / 2.0F);
         }
      }

      this.crownEnd = b.quads;
      float tipY = BRIM_Y - CROWN_H;

      for (int i = 0; i < knobSides; i++) {
         double a0 = angle(i, knobSides);
         double a1 = angle(i + 1, knobSides);
         float c0 = (float)Math.cos(a0);
         float s0 = (float)Math.sin(a0);
         float c1 = (float)Math.cos(a1);
         float s1 = (float)Math.sin(a1);
         b.quad(
            b.point(c0 * KNOB_R, tipY - KNOB_H, s0 * KNOB_R, c0, 0, s0), b.point(c0 * KNOB_R, tipY, s0 * KNOB_R, c0, 0, s0),
            b.point(c1 * KNOB_R, tipY, s1 * KNOB_R, c1, 0, s1), b.point(c1 * KNOB_R, tipY - KNOB_H, s1 * KNOB_R, c1, 0, s1),
            0, 0, 1, 0, 1, 1, 0, 1, SHADE_GOLD, SHADE_GOLD, SHADE_GOLD, SHADE_GOLD
         );
         double mid = (a0 + a1) / 2.0;
         b.plane(b.quads - 1, (float)Math.cos(mid), 0.0F, (float)Math.sin(mid), KNOB_R);
      }

      this.knobEnd = b.quads;
      this.points = java.util.Arrays.copyOf(b.points, b.pointCount * 6);
      this.pointCount = b.pointCount;
      this.corner = java.util.Arrays.copyOf(b.corner, b.quads * 4);
      this.uv = java.util.Arrays.copyOf(b.uv, b.quads * 8);
      this.shade = java.util.Arrays.copyOf(b.shade, b.quads * 4);
      this.plane = java.util.Arrays.copyOf(b.plane, b.quads * 4);
      this.argb = new int[this.corner.length];
      this.world = new float[b.pointCount * 6];
      this.abgr = new int[this.corner.length];
      this.uvBits = new long[this.corner.length];
      this.normal = new int[b.pointCount];
      for (int i = 0; i < this.uvBits.length; i++) {
         this.uvBits[i] = Float.floatToRawIntBits(this.uv[i * 2]) & 0xFFFFFFFFL | (long)Float.floatToRawIntBits(this.uv[i * 2 + 1]) << 32;
      }
   }

   private static double angle(int i, int segments) {
      return Math.PI * 2.0 * (i % segments) / segments + (i == segments ? Math.PI * 2.0 : 0.0);
   }

   private static void crownPlane(Builder b, double angle, float u) {
      float[] n = crownNormal(angle, u);
      double t = u * Math.PI / 2.0;
      float r = (float)(CROWN_R * Math.cos(t));
      float x = (float)Math.cos(angle) * r;
      float y = (float)(BRIM_Y - CROWN_H * Math.sin(t));
      float z = (float)Math.sin(angle) * r;
      b.plane(b.quads - 1, n[0], n[1], n[2], n[0] * x + n[1] * y + n[2] * z);
   }

   /** Smooth outward normal from the profile's slope; points up (negative y in head space). */
   private static float[] crownNormal(double angle, float u) {
      double t = u * Math.PI / 2.0;
      double ny = -CROWN_R * Math.sin(t);
      double nr = CROWN_H * Math.cos(t);
      double len = Math.sqrt(nr * nr + ny * ny);
      return new float[]{(float)(Math.cos(angle) * nr / len), (float)(ny / len), (float)(Math.sin(angle) * nr / len)};
   }

   int quads() {
      return this.knobEnd;
   }

   /** Rechnet die Strohfarbe in die Ecken ein; nur noetig, wenn sie sich geaendert hat. */
   private void tint(int[] rgb) {
      if (this.tinted != null && this.tinted[0] == rgb[0] && this.tinted[1] == rgb[1] && this.tinted[2] == rgb[2]) {
         return;
      }

      this.tinted = rgb.clone();
      for (int i = 0; i < this.argb.length; i++) {
         float s = this.shade[i];
         this.argb[i] = s < 0.0F ? GOLD : ALPHA_RED << 24 | clamp(rgb[0] * s) << 16 | clamp(rgb[1] * s) << 8 | clamp(rgb[2] * s);
         this.abgr[i] = ARGB.toABGR(this.argb[i]);
      }
   }

   private static int clamp(float v) {
      return Math.min(255, Math.max(0, Math.round(v)));
   }

   /**
    * Schreibt einen Hut. {@code m} enthaelt ab {@code o} die 12 Werte der Lage (spaltenweise) und die 9 Werte der Normalen,
    * {@code ex, ey, ez} den Blickpunkt im selben Raum wie die Lage.
    */
   void draw(VertexConsumer out, float[] m, int o, int light, float ex, float ey, float ez, int[] rgb) {
      this.tint(rgb);
      this.at = out instanceof OutlineCopies.Buffer buffer ? buffer.vexor$entity(this.corner.length) : 0L;
      float m00 = m[o], m01 = m[o + 1], m02 = m[o + 2];
      float m10 = m[o + 3], m11 = m[o + 4], m12 = m[o + 5];
      float m20 = m[o + 6], m21 = m[o + 7], m22 = m[o + 8];
      float m30 = m[o + 9], m31 = m[o + 10], m32 = m[o + 11];
      float n00 = m[o + 12], n01 = m[o + 13], n02 = m[o + 14];
      float n10 = m[o + 15], n11 = m[o + 16], n12 = m[o + 17];
      float n20 = m[o + 18], n21 = m[o + 19], n22 = m[o + 20];
      float[] p = this.points;
      float[] w = this.world;

      for (int i = 0, end = this.pointCount * 6; i < end; i += 6) {
         float x = p[i], y = p[i + 1], z = p[i + 2];
         w[i] = m00 * x + m10 * y + m20 * z + m30;
         w[i + 1] = m01 * x + m11 * y + m21 * z + m31;
         w[i + 2] = m02 * x + m12 * y + m22 * z + m32;
         x = p[i + 3];
         y = p[i + 4];
         z = p[i + 5];
         w[i + 3] = n00 * x + n10 * y + n20 * z;
         w[i + 4] = n01 * x + n11 * y + n21 * z;
         w[i + 5] = n02 * x + n12 * y + n22 * z;
      }

      if (this.at != 0L) {
         for (int i = 0; i < this.pointCount; i++) {
            this.normal[i] = pack(w[i * 6 + 3]) | pack(w[i * 6 + 4]) << 8 | pack(w[i * 6 + 5]) << 16;
         }
      }

      // Blickpunkt in den Raum des Huts holen; die Spalten der Lage stehen senkrecht aufeinander
      float dx = ex - m30;
      float dy = ey - m31;
      float dz = ez - m32;
      float lx = (dx * m00 + dy * m01 + dz * m02) / (m00 * m00 + m01 * m01 + m02 * m02);
      float ly = (dx * m10 + dy * m11 + dz * m12) / (m10 * m10 + m11 * m11 + m12 * m12);
      float lz = (dx * m20 + dy * m21 + dz * m22) / (m20 * m20 + m21 * m21 + m22 * m22);

      if (ly < BRIM_Y) {
         // von oben: Quaste, Unterseite, Oberseite, Krone, Knauf
         this.quads(out, light, 0, this.topEnd);
         this.facing(out, light, this.topEnd, this.crownEnd, lx, ly, lz, false);
         this.facing(out, light, this.topEnd, this.crownEnd, lx, ly, lz, true);
         this.facing(out, light, this.crownEnd, this.knobEnd, lx, ly, lz, false);
         this.facing(out, light, this.crownEnd, this.knobEnd, lx, ly, lz, true);
      } else {
         // von unten genau umgekehrt
         this.facing(out, light, this.crownEnd, this.knobEnd, lx, ly, lz, false);
         this.facing(out, light, this.crownEnd, this.knobEnd, lx, ly, lz, true);
         this.facing(out, light, this.topEnd, this.crownEnd, lx, ly, lz, false);
         this.facing(out, light, this.topEnd, this.crownEnd, lx, ly, lz, true);
         this.quads(out, light, this.underEnd, this.topEnd);
         this.quads(out, light, this.tasselEnd, this.underEnd);
         this.quads(out, light, 0, this.tasselEnd);
      }
   }

   private void facing(VertexConsumer out, int light, int from, int to, float x, float y, float z, boolean front) {
      float[] f = this.plane;
      for (int q = from; q < to; q++) {
         int i = q * 4;
         if (f[i] * x + f[i + 1] * y + f[i + 2] * z > f[i + 3] == front) {
            this.quads(out, light, q, q + 1);
         }
      }
   }

   /** Eine Achse der Normalen in einem Byte, wie BufferBuilder. */
   private static int pack(float axis) {
      return (int)(Math.max(-1.0F, Math.min(1.0F, axis)) * 127.0F) & 0xFF;
   }

   private void quads(VertexConsumer out, int light, int from, int to) {
      float[] w = this.world;
      if (this.at != 0L) {
         long at = this.at;
         for (int c = from * 4, end = to * 4; c < end; c++) {
            int i = this.corner[c];
            MemoryUtil.memPutFloat(at, w[i]);
            MemoryUtil.memPutFloat(at + 4L, w[i + 1]);
            MemoryUtil.memPutFloat(at + 8L, w[i + 2]);
            MemoryUtil.memPutInt(at + 12L, this.abgr[c]);
            MemoryUtil.memPutLong(at + 16L, this.uvBits[c]);
            MemoryUtil.memPutInt(at + 24L, OverlayTexture.NO_OVERLAY);
            MemoryUtil.memPutInt(at + 28L, light);
            MemoryUtil.memPutInt(at + 32L, this.normal[i / 6]);
            at += OutlineCopies.Buffer.ENTITY_BYTES;
         }

         this.at = at;
         return;
      }

      for (int c = from * 4, end = to * 4; c < end; c++) {
         int i = this.corner[c];
         out.addVertex(
            w[i], w[i + 1], w[i + 2], this.argb[c], this.uv[c * 2], this.uv[c * 2 + 1], OverlayTexture.NO_OVERLAY, light, w[i + 3], w[i + 4], w[i + 5]
         );
      }
   }

   /** Sammelt Punkte (gleiche werden geteilt) und Flaechen. */
   private static final class Builder {
      private float[] points = new float[6 * 64];
      private int pointCount;
      private int[] corner = new int[4 * 64];
      private float[] uv = new float[8 * 64];
      private float[] shade = new float[4 * 64];
      private float[] plane = new float[4 * 64];
      private int quads;
      private final java.util.Map<java.util.List<Float>, Integer> known = new java.util.HashMap<>();

      private int ring(double angle, float radius, float y, float nx, float ny, float nz) {
         return this.point((float)Math.cos(angle) * radius, y, (float)Math.sin(angle) * radius, nx, ny, nz);
      }

      private int crown(double angle, float u) {
         double t = u * Math.PI / 2.0;
         float r = (float)(CROWN_R * Math.cos(t));
         float[] n = crownNormal(angle, u);
         return this.point((float)Math.cos(angle) * r, (float)(BRIM_Y - CROWN_H * Math.sin(t)), (float)Math.sin(angle) * r, n[0], n[1], n[2]);
      }

      private int point(float x, float y, float z, float nx, float ny, float nz) {
         return this.known.computeIfAbsent(java.util.List.of(x, y, z, nx, ny, nz), key -> {
            int at = this.pointCount++ * 6;
            if (at + 6 > this.points.length) {
               this.points = java.util.Arrays.copyOf(this.points, this.points.length * 2);
            }

            for (int i = 0; i < 6; i++) {
               this.points[at + i] = key.get(i);
            }

            return at;
         });
      }

      private void quad(
         int a, int b, int c, int d, float ua, float va, float ub, float vb, float uc, float vc, float ud, float vd, float sa, float sb, float sc, float sd
      ) {
         int q = this.quads++;
         if (q * 4 + 4 > this.corner.length) {
            this.corner = java.util.Arrays.copyOf(this.corner, this.corner.length * 2);
            this.uv = java.util.Arrays.copyOf(this.uv, this.uv.length * 2);
            this.shade = java.util.Arrays.copyOf(this.shade, this.shade.length * 2);
            this.plane = java.util.Arrays.copyOf(this.plane, this.plane.length * 2);
         }

         int i = q * 4;
         this.corner[i] = a;
         this.corner[i + 1] = b;
         this.corner[i + 2] = c;
         this.corner[i + 3] = d;
         float[] t = {ua, va, ub, vb, uc, vc, ud, vd};
         System.arraycopy(t, 0, this.uv, q * 8, 8);
         this.shade[i] = sa;
         this.shade[i + 1] = sb;
         this.shade[i + 2] = sc;
         this.shade[i + 3] = sd;
      }

      private void plane(int quad, float nx, float ny, float nz, float distance) {
         int i = quad * 4;
         this.plane[i] = nx;
         this.plane[i + 1] = ny;
         this.plane[i + 2] = nz;
         this.plane[i + 3] = distance;
      }
   }
}
