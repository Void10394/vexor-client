package com.vexor.phone.gfx;

/**
 * Das Gehaeuse, gerechnet statt aus einer Datei: flacher Metallrahmen mit gebrochenen Kanten, Glas vorn und hinten,
 * Kamerainsel, Tasten, Lautsprecher und Anschluss. Einheit = Millimeter, Mitte im Ursprung, Bildschirm nach +z.
 */
public final class PhoneModel {
   public static final float WIDTH = 76.0F;
   public static final float HEIGHT = 159.4F;
   public static final float DEPTH = 8.4F;
   public static final float SCREEN_W = 71.6F;
   public static final float SCREEN_H = 154.95F;
   public static final float SCREEN_RADIUS = 5.4F;
   /** Lage der Bildschirmebene vor der Mitte. */
   public static final float SCREEN_Z = DEPTH * 0.5F + 0.03F;
   /** Eher kantig: kleine Ecken, gerade Seiten. */
   private static final float RADIUS = 7.6F;
   private static final int ARC = 10;

   private PhoneModel() {
   }

   /** Der Koerper ohne Bildschirm. */
   public static Mesh body(int frame, int back) {
      Mesh m = new Mesh();
      float hz = DEPTH * 0.5F;
      // Querschnitt des Rahmens: {nach innen, z, Normale nach aussen, Normale z}
      float[][] side = {
         {1.15F, hz, 0.25F, 0.97F}, {0.42F, hz - 0.22F, 0.62F, 0.78F}, {0.0F, hz - 0.85F, 0.99F, 0.12F},
         {0.0F, -hz + 0.85F, 0.99F, -0.12F}, {0.42F, -hz + 0.22F, 0.62F, -0.78F}, {1.15F, -hz, 0.25F, -0.97F}
      };
      float[][] path = outline(WIDTH, HEIGHT, RADIUS);

      for (int i = 0; i < path.length; i++) {
         float[] a = path[i];
         float[] b = path[(i + 1) % path.length];

         for (int k = 0; k + 1 < side.length; k++) {
            float[] s = side[k];
            float[] t = side[k + 1];
            m.face(0.0F, 0.0F, 1.0F, 0xFF000000 | frame, Mesh.METAL, 0.05F);
            ringCorner(m, a, s);
            ringCorner(m, a, t);
            ringCorner(m, b, t);
            ringCorner(m, b, s);
         }
      }

      // Trennlinien der Antennen
      int seam = Canvas.mix(0xFF000000 | frame, 0xFF14161D, 0.55F);
      for (float y : new float[]{HEIGHT * 0.5F - 21.0F, -HEIGHT * 0.5F + 21.0F}) {
         for (int s = -1; s <= 1; s += 2) {
            float x = s * (WIDTH * 0.5F + 0.02F);
            m.face(s, 0.0F, 0.0F, seam, Mesh.METAL, 0.3F);
            m.corner(x, y + 0.45F, hz - 0.85F);
            m.corner(x, y - 0.45F, hz - 0.85F);
            m.corner(x, y - 0.45F, -hz + 0.85F);
            m.corner(x, y + 0.45F, -hz + 0.85F);
         }
      }

      // Glas vorn (schwarzer Rand um das Bild) und hinten
      plate(m, WIDTH - 2.3F, HEIGHT - 2.3F, RADIUS - 1.15F, 0.0F, 0.0F, hz, 1.0F, 0xFF050609, 0xFF050609, Mesh.GLASS, 0.01F);
      plate(m, WIDTH - 2.3F, HEIGHT - 2.3F, RADIUS - 1.15F, 0.0F, 0.0F, -hz, -1.0F, 0xFF000000 | back, 0xFF000000 | Canvas.mix(back, 0x05060C, 0.55F), Mesh.GLASS, 0.10F);

      // Kamerainsel oben, von hinten gesehen links
      float ix = WIDTH * 0.5F - 22.0F;
      float iy = HEIGHT * 0.5F - 22.5F;
      float iz = -hz - 1.5F;
      int island = 0xFF000000 | Canvas.mix(back, 0xFFFFFF, 0.05F);
      wall(m, 35.0F, 36.5F, 5.5F, ix, iy, -hz, iz, 0xFF000000 | frame, Mesh.METAL, 0.10F);
      plate(m, 35.0F, 36.5F, 5.5F, ix, iy, iz, -1.0F, island, island, Mesh.GLASS, 0.05F);
      lens(m, ix + 7.6F, iy + 8.0F, iz, 7.0F, frame);
      lens(m, ix + 7.6F, iy - 8.4F, iz, 7.0F, frame);
      lens(m, ix - 8.4F, iy - 0.2F, iz, 6.2F, frame);
      // Blitz
      disc(m, ix - 9.0F, iy + 11.6F, iz - 0.12F, 2.1F, -1.0F, 0xFFFFF3D6, Mesh.GLOW);

      // Zeichen auf der Rueckseite: ein V aus zwei Schenkeln
      float lz = -hz - 0.04F;
      int mark = Canvas.mix(0xFF000000 | back, 0xFFE9ECFF, 0.55F);
      m.face(0.0F, 0.0F, -1.0F, mark, Mesh.METAL, 0.12F);
      m.corner(8.6F, 11.0F, lz);
      m.corner(5.0F, 11.0F, lz);
      m.corner(-1.6F, -6.0F, lz);
      m.corner(1.6F, -6.0F, lz);
      m.corner(-5.0F, 11.0F, lz);
      m.corner(-8.6F, 11.0F, lz);
      m.corner(-1.6F, -6.0F, lz);
      m.corner(1.6F, -6.0F, lz);

      // Tasten: rechts Ein/Aus, links eine kurze und zwei fuer die Lautstaerke
      button(m, WIDTH * 0.5F, 25.0F, 19.0F, 1, frame);
      button(m, -WIDTH * 0.5F, 46.0F, 6.5F, -1, frame);
      button(m, -WIDTH * 0.5F, 32.0F, 11.5F, -1, frame);
      button(m, -WIDTH * 0.5F, 17.0F, 11.5F, -1, frame);

      // Unten: Anschluss und Lautsprecher
      float by = -HEIGHT * 0.5F - 0.02F;
      pill(m, 0.0F, by, 4.6F, 1.45F);
      for (int i = 0; i < 5; i++) {
         pill(m, 13.0F + i * 3.2F, by, 0.85F, 0.85F);
         pill(m, -13.0F - i * 3.2F, by, 0.85F, 0.85F);
      }

      // Hoermuschel zwischen Glas und Rahmen
      m.face(0.0F, 0.0F, 1.0F, 0xFF20232C, Mesh.COLOR, 0.0F);
      float ey = SCREEN_H * 0.5F + 0.55F;
      m.corner(-6.0F, ey + 0.22F, hz + 0.02F);
      m.corner(-6.0F, ey - 0.22F, hz + 0.02F);
      m.corner(6.0F, ey - 0.22F, hz + 0.02F);
      m.corner(6.0F, ey + 0.22F, hz + 0.02F);
      return m.freeze("body");
   }

   /** Der Bildschirm; seine Textur kommt beim Zeichnen dazu. {@code brightness} steckt in der Deckkraft der Farbe. */
   public static void screen(Mesh m, float brightness) {
      float hw = SCREEN_W * 0.5F;
      float hh = SCREEN_H * 0.5F;
      m.face(0.0F, 0.0F, 1.0F, Math.round(brightness * 255.0F) << 24 | 0xFFFFFF, Mesh.DISPLAY, 0.0F);
      m.corner(-hw, hh, SCREEN_Z, 0.0F, 1.0F);
      m.corner(-hw, -hh, SCREEN_Z, 0.0F, 0.0F);
      m.corner(hw, -hh, SCREEN_Z, 1.0F, 0.0F);
      m.corner(hw, hh, SCREEN_Z, 1.0F, 1.0F);
   }

   private static void ringCorner(Mesh m, float[] p, float[] s) {
      m.normal(p[2] * s[2], p[3] * s[2], s[3]);
      m.corner(p[0] - p[2] * s[0], p[1] - p[3] * s[0], s[1]);
   }

   /** Umriss gegen den Uhrzeigersinn: {x, y, Normale x, Normale y}. */
   private static float[][] outline(float w, float h, float r) {
      float[][] out = new float[4 * (ARC + 1)][];
      float[][] centers = {{w * 0.5F - r, h * 0.5F - r}, {-w * 0.5F + r, h * 0.5F - r}, {-w * 0.5F + r, -h * 0.5F + r}, {w * 0.5F - r, -h * 0.5F + r}};
      int at = 0;

      for (int q = 0; q < 4; q++) {
         for (int i = 0; i <= ARC; i++) {
            double a = Math.PI * 0.5 * (q + i / (double)ARC);
            float nx = (float)Math.cos(a);
            float ny = (float)Math.sin(a);
            out[at++] = new float[]{centers[q][0] + nx * r, centers[q][1] + ny * r, nx, ny};
         }
      }

      return out;
   }

   private static void plate(Mesh m, float w, float h, float r, float cx, float cy, float z, float dir, int top, int bottom, int kind, float param) {
      float[][] p = outline(w, h, r);
      int half = p.length / 2;

      // Streifen von links nach rechts: Punkt i der rechten Seite gehoert zu Punkt n-1-i der linken.
      for (int i = 0; i + 1 < p.length / 4; i++) {
         strip(m, p[i], p[half - 1 - i], p[half - 2 - i], p[i + 1], cx, cy, z, dir, h, top, bottom, kind, param);
      }

      strip(m, p[p.length / 4 - 1], p[p.length / 4], p[p.length / 4], p[p.length / 4 - 1], cx, cy, z, dir, h, top, bottom, kind, param);
      strip(m, p[0], p[half - 1], p[half], p[p.length - 1], cx, cy, z, dir, h, top, bottom, kind, param);

      for (int i = 0; i + 1 < p.length / 4; i++) {
         strip(m, p[p.length - 1 - i], p[half + i], p[half + 1 + i], p[p.length - 2 - i], cx, cy, z, dir, h, top, bottom, kind, param);
      }
   }

   private static void strip(
      Mesh m, float[] a, float[] b, float[] c, float[] d, float cx, float cy, float z, float dir, float h, int top, int bottom, int kind, float param
   ) {
      float[][] q = {a, b, c, d};

      for (float[] p : q) {
         m.face(0.0F, 0.0F, dir, Canvas.mix(bottom, top, p[1] / h + 0.5F), kind, param);
         m.corner(p[0] + cx, p[1] + cy, z);
      }
   }

   private static void wall(Mesh m, float w, float h, float r, float cx, float cy, float z0, float z1, int color, int kind, float param) {
      float[][] p = outline(w, h, r);

      for (int i = 0; i < p.length; i++) {
         float[] a = p[i];
         float[] b = p[(i + 1) % p.length];
         m.face(a[2], a[3], 0.0F, color, kind, param);
         m.corner(a[0] + cx, a[1] + cy, z0);
         m.corner(a[0] + cx, a[1] + cy, z1);
         m.normal(b[2], b[3], 0.0F);
         m.corner(b[0] + cx, b[1] + cy, z1);
         m.corner(b[0] + cx, b[1] + cy, z0);
      }
   }

   private static void lens(Mesh m, float x, float y, float z, float r, int frame) {
      tube(m, x, y, z, z - 1.3F, r, 0xFF000000 | frame);
      band(m, x, y, z - 1.3F, r, r - 0.9F, 0xFF000000 | Canvas.mix(frame, 0xFFFFFF, 0.15F), Mesh.METAL, 0.08F);
      disc(m, x, y, z - 1.1F, r - 0.9F, -1.0F, 0xFF07080D, Mesh.GLASS);
      band(m, x, y, z - 1.14F, r * 0.62F, r * 0.52F, 0xFF1B2040, Mesh.GLASS, 0.02F);
      disc(m, x, y, z - 1.18F, r * 0.34F, -1.0F, 0xFF10183A, Mesh.GLASS);
   }

   private static void tube(Mesh m, float x, float y, float z0, float z1, float r, int color) {
      for (int i = 0; i < 28; i++) {
         double a = Math.PI * 2.0 * i / 28.0;
         double b = Math.PI * 2.0 * (i + 1) / 28.0;
         m.face((float)Math.cos(a), (float)Math.sin(a), 0.0F, color, Mesh.METAL, 0.05F);
         m.corner(x + r * (float)Math.cos(a), y + r * (float)Math.sin(a), z0);
         m.corner(x + r * (float)Math.cos(a), y + r * (float)Math.sin(a), z1);
         m.normal((float)Math.cos(b), (float)Math.sin(b), 0.0F);
         m.corner(x + r * (float)Math.cos(b), y + r * (float)Math.sin(b), z1);
         m.corner(x + r * (float)Math.cos(b), y + r * (float)Math.sin(b), z0);
      }
   }

   private static void band(Mesh m, float x, float y, float z, float outer, float inner, int color, int kind, float param) {
      m.face(0.0F, 0.0F, -1.0F, color, kind, param);

      for (int i = 0; i < 28; i++) {
         float ca = (float)Math.cos(Math.PI * 2.0 * i / 28.0);
         float sa = (float)Math.sin(Math.PI * 2.0 * i / 28.0);
         float cb = (float)Math.cos(Math.PI * 2.0 * (i + 1) / 28.0);
         float sb = (float)Math.sin(Math.PI * 2.0 * (i + 1) / 28.0);
         m.corner(x + outer * ca, y + outer * sa, z);
         m.corner(x + inner * ca, y + inner * sa, z);
         m.corner(x + inner * cb, y + inner * sb, z);
         m.corner(x + outer * cb, y + outer * sb, z);
      }
   }

   private static void disc(Mesh m, float x, float y, float z, float r, float dir, int color, int kind) {
      m.face(0.0F, 0.0F, dir, color, kind, 0.02F);

      for (int i = 0; i < 14; i++) {
         double a = Math.PI * i / 14.0;
         double b = Math.PI * (i + 1) / 14.0;
         m.corner(x + r * (float)Math.cos(a), y + r * (float)Math.sin(a), z);
         m.corner(x + r * (float)Math.cos(b), y + r * (float)Math.sin(b), z);
         m.corner(x + r * (float)Math.cos(b), y - r * (float)Math.sin(b), z);
         m.corner(x + r * (float)Math.cos(a), y - r * (float)Math.sin(a), z);
      }
   }

   private static void button(Mesh m, float x, float y, float length, int side, int frame) {
      float out = x + side * 0.65F;
      float hz = 1.35F;
      float hy = length * 0.5F;
      m.box(Math.min(x, out), y - hy, -hz, Math.max(x, out), y + hy, hz, 0xFF000000 | Canvas.mix(frame, 0xFFFFFF, 0.06F), Mesh.METAL, 0.06F);
   }

   private static void pill(Mesh m, float x, float y, float hw, float hz) {
      m.face(0.0F, -1.0F, 0.0F, 0xFF06070A, Mesh.COLOR, 0.0F);
      int steps = 8;

      for (int i = 0; i < steps; i++) {
         double a = Math.PI * i / steps - Math.PI * 0.5;
         double b = Math.PI * (i + 1) / steps - Math.PI * 0.5;
         float flat = Math.max(0.0F, hw - hz);
         m.corner(x - flat - hz * (float)Math.cos(a), y, hz * (float)Math.sin(a));
         m.corner(x + flat + hz * (float)Math.cos(a), y, hz * (float)Math.sin(a));
         m.corner(x + flat + hz * (float)Math.cos(b), y, hz * (float)Math.sin(b));
         m.corner(x - flat - hz * (float)Math.cos(b), y, hz * (float)Math.sin(b));
      }
   }
}
