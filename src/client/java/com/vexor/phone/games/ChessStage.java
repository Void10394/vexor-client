package com.vexor.phone.games;

import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Sheet;
import com.vexor.phone.gfx.Tex;
import java.awt.Color;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Das Schachbrett als echter Gegenstand: ein Holzbrett auf einem Tisch, die Figuren gedrechselt. Ein Feld ist eine Einheit, die Mitte
 * des Bretts der Ursprung, die weisse Seite liegt bei +z. Die Figuren liegen fertig auf der Grafikkarte, jedes Bild stellt sie nur auf.
 */
final class ChessStage extends Table {
   private static final int LIGHT = Blocks.of("stripped_birch_log");
   private static final int DARK = Blocks.of("stripped_dark_oak_log");
   private static final int FRAME = Blocks.of("dark_oak_planks");
   private static final int TABLE = Blocks.of("spruce_planks");
   private static final int LAMP = Blocks.of("shroomlight");
   static final int IVORY = 0xFFFFEBCB;
   static final int EBONY = 0xFF3A2C26;
   private static final World ROOM = World.mood(0xFF1C1512, 0xFF140F0D, 0xFF0D0A09, 1.12F, 1.00F, 0.84F, 0.42F, 0.38F, 0.37F);
   /** So hoch steht jede Figur, fuer das Antippen. */
   private static final float[] TALL = {0.0F, 0.78F, 0.98F, 1.06F, 0.84F, 1.24F, 1.42F};
   private static final int TURNS = 26;

   private static final float[][] FOOT = {
      {0.085F, 0.34F}, {0.11F, 0.26F}, {0.17F, 0.205F}, {0.215F, 0.19F}, {0.215F, 0.19F}, {0.255F, 0.175F}, {0.275F, 0.145F}, {0.275F, 0.11F}, {0.275F, 0.11F},
      {0.30F, 0.105F}, {0.33F, 0.085F}, {0.335F, 0.05F}, {0.335F, 0.0F}
   };
   private static final float[][] PAWN = {
      {0.0F, 0.76F}, {0.06F, 0.748F}, {0.11F, 0.715F}, {0.14F, 0.665F}, {0.145F, 0.61F}, {0.125F, 0.555F}, {0.085F, 0.515F}, {0.085F, 0.515F},
      {0.165F, 0.50F}, {0.175F, 0.485F}, {0.165F, 0.465F}, {0.165F, 0.465F}, {0.08F, 0.445F}, {0.075F, 0.40F}
   };
   private static final float[][] ROOK = {
      {0.0F, 0.72F}, {0.145F, 0.72F}, {0.145F, 0.72F}, {0.215F, 0.73F}, {0.215F, 0.73F}, {0.215F, 0.66F}, {0.215F, 0.66F}, {0.16F, 0.62F}, {0.135F, 0.58F},
      {0.135F, 0.58F}, {0.165F, 0.565F}, {0.165F, 0.545F}, {0.165F, 0.545F}, {0.125F, 0.53F}, {0.12F, 0.42F}
   };
   private static final float[][] BISHOP = {
      {0.0F, 1.05F}, {0.028F, 1.042F}, {0.042F, 1.015F}, {0.03F, 0.985F}, {0.03F, 0.985F}, {0.075F, 0.945F}, {0.12F, 0.88F}, {0.142F, 0.80F}, {0.13F, 0.73F},
      {0.09F, 0.675F}, {0.09F, 0.675F}, {0.155F, 0.66F}, {0.165F, 0.645F}, {0.155F, 0.625F}, {0.155F, 0.625F}, {0.10F, 0.61F}, {0.12F, 0.59F}, {0.12F, 0.57F}, {0.12F, 0.57F}, {0.08F, 0.55F}, {0.075F, 0.45F}
   };
   private static final float[][] QUEEN = {
      {0.0F, 1.22F}, {0.035F, 1.21F}, {0.05F, 1.175F}, {0.035F, 1.14F}, {0.035F, 1.14F}, {0.10F, 1.115F}, {0.145F, 1.075F}, {0.145F, 1.075F}, {0.195F, 1.09F}, {0.195F, 1.09F},
      {0.165F, 0.97F}, {0.125F, 0.86F}, {0.105F, 0.795F}, {0.105F, 0.795F}, {0.18F, 0.78F}, {0.19F, 0.765F}, {0.18F, 0.745F}, {0.18F, 0.745F}, {0.115F, 0.73F}, {0.135F, 0.71F}, {0.135F, 0.69F}, {0.135F, 0.69F},
      {0.09F, 0.67F}, {0.08F, 0.50F}
   };
   private static final float[][] KING = {
      {0.0F, 1.20F}, {0.055F, 1.19F}, {0.12F, 1.155F}, {0.175F, 1.105F}, {0.175F, 1.105F}, {0.18F, 1.09F}, {0.155F, 0.98F}, {0.13F, 0.87F}, {0.115F, 0.805F}, {0.115F, 0.805F},
      {0.185F, 0.79F}, {0.195F, 0.775F}, {0.185F, 0.755F}, {0.185F, 0.755F}, {0.12F, 0.74F}, {0.14F, 0.72F}, {0.14F, 0.70F}, {0.14F, 0.70F}, {0.095F, 0.68F}, {0.085F, 0.50F}
   };
   private static final float[][] STAND = {
      {0.0F, 0.335F}, {0.16F, 0.335F}, {0.205F, 0.32F}, {0.215F, 0.295F}, {0.205F, 0.27F}, {0.205F, 0.27F}, {0.19F, 0.255F}
   };
   /** Kopf des Springers von der Seite, Nase nach +x; gegen den Uhrzeigersinn. */
   private static final float[] HORSE = {
      -0.20F, 0.31F, 0.17F, 0.31F, 0.165F, 0.36F, 0.125F, 0.43F, 0.095F, 0.50F, 0.10F, 0.56F, 0.145F, 0.595F, 0.19F, 0.575F, 0.235F, 0.575F, 0.268F, 0.61F, 0.262F, 0.66F, 0.225F, 0.715F,
      0.18F, 0.775F, 0.145F, 0.835F, 0.11F, 0.865F, 0.095F, 0.955F, 0.055F, 0.895F, 0.02F, 0.945F, -0.01F, 0.875F, -0.085F, 0.84F, -0.15F, 0.765F, -0.195F, 0.665F, -0.222F, 0.55F, -0.225F, 0.42F
   };

   /** Eine Figur in diesem Bild. */
   private record Put(int kind, boolean white, float x, float y, float z, float fall, float size) {
   }

   private final Mesh[] done = new Mesh[14];
   private final List<Put> puts = new ArrayList<>();
   private final Matrix4f model = new Matrix4f();
   private float angle = Float.NaN;

   ChessStage(String label, float wide, float high) {
      super(label, wide, high);
   }

   // ------------------------------------------------------------ Kamera

   /**
    * @param yaw 0 = von der weissen Seite aus, 180 = von der schwarzen
    * @param lift Blickwinkel ueber dem Tisch in Grad
    * @param shift so viele Punkte liegt die Brettmitte unter der Bildmitte
    */
   void camera(float yaw, float lift, float away, float fov, float lookX, float lookY, float shift) {
      this.camera(yaw, lift, away, fov, lookX, lookY, 0.0F, shift);
      this.puts.clear();
   }

   static float fieldX(int s) {
      return s % 8 - 3.5F;
   }

   static float fieldZ(int s) {
      return s / 8 - 3.5F;
   }

   /** Feld auf dem Brett unter dem Zeiger, -1 daneben. */
   int ground(float px, float py) {
      Vector3f d = this.ray(px, py);
      if (d.y > -1.0E-3F) {
         return -1;
      }

      float k = -this.eye.y / d.y;
      int x = (int)Math.floor(this.eye.x + d.x * k + 4.0F);
      int z = (int)Math.floor(this.eye.z + d.z * k + 4.0F);
      return x < 0 || x > 7 || z < 0 || z > 7 ? -1 : z * 8 + x;
   }

   /** Feld der vordersten Figur unter dem Zeiger, -1 wenn keine dort steht. */
   int touched(float px, float py, int[] at) {
      Vector3f d = this.ray(px, py);
      int best = -1;
      float near = Float.MAX_VALUE;
      for (int s = 0; s < 64; s++) {
         if (at[s] == 0) {
            continue;
         }

         float ox = this.eye.x - fieldX(s);
         float oz = this.eye.z - fieldZ(s);
         float a = d.x * d.x + d.z * d.z;
         float b = ox * d.x + oz * d.z;
         float c = ox * ox + oz * oz - 0.24F * 0.24F;
         float in = b * b - a * c;
         if (in < 0.0F || a < 1.0E-6F) {
            continue;
         }

         float k = (-b - (float)Math.sqrt(in)) / a;
         float out = (-b + (float)Math.sqrt(in)) / a;
         float high = this.eye.y + d.y * k;
         float low = this.eye.y + d.y * out;
         if (high > 0.0F && low < TALL[Math.abs(at[s])] && k < near) {
            near = k;
            best = s;
         }
      }

      return best;
   }

   // ------------------------------------------------------------ Bild

   void board() {
      // Tisch
      this.sheet(-20.0F, -0.42F, -20.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 40.0F, 40.0F, 0.0F, 1.0F, 0.0F, 1.7F, TABLE, 0xFF8A7568);
      Mesh m = this.solid;
      // Rahmen
      float e = 4.42F;
      m.push();
      m.pose.translate(0.0F, -0.21F, 0.0F);
      this.brick(e, 0.19F, e, 1.3F, FRAME, FRAME, FRAME, 0xFFC9B4A6);
      m.pop();
      for (int i = 0; i < 4; i++) {
         m.push();
         m.pose.rotateY((float)Math.toRadians(i * 90.0F));
         // Goldene Einlage zwischen Rahmen und Feldern
         m.face(0.0F, 1.0F, 0.0F, 0xFFD9AE62, Mesh.METAL, 0.28F);
         m.corner(-4.06F, 0.004F, 4.0F);
         m.corner(-4.06F, 0.004F, 4.06F);
         m.corner(4.06F, 0.004F, 4.06F);
         m.corner(4.06F, 0.004F, 4.0F);
         m.pop();
      }

      for (int s = 0; s < 64; s++) {
         boolean dark = (s % 8 + s / 8) % 2 == 1;
         int h = hash(s * 53 + 7);
         int tone = dim(dark ? 0xFFC8A894 : 0xFFFFF2DE, 0.93F + part(h, 2) * 0.12F);
         float x = fieldX(s) - 0.5F;
         float z = fieldZ(s) - 0.5F;
         m.face(0.0F, 1.0F, 0.0F, tone, Mesh.BLOCK, 0.0F);
         int block = dark ? DARK : LIGHT;
         // Jedes Feld zeigt ein anderes Stueck Maserung, abwechselnd laengs und quer.
         float half = Blocks.span() * 0.5F;
         float u = Blocks.u(block, 0) + half * (h & 1);
         float v = Blocks.v(block, 0) + half * (h >> 1 & 1);
         m.corner(x, 0.0F, z, u, v);
         m.corner(x, 0.0F, z + 1.0F, u, v + half);
         m.corner(x + 1.0F, 0.0F, z + 1.0F, u + half, v + half);
         m.corner(x + 1.0F, 0.0F, z, u + half, v);
      }

      // Schein der Lampe auf dem Tisch, Schatten des Bretts
      this.pool(0.0F, -0.415F, 0.0F, 7.0F, 7.0F, 0xB3000000, true);
      this.pool(-1.5F, 0.006F, -1.5F, 9.0F, 9.0F, 0x2EFFC98A, false);
   }

   /** Ein Feld einfaerben. */
   void tint(int s, int color) {
      Mesh m = this.light;
      float x = fieldX(s);
      float z = fieldZ(s);
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.HALO, 1.0F);
      m.corner(x - 0.5F, 0.008F, z - 0.5F, 0.0F, 0.0F);
      m.corner(x - 0.5F, 0.008F, z + 0.5F, 0.0F, 0.0F);
      m.corner(x + 0.5F, 0.008F, z + 0.5F, 0.0F, 0.0F);
      m.corner(x + 0.5F, 0.008F, z - 0.5F, 0.0F, 0.0F);
   }

   /** Punkt auf einem freien Feld oder Ring um eine Figur, die geschlagen werden kann. */
   void target(int s, boolean takes, int color) {
      Mesh m = this.light;
      float x = fieldX(s);
      float z = fieldZ(s);
      float r1 = takes ? 0.46F : 0.15F;
      float r0 = takes ? 0.37F : 0.0F;
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.HALO, 1.0F);
      for (int i = 0; i < 24; i++) {
         double a = Math.PI * 2.0 * i / 24.0;
         double b = Math.PI * 2.0 * (i + 1) / 24.0;
         m.corner(x + (float)Math.cos(a) * r0, 0.012F, z + (float)Math.sin(a) * r0, 0.0F, 0.0F);
         m.corner(x + (float)Math.cos(b) * r0, 0.012F, z + (float)Math.sin(b) * r0, 0.0F, 0.0F);
         m.corner(x + (float)Math.cos(b) * r1, 0.012F, z + (float)Math.sin(b) * r1, 0.0F, 0.0F);
         m.corner(x + (float)Math.cos(a) * r1, 0.012F, z + (float)Math.sin(a) * r1, 0.0F, 0.0F);
      }
   }

   /** @param fall 0 steht, 1 liegt umgekippt */
   void piece(int kind, boolean white, float x, float y, float z, float fall, float size) {
      this.puts.add(new Put(kind, white, x, y, z, fall, size));
      float near = Math.max(0.0F, 1.0F - y * 0.55F);
      float long_ = 0.34F + TALL[kind] * 0.16F;
      this.pool(x + 0.10F + y * 0.22F, 0.014F, z - 0.10F + y * 0.1F, long_ * size, 0.40F * size, Canvas.mix(0x00000000, 0xA6000000, near), true);
   }

   Tex finish() {
      for (Put p : this.puts) {
         this.model.set(this.view).translate(p.x, p.y, p.z);
         if (p.fall > 0.0F) {
            // Kippt ueber den Rand des Fusses und rollt ein Stueck.
            this.model.rotateY(0.6F * p.fall).translate(0.3F, 0.0F, 0.0F).rotateZ(-p.fall * 1.49F).translate(-0.3F, 0.0F, 0.0F);
         }

         if (p.kind == Chess.KNIGHT) {
            this.model.rotateY((float)Math.toRadians(p.white ? 62.0F : -118.0F));
         }

         this.model.scale(p.size * 1.12F);
         this.add(this.body(p.kind, p.white), this.model);
      }

      float away = this.eye.length();
      return this.end(ROOM, ROOM, 0.0F, away + 3.0F, away + 17.0F, this.wide, this.high);
   }

   @Override
   void close() {
      super.close();
      for (int i = 0; i < this.done.length; i++) {
         if (this.done[i] != null) {
            this.done[i].close();
            this.done[i] = null;
         }
      }
   }

   // ------------------------------------------------------------ Figuren

   private static float[][] whole(int kind) {
      float[][] head = switch (kind) {
         case Chess.PAWN -> PAWN;
         case Chess.ROOK -> ROOK;
         case Chess.BISHOP -> BISHOP;
         case Chess.QUEEN -> QUEEN;
         case Chess.KING -> KING;
         default -> STAND;
      };
      int skip = kind == Chess.KNIGHT ? 2 : 0;
      float[][] all = new float[head.length + FOOT.length - skip][];
      System.arraycopy(head, 0, all, 0, head.length);
      System.arraycopy(FOOT, skip, all, head.length, FOOT.length - skip);
      return all;
   }

   private Mesh body(int kind, boolean white) {
      int at = kind + (white ? 0 : 7);
      if (this.done[at] == null) {
         Mesh m = new Mesh();
         int color = white ? IVORY : EBONY;
         float rough = white ? 0.05F : 0.30F;
         int kindOf = white ? Mesh.GLASS : Mesh.METAL;
         turned(m, TURNS, color, kindOf, rough, whole(kind));
         switch (kind) {
            case Chess.ROOK -> {
               for (int i = 0; i < 6; i++) {
                  merlon(m, kindOf, 0.145F, 0.215F, 0.725F, 0.82F, i * 60.0F + 9.0F, i * 60.0F + 51.0F, color, rough);
               }
            }
            case Chess.QUEEN -> {
               for (int i = 0; i < 9; i++) {
                  double a = Math.PI * 2.0 * i / 9.0;
                  m.push();
                  m.pose.translate((float)Math.cos(a) * 0.172F, 1.10F, (float)Math.sin(a) * 0.172F);
                  turned(m, 8, color, kindOf, rough, new float[][]{{0.0F, 0.034F}, {0.025F, 0.025F}, {0.035F, 0.0F}, {0.03F, -0.03F}});
                  m.pop();
               }
            }
            case Chess.KING -> {
               m.box(-0.026F, 1.18F, -0.024F, 0.026F, 1.405F, 0.024F, color, kindOf, rough);
               m.box(-0.085F, 1.285F, -0.024F, 0.085F, 1.337F, 0.024F, color, kindOf, rough);
            }
            case Chess.KNIGHT -> horse(m, kindOf, color, rough);
            case Chess.BISHOP -> {
               // Kerbe im Hut
               m.push();
               m.pose.translate(0.085F, 0.895F, 0.0F).rotateZ(0.62F);
               m.box(-0.075F, -0.011F, -0.15F, 0.085F, 0.011F, 0.15F, dim(color, 0.35F), Mesh.COLOR, 0.0F);
               m.pop();
            }
            default -> {
            }
         }

         this.done[at] = m.freeze("Schachfigur");
      }

      return this.done[at];
   }

   /** Ein Zinnenstueck des Turms. */
   private static void merlon(Mesh m, int kindOf, float r0, float r1, float y0, float y1, float from, float to, int color, float rough) {
      int n = 4;
      for (int i = 0; i < n; i++) {
         double a = Math.toRadians(from + (to - from) * i / n);
         double b = Math.toRadians(from + (to - from) * (i + 1) / n);
         float ca = (float)Math.cos(a);
         float sa = (float)Math.sin(a);
         float cb = (float)Math.cos(b);
         float sb = (float)Math.sin(b);
         m.face(ca, 0.0F, sa, color, kindOf, rough);
         m.corner(ca * r1, y1, sa * r1);
         m.corner(ca * r1, y0, sa * r1);
         m.corner(cb * r1, y0, sb * r1);
         m.corner(cb * r1, y1, sb * r1);
         m.normal(-ca, 0.0F, -sa);
         m.corner(cb * r0, y1, sb * r0);
         m.corner(cb * r0, y0, sb * r0);
         m.corner(ca * r0, y0, sa * r0);
         m.corner(ca * r0, y1, sa * r0);
         m.normal(0.0F, 1.0F, 0.0F);
         m.corner(ca * r0, y1, sa * r0);
         m.corner(ca * r1, y1, sa * r1);
         m.corner(cb * r1, y1, sb * r1);
         m.corner(cb * r0, y1, sb * r0);
      }

      for (int side = 0; side < 2; side++) {
         double a = Math.toRadians(side == 0 ? from : to);
         float c = (float)Math.cos(a);
         float s = (float)Math.sin(a);
         float d = side == 0 ? 1.0F : -1.0F;
         m.face(s * d, 0.0F, -c * d, color, kindOf, rough);
         m.corner(c * r0, y1, s * r0);
         m.corner(c * r0, y0, s * r0);
         m.corner(c * r1, y0, s * r1);
         m.corner(c * r1, y1, s * r1);
      }
   }

   /** Der Kopf des Springers: Umriss in Schichten, zu den Seiten hin abgerundet. */
   private static void horse(Mesh m, int kindOf, int color, float rough) {
      int n = HORSE.length / 2;
      float[] nx = new float[n];
      float[] ny = new float[n];
      for (int i = 0; i < n; i++) {
         int a = (i + n - 1) % n;
         int b = (i + 1) % n;
         float dx = HORSE[b * 2] - HORSE[a * 2];
         float dy = HORSE[b * 2 + 1] - HORSE[a * 2 + 1];
         float len = (float)Math.hypot(dx, dy);
         nx[i] = dy / len;
         ny[i] = -dx / len;
      }

      int layers = 6;
      float[][] px = new float[layers * 2 + 1][n];
      float[][] py = new float[layers * 2 + 1][n];
      float[] pz = new float[layers * 2 + 1];
      float[] out = new float[layers * 2 + 1];
      for (int k = 0; k <= layers * 2; k++) {
         double w = Math.PI * 0.5 * (k - layers) / layers;
         pz[k] = (float)Math.sin(w) * 0.115F;
         out[k] = (float)Math.cos(w);
         float in = (1.0F - out[k]) * 0.042F;
         for (int i = 0; i < n; i++) {
            px[k][i] = HORSE[i * 2] - nx[i] * in;
            py[k][i] = HORSE[i * 2 + 1] - ny[i] * in;
         }
      }

      m.face(0.0F, 1.0F, 0.0F, color, kindOf, rough);
      for (int k = 0; k < layers * 2; k++) {
         for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            side(m, nx[i], ny[i], out[k], pz[k], px[k][i], py[k][i]);
            side(m, nx[i], ny[i], out[k + 1], pz[k + 1], px[k + 1][i], py[k + 1][i]);
            side(m, nx[j], ny[j], out[k + 1], pz[k + 1], px[k + 1][j], py[k + 1][j]);
            side(m, nx[j], ny[j], out[k], pz[k], px[k][j], py[k][j]);
         }
      }

      List<int[]> parts = ears(px[layers * 2], py[layers * 2]);
      for (int front = 0; front < 2; front++) {
         int k = front == 0 ? layers * 2 : 0;
         m.normal(0.0F, 0.0F, front == 0 ? 1.0F : -1.0F);
         for (int[] t : parts) {
            int a = front == 0 ? t[0] : t[2];
            int c = front == 0 ? t[2] : t[0];
            m.corner(px[k][a], py[k][a], pz[k]);
            m.corner(px[k][t[1]], py[k][t[1]], pz[k]);
            m.corner(px[k][c], py[k][c], pz[k]);
            m.corner(px[k][c], py[k][c], pz[k]);
         }
      }

      // Auge und Maehne: kleine Kerben, sonst nichts
      for (int s = -1; s <= 1; s += 2) {
         float z = 0.113F * s;
         m.box(0.088F, 0.765F, Math.min(z, z + 0.008F * s), 0.118F, 0.79F, Math.max(z, z + 0.008F * s), dim(color, 0.3F), Mesh.COLOR, 0.0F);
         for (int i = 0; i < 4; i++) {
            m.push();
            m.pose.translate(-0.085F - i * 0.022F, 0.78F - i * 0.095F, z).rotateZ(-0.5F);
            m.box(-0.055F, -0.006F, -0.004F, 0.04F, 0.006F, 0.004F, dim(color, 0.45F), Mesh.COLOR, 0.0F);
            m.pop();
         }
      }
   }

   private static void side(Mesh m, float nx, float ny, float out, float z, float x, float y) {
      m.normal(nx * out, ny * out, z / 0.115F);
      m.corner(x, y, z);
   }

   /** Zerlegt einen Umriss gegen den Uhrzeigersinn in Dreiecke. */
   private static List<int[]> ears(float[] x, float[] y) {
      List<Integer> left = new ArrayList<>();
      for (int i = 0; i < x.length; i++) {
         left.add(i);
      }

      List<int[]> out = new ArrayList<>();
      int guard = 0;
      while (left.size() > 3 && guard++ < 4000) {
         int n = left.size();
         int i = guard % n;
         int a = left.get((i + n - 1) % n);
         int b = left.get(i);
         int c = left.get((i + 1) % n);
         if (turn(x, y, a, b, c) <= 0.0F) {
            continue;
         }

         boolean free = true;
         for (int p : left) {
            if (p != a && p != b && p != c && turn(x, y, a, b, p) >= 0.0F && turn(x, y, b, c, p) >= 0.0F && turn(x, y, c, a, p) >= 0.0F) {
               free = false;
               break;
            }
         }

         if (free) {
            out.add(new int[]{a, b, c});
            left.remove(i);
         }
      }

      if (left.size() == 3) {
         out.add(new int[]{left.get(0), left.get(1), left.get(2)});
      }

      return out;
   }

   private static float turn(float[] x, float[] y, int a, int b, int c) {
      return (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]);
   }

   // ------------------------------------------------------------ Dieselben Formen flach, fuer Listen und die Ansicht von oben

   static void flat(Sheet.Pen p, int kind, boolean white) {
      double k = 34.0;
      List<Shape> parts = new ArrayList<>();
      float[][] line = whole(kind);
      double[] xy = new double[line.length * 4];
      for (int i = 0; i < line.length; i++) {
         xy[i * 2] = 25.0 - line[i][0] * k;
         xy[i * 2 + 1] = 47.5 - line[i][1] * k;
         int j = line.length * 2 - 1 - i;
         xy[j * 2] = 25.0 + line[i][0] * k;
         xy[j * 2 + 1] = 47.5 - line[i][1] * k;
      }

      parts.add(p.poly(xy));
      if (kind == Chess.KING) {
         parts.add(p.box(25.0 - 1.1, 47.5 - 1.405 * k, 2.2, 9.0));
         parts.add(p.box(25.0 - 3.3, 47.5 - 1.345 * k, 6.6, 2.2));
      } else if (kind == Chess.ROOK) {
         for (int i = 0; i < 3; i++) {
            parts.add(p.box(25.0 - 0.215 * k + i * 5.56, 47.5 - 0.83 * k, 3.5, 4.5));
         }
      } else if (kind == Chess.QUEEN) {
         for (int i = 0; i < 5; i++) {
            parts.add(p.circle(25.0 + (i - 2) * 3.0, 47.5 - 1.115 * k, 1.35));
         }
      } else if (kind == Chess.KNIGHT) {
         double[] h = new double[HORSE.length];
         for (int i = 0; i < h.length; i += 2) {
            h[i] = 25.0 - HORSE[i] * k * 1.12;
            h[i + 1] = 47.5 - HORSE[i + 1] * k * 1.08;
         }

         parts.add(p.poly(h));
      }

      Shape all = p.join(parts.toArray(new Shape[0]));
      p.edge(all, 2.2, white ? 0xFF4A3526 : 0xFFB59A7C);
      p.g.setPaint(new LinearGradientPaint(
         14.0F, 0.0F, 36.0F, 0.0F, new float[]{0.0F, 0.34F, 1.0F},
         white ? new Color[]{new Color(0xE4CFA6), new Color(0xFFF8E8), new Color(0xBD9C6E)} : new Color[]{new Color(0x4A382F), new Color(0x75604F), new Color(0x1C1411)}
      ));
      p.g.fill(all);
      if (kind == Chess.KNIGHT) {
         p.fill(p.circle(25.0 - 0.10 * k * 1.12, 47.5 - 0.775 * k * 1.08, 0.9), white ? 0xFF4A3526 : 0xFFE0CDB0);
      } else if (kind == Chess.BISHOP) {
         p.fill(p.line(1.0, 26.5, 47.5 - 0.87 * k, 29.4, 47.5 - 0.93 * k), white ? 0xFF6B5138 : 0xFFD0B895);
      }
   }
}
