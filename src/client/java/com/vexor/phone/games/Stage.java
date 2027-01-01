package com.vexor.phone.games;


import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Scene;
import com.vexor.phone.gfx.Tex;
import java.util.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Buehne fuer die Spiele: eine Kamera, Bausteine aus Minecraft-Bloecken, Kristalle, Lichthoefe und Funken. Alles wird in jedem
 * Bild neu gebaut, aber nur, was die Kamera von vorn sieht; ein ganzes Bild sind wenige tausend Vierecke in zwei Durchgaengen.
 */
class Stage {
   static final float SLAB = 1.6F;
   private static final Vector4f EMPTY = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);

   private static final class Spark {
      float x;
      float y;
      float z;
      float vx;
      float vy;
      float vz;
      float left;
      float full;
      float size;
      float fall;
      int color;
   }

   Mesh solid = new Mesh();
   /** Durchsichtiges: kommt nach allem Festen. */
   Mesh light = new Mesh();
   private final Scene scene;
   private final String label;
   final Matrix4f view = new Matrix4f();
   final Vector3f eye = new Vector3f();
   final Vector3f target = new Vector3f();
   final Vector3f right = new Vector3f();
   final Vector3f up = new Vector3f();
   private final Vector3f sun = new Vector3f();
   private final Vector3f sunWorld = new Vector3f();
   private final Spark[] sparks = new Spark[220];
   private int next;
   final Random random = new Random(11L);
   private Tex picture;
   float fov = 70.0F;
   /** 1 = Licht von vorn und fast weiss, damit man das Gesicht gut sieht; 0 = Licht der Welt. */
   float portrait;
   /** Kleiner als 1, wenn die Kamera mit Fernglas blickt: dann bleiben auch ferne Bloecke scharf. */
   float detail = 1.0F;
   /** Verschobene Linse: das Auge wandert, die Ebene in Blickrichtung bleibt stehen. */
   float slideX;
   float slideY;
   /** Licht verdeckt kein anderes Licht. */
   boolean soft = true;

   Stage(String label) {
      this.label = label;
      this.scene = new Scene(label);

      for (int i = 0; i < this.sparks.length; i++) {
         this.sparks[i] = new Spark();
      }
   }

   static float mix(float a, float b, float t) {
      return a + (b - a) * t;
   }

   static int hash(int n) {
      n = n * 0x2545F491 ^ n >>> 13;
      n = n * 0x5BD1E995 ^ n >>> 15;
      return n & 0x7FFFFFFF;
   }

   static float part(int hash, int which) {
      return (hash(hash + which * 977) & 0xFFFF) / 65535.0F;
   }

   static int dim(int c, float f) {
      int r = Math.min(255, (int)((c >> 16 & 255) * f));
      int g = Math.min(255, (int)((c >> 8 & 255) * f));
      int b = Math.min(255, (int)((c & 255) * f));
      return c & 0xFF000000 | r << 16 | g << 8 | b;
   }

   static int mixed(int a, int b, float k) {
      return Canvas.mix(a, b, Math.max(0.0F, Math.min(1.0F, k)));
   }

   /** Zwei Farben miteinander malgenommen, wie eine Textur mit ihrer Toenung. */
   static int times(int a, int b) {
      return 0xFF000000 | (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
   }

   // ------------------------------------------------------------ Bild

   /** Nach dem Setzen von eye, target und fov: richtet die Kamera aus und leert die Buehne. */
   void begin() {
      this.view.setLookAt(this.eye, this.target, new Vector3f(0.0F, 1.0F, 0.0F));
      this.right.set(this.view.m00(), this.view.m10(), this.view.m20());
      this.up.set(this.view.m01(), this.view.m11(), this.view.m21());
      this.solid.clear();
      this.light.clear();
      this.solid.texture(Blocks.texture());
   }

   /** Hoehe des Horizonts auf dem Bildschirm, in Punkten. */
   float horizon() {
      float dy = this.eye.y - this.target.y;
      float dx = (float)Math.hypot(this.eye.x - this.target.x, this.eye.z - this.target.z);
      return Canvas.H * 0.5F * (1.0F - dy / dx / (float)Math.tan(Math.toRadians(this.fov * 0.5F)));
   }

   Tex end(World a, World b, float k, float fogFrom, float fogTo, float width, float height) {
      int w = (int)width * Canvas.SCALE;
      int h = (int)height * Canvas.SCALE;
      if (this.picture == null || this.picture.width != w || this.picture.height != h) {
         this.close();
         this.picture = Tex.target(this.label, w, h, true);
      }

      Scene s = this.scene;
      Scene.perspective(s.projection, this.fov, width / height, 0.12F, 140.0F);
      s.projection.m20(s.projection.m20() - s.projection.m00() * this.slideX).m21(s.projection.m21() - s.projection.m11() * this.slideY);
      float p = this.portrait;
      this.sunWorld.set(-0.35F, 0.8F, mix(0.48F, -0.72F, p)).normalize();
      this.view.transformDirection(this.sunWorld, this.sun);
      s.sun.set(this.sun.x, this.sun.y, this.sun.z, 0.72F);
      s.light.set(this.lit(a.sun, b.sun, 0, k, 1.06F), this.lit(a.sun, b.sun, 1, k, 1.02F), this.lit(a.sun, b.sun, 2, k, 1.04F), 0.0F);
      s.ambient.set(this.lit(a.ambient, b.ambient, 0, k, 0.58F), this.lit(a.ambient, b.ambient, 1, k, 0.55F), this.lit(a.ambient, b.ambient, 2, k, 0.62F), 0.0F);
      int fog = Canvas.mix(a.low, b.low, k);
      s.fog.set((fog >> 16 & 255) / 255.0F, (fog >> 8 & 255) / 255.0F, (fog & 255) / 255.0F, 1.0F);
      s.extra.set(fogFrom, fogTo, 0.0F, 1.0F);
      if (Blocks.texture() != null) {
         s.add(this.solid, this.view, null);
         if (this.soft) {
            s.soft(this.light, this.view);
         } else {
            s.add(this.light, this.view, null);
         }
      }

      s.render(this.picture, EMPTY);
      return this.picture;
   }

   private float lit(float[] a, float[] b, int i, float k, float white) {
      return mix(mix(a[i], b[i], k), white, this.portrait * 0.75F);
   }

   /** Ein fertiges Netz in dieses Bild stellen; {@code model} enthaelt die Kamera schon. */
   final void add(Mesh mesh, Matrix4f model) {
      this.scene.add(mesh, model, null);
   }

   /** Ebenso, aber Licht und Schatten, die nichts verdecken. */
   final void stain(Mesh mesh, Matrix4f model) {
      this.scene.soft(mesh, model);
   }

   void close() {
      if (this.picture != null) {
         this.picture.close();
         this.picture = null;
      }
   }

   // ------------------------------------------------------------ Bloecke

   private int near(float z, boolean flat) {
      float d = Math.abs(this.eye.z - z) * this.detail;
      if (flat) {
         float f = d * 3.7F / Math.max(1.5F, this.eye.y);
         return f < 17.0F ? 0 : f < 25.0F ? 1 : f < 35.0F ? 2 : f < 50.0F ? 3 : 4;
      }

      return d < 26.0F ? 0 : d < 46.0F ? 5 : 6;
   }

   /** Waagerechte Flaeche; z0 liegt naeher bei der Kamera als z1. */
   void top(float x0, float z0, float x1, float z1, float y, int block, int color) {
      Mesh m = this.solid;
      float s = Blocks.span();
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.BLOCK, 0.0F);

      for (float z = z0; z > z1 + 1.0E-3F; z -= SLAB) {
         float far = Math.max(z1, z - SLAB);
         int shape = this.near((z + far) * 0.5F, true);
         float v0 = Blocks.v(block, shape);
         float v1 = v0 + s * (z - far) / SLAB;

         for (float x = x0; x < x1 - 1.0E-3F; x += SLAB) {
            float end = Math.min(x1, x + SLAB);
            float u0 = Blocks.u(block, shape);
            float u1 = u0 + s * (end - x) / SLAB;
            m.corner(x, y, far, u0, v0);
            m.corner(x, y, z, u0, v1);
            m.corner(end, y, z, u1, v1);
            m.corner(end, y, far, u1, v0);
         }
      }
   }

   /** Unterseite eines Quaders, etwas dunkler. */
   void under(float x0, float z0, float x1, float z1, float y, int block, int color) {
      Mesh m = this.solid;
      float s = Blocks.span();
      m.face(0.0F, -1.0F, 0.0F, dim(color, 0.8F), Mesh.BLOCK, 0.0F);

      for (float z = z0; z > z1 + 1.0E-3F; z -= SLAB) {
         float far = Math.max(z1, z - SLAB);
         float v = Blocks.v(block, 0);

         for (float x = x0; x < x1 - 1.0E-3F; x += SLAB) {
            float end = Math.min(x1, x + SLAB);
            float u = Blocks.u(block, 0);
            m.corner(x, y, z, u, v);
            m.corner(x, y, far, u, v + s * (z - far) / SLAB);
            m.corner(end, y, far, u + s * (end - x) / SLAB, v + s * (z - far) / SLAB);
            m.corner(end, y, z, u + s * (end - x) / SLAB, v);
         }
      }
   }

   private float shade(float y, float low, float foot) {
      return foot >= 1.0F ? 1.0F : foot + (1.0F - foot) * Math.min(1.0F, (y - low) / 1.15F);
   }

   /** Wand quer zur Laufrichtung. */
   void across(float x0, float x1, float y0, float y1, float z, boolean toCamera, int block, int color, float foot) {
      Mesh m = this.solid;
      int shape = this.near(z, false);
      float s = Blocks.span();
      float u = Blocks.u(block, shape);
      float v = Blocks.v(block, shape);
      m.face(0.0F, 0.0F, toCamera ? 1.0F : -1.0F, color, Mesh.BLOCK, 0.0F);

      for (float t = y1; t > y0 + 1.0E-3F; t -= SLAB) {
         float b = Math.max(y0, t - SLAB);
         int ct = dim(color, this.shade(t, y0, foot));
         int cb = dim(color, this.shade(b, y0, foot));
         float v1 = v + s * (t - b) / SLAB;

         for (float x = x0; x < x1 - 1.0E-3F; x += SLAB) {
            float e = Math.min(x1, x + SLAB);
            float u1 = u + s * (e - x) / SLAB;
            m.color(ct);
            m.corner(x, t, z, u, v);
            m.color(cb);
            m.corner(x, b, z, u, v1);
            m.corner(e, b, z, u1, v1);
            m.color(ct);
            m.corner(e, t, z, u1, v);
         }
      }
   }

   /** Wand entlang der Laufrichtung. */
   void along(float z0, float z1, float y0, float y1, float x, boolean toRight, int block, int color, float foot) {
      Mesh m = this.solid;
      float s = Blocks.span();
      m.face(toRight ? 1.0F : -1.0F, 0.0F, 0.0F, color, Mesh.BLOCK, 0.0F);

      for (float z = z0; z > z1 + 1.0E-3F; z -= SLAB) {
         float far = Math.max(z1, z - SLAB);
         int shape = this.near((z + far) * 0.5F, false);
         float u = Blocks.u(block, shape);
         float v = Blocks.v(block, shape);
         float u1 = u + s * (z - far) / SLAB;

         for (float t = y1; t > y0 + 1.0E-3F; t -= SLAB) {
            float b = Math.max(y0, t - SLAB);
            int ct = dim(color, this.shade(t, y0, foot));
            int cb = dim(color, this.shade(b, y0, foot));
            float v1 = v + s * (t - b) / SLAB;
            m.color(ct);
            m.corner(x, t, z, u, v);
            m.color(cb);
            m.corner(x, b, z, u, v1);
            m.corner(x, b, far, u1, v1);
            m.color(ct);
            m.corner(x, t, far, u1, v);
         }
      }
   }

   /**
    * Quader aus Bloecken. Gezeichnet wird nur, was von der Kamera aus zu sehen ist.
    *
    * @param z0 Seite zur Kamera hin (groesser), z1 die ferne
    * @param foot Helligkeit ganz unten; unter 1 wirkt er wie auf den Boden gestellt
    */
   void box(float x0, float y0, float z0, float x1, float y1, float z1, int side, int top, int color, float foot) {
      if (this.eye.z > z0) {
         this.across(x0, x1, y0, y1, z0, true, side, color, foot);
      } else if (this.eye.z < z1) {
         this.across(x0, x1, y0, y1, z1, false, side, color, foot);
      }

      if (this.eye.x < x0) {
         this.along(z0, z1, y0, y1, x0, false, side, color, foot);
      } else if (this.eye.x > x1) {
         this.along(z0, z1, y0, y1, x1, true, side, color, foot);
      }

      if (this.eye.y > y1) {
         this.top(x0, z0, x1, z1, y1, top, color);
      } else if (this.eye.y < y0) {
         this.under(x0, z0, x1, z1, y0, top, color);
      }
   }

   /** Einfarbiger Quader, der selbst leuchtet. */
   void lamp(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
      Mesh m = this.solid;
      if (this.eye.z > z0) {
         m.face(0.0F, 0.0F, 1.0F, dim(color, 0.94F), Mesh.GLOW, 0.0F);
         m.corner(x0, y1, z0);
         m.corner(x0, y0, z0);
         m.corner(x1, y0, z0);
         m.corner(x1, y1, z0);
      } else if (this.eye.z < z1) {
         m.face(0.0F, 0.0F, -1.0F, dim(color, 0.94F), Mesh.GLOW, 0.0F);
         m.corner(x1, y1, z1);
         m.corner(x1, y0, z1);
         m.corner(x0, y0, z1);
         m.corner(x0, y1, z1);
      }

      if (this.eye.x < x0 || this.eye.x > x1) {
         float x = this.eye.x < x0 ? x0 : x1;
         m.face(this.eye.x < x0 ? -1.0F : 1.0F, 0.0F, 0.0F, dim(color, 0.78F), Mesh.GLOW, 0.0F);
         m.corner(x, y1, z1);
         m.corner(x, y0, z1);
         m.corner(x, y0, z0);
         m.corner(x, y1, z0);
      }

      if (this.eye.y > y1) {
         m.face(0.0F, 1.0F, 0.0F, color, Mesh.GLOW, 0.0F);
         m.corner(x0, y1, z1);
         m.corner(x0, y1, z0);
         m.corner(x1, y1, z0);
         m.corner(x1, y1, z1);
      }
   }

   /** Einfarbiger Quader im Licht der Welt. */
   void plain(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
      Mesh m = this.solid;
      if (this.eye.z > z0) {
         this.panel(x0, y0, x1, y1, z0, 1.0F, color, Mesh.COLOR);
      } else if (this.eye.z < z1) {
         this.panel(x0, y0, x1, y1, z1, -1.0F, color, Mesh.COLOR);
      }

      if (this.eye.x < x0) {
         this.pane(x0, z0, z1, y0, y1, -1.0F, color, Mesh.COLOR);
      } else if (this.eye.x > x1) {
         this.pane(x1, z0, z1, y0, y1, 1.0F, color, Mesh.COLOR);
      }

      if (this.eye.y > y1) {
         this.flat(x0, z0, x1, z1, y1, color, Mesh.COLOR);
      } else if (this.eye.y < y0) {
         m.face(0.0F, -1.0F, 0.0F, color, Mesh.COLOR, 0.0F);
         m.corner(x0, y0, z0);
         m.corner(x0, y0, z1);
         m.corner(x1, y0, z1);
         m.corner(x1, y0, z0);
      }
   }

   /** Waagerechtes Viereck in einer Farbe. */
   void flat(float x0, float z0, float x1, float z1, float y, int color, int kind) {
      Mesh m = this.solid;
      m.face(0.0F, 1.0F, 0.0F, color, kind, 0.0F);
      m.corner(x0, y, z1);
      m.corner(x0, y, z0);
      m.corner(x1, y, z0);
      m.corner(x1, y, z1);
   }

   /** Viereck quer zum Weg; {@code dir} = 1 schaut zur Kamera hinter dem Laeufer. */
   void panel(float x0, float y0, float x1, float y1, float z, float dir, int color, int kind) {
      Mesh m = this.solid;
      m.face(0.0F, 0.0F, dir, color, kind, 0.0F);
      m.corner(x0, y1, z);
      m.corner(x0, y0, z);
      m.corner(x1, y0, z);
      m.corner(x1, y1, z);
   }

   /** Viereck laengs zum Weg; {@code dir} = 1 schaut nach rechts. */
   void pane(float x, float z0, float z1, float y0, float y1, float dir, int color, int kind) {
      Mesh m = this.solid;
      m.face(dir, 0.0F, 0.0F, color, kind, 0.0F);
      m.corner(x, y1, z0);
      m.corner(x, y0, z0);
      m.corner(x, y0, z1);
      m.corner(x, y1, z1);
   }

   // ------------------------------------------------------------ Kristalle und Licht

   /** Kristall mit acht Flaechen, jede etwas anders hell. */
   void crystal(float x, float y, float z, float r, float h, float spin, int color) {
      Mesh m = this.solid;
      float px = x + (float)Math.cos(spin) * r;
      float pz = z + (float)Math.sin(spin) * r;

      for (int i = 1; i <= 4; i++) {
         double a = spin + i * Math.PI * 0.5;
         float nx = x + (float)Math.cos(a) * r;
         float nz = z + (float)Math.sin(a) * r;
         double middle = a - Math.PI * 0.25;
         // Licht von vorn links oben, fest zur Kamera
         float lit = (float)(Math.cos(middle) * -0.45 + Math.sin(middle) * 0.65);
         m.face(0.0F, 1.0F, 0.0F, dim(color, 0.92F + lit * 0.42F), Mesh.GLOW, 0.0F);
         m.corner(x, y + h, z);
         m.corner(px, y, pz);
         m.corner(nx, y, nz);
         m.corner(nx, y, nz);
         m.color(dim(color, 0.6F + lit * 0.34F));
         m.corner(x, y - h, z);
         m.corner(px, y, pz);
         m.corner(nx, y, nz);
         m.corner(nx, y, nz);
         px = nx;
         pz = nz;
      }
   }

   /** Weiches Licht, immer zur Kamera gedreht. */
   void halo(float x, float y, float z, float r, int color) {
      Mesh m = this.light;
      float rx = this.right.x * r;
      float ry = this.right.y * r;
      float rz = this.right.z * r;
      float ux = this.up.x * r;
      float uy = this.up.y * r;
      float uz = this.up.z * r;
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.HALO, 0.0F);
      m.corner(x - rx + ux, y - ry + uy, z - rz + uz, -1.0F, 1.0F);
      m.corner(x - rx - ux, y - ry - uy, z - rz - uz, -1.0F, -1.0F);
      m.corner(x + rx - ux, y + ry - uy, z + rz - uz, 1.0F, -1.0F);
      m.corner(x + rx + ux, y + ry + uy, z + rz + uz, 1.0F, 1.0F);
   }

   /** Weiches Licht auf einer Wand quer zum Weg. */
   void shine(float x, float y, float z, float r, int color) {
      Mesh m = this.light;
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.HALO, 0.0F);
      m.corner(x - r, y + r, z, -1.0F, 1.0F);
      m.corner(x - r, y - r, z, -1.0F, -1.0F);
      m.corner(x + r, y - r, z, 1.0F, -1.0F);
      m.corner(x + r, y + r, z, 1.0F, 1.0F);
   }

   /** Weicher Fleck auf dem Boden: Schatten (dark) oder Licht. */
   void pool(float x, float y, float z, float rx, float rz, int color, boolean dark) {
      Mesh m = this.light;
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.HALO, dark ? 1.0F : 0.0F);
      m.corner(x - rx, y, z - rz, -1.0F, -1.0F);
      m.corner(x - rx, y, z + rz, -1.0F, 1.0F);
      m.corner(x + rx, y, z + rz, 1.0F, 1.0F);
      m.corner(x + rx, y, z - rz, 1.0F, -1.0F);
   }

   /** Band zwischen zwei Punkten, zu den Raendern hin weich. */
   void band(float ax, float ay, float az, float aw, int ac, float bx, float by, float bz, float bw, int bc) {
      Mesh m = this.light;
      m.face(0.0F, 1.0F, 0.0F, ac, Mesh.HALO, 0.0F);
      m.corner(ax, ay + aw, az, 0.0F, 1.0F);
      m.corner(ax, ay - aw, az, 0.0F, -1.0F);
      m.color(bc);
      m.corner(bx, by - bw, bz, 0.0F, -1.0F);
      m.corner(bx, by + bw, bz, 0.0F, 1.0F);
   }

   /** Kleines Bild aus Wuerfeln, das sich um sich selbst dreht. */
   void voxels(String[] rows, Colors colors, float x, float y, float z, float size, float spin) {
      Mesh m = this.solid;
      m.push();
      m.pose.translate(x, y, z).rotateY(spin);
      float half = rows[0].length() * size * 0.5F;

      for (int j = 0; j < rows.length; j++) {
         for (int i = 0; i < rows[j].length(); i++) {
            int c = colors.of(rows[j].charAt(i));
            if (c != 0) {
               float vx = i * size - half;
               float vy = (rows.length - 1 - j) * size - rows.length * size * 0.5F;
               m.box(vx, vy, -size * 0.6F, vx + size, vy + size, size * 0.6F, c, Mesh.COLOR, 0.55F);
            }
         }
      }

      m.pop();
   }

   interface Colors {
      int of(char sign);
   }

   // ------------------------------------------------------------ Funken

   void spark(float x, float y, float z, float vx, float vy, float vz, float seconds, float size, float fall, int color) {
      Spark s = this.sparks[this.next];
      this.next = (this.next + 1) % this.sparks.length;
      s.x = x;
      s.y = y;
      s.z = z;
      s.vx = vx;
      s.vy = vy;
      s.vz = vz;
      s.left = s.full = seconds;
      s.size = size;
      s.fall = fall;
      s.color = color;
   }

   void burst(float x, float y, float z, int n, float force, float seconds, float size, float fall, int one, int two) {
      Random r = this.random;

      for (int i = 0; i < n; i++) {
         float a = r.nextFloat() * 6.2832F;
         float e = r.nextFloat() * 2.0F - 0.6F;
         float f = force * (0.35F + r.nextFloat() * 0.65F);
         this.spark(x, y, z, (float)Math.cos(a) * f, e * f, (float)Math.sin(a) * f, seconds * (0.6F + r.nextFloat() * 0.4F), size * (0.6F + r.nextFloat() * 0.6F), fall, r.nextBoolean() ? one : two);
      }
   }

   /** @param drift um so viel ist die Welt seit dem letzten Bild an der Kamera vorbeigezogen */
   void sparks(float dt, float driftX, float driftZ) {
      Mesh m = this.solid;

      for (Spark s : this.sparks) {
         if (s.left <= 0.0F) {
            continue;
         }

         s.left -= dt;
         s.vy -= s.fall * dt;
         s.x += s.vx * dt + driftX;
         s.y += s.vy * dt;
         s.z += s.vz * dt + driftZ;
         float k = Math.max(0.0F, s.left / s.full);
         float r = s.size * (0.35F + 0.65F * k);
         m.face(0.0F, 1.0F, 0.0F, s.color, Mesh.GLOW, 0.0F);
         float rx = this.right.x * r;
         float ry = this.right.y * r;
         float rz = this.right.z * r;
         float ux = this.up.x * r;
         float uy = this.up.y * r;
         float uz = this.up.z * r;
         m.corner(s.x - rx + ux, s.y - ry + uy, s.z - rz + uz);
         m.corner(s.x - rx - ux, s.y - ry - uy, s.z - rz - uz);
         m.corner(s.x + rx - ux, s.y + ry - uy, s.z + rz - uz);
         m.corner(s.x + rx + ux, s.y + ry + uy, s.z + rz + uz);
      }
   }

   void clearSparks() {
      for (Spark s : this.sparks) {
         s.left = 0.0F;
      }
   }
}
