package com.vexor.phone.games;

import com.vexor.phone.Me;
import com.vexor.phone.gfx.Figure;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Tex;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Buehne fuer Spiele, die in der Ebene gerechnet werden: {@link #S} Punkte des Handybildschirms sind eine Einheit, und was bei
 * z = 0 steht, liegt genau dort, wo die Regeln es haben. Die Kamera darf sich verschieben, ohne dass diese Ebene mitwandert.
 */
class Front extends Stage {
   static final float S = 32.5F;
   private final float wide;
   private final float high;
   private final Figure figure = new Figure();

   Front(String label, float wide, float high) {
      super(label);
      this.wide = wide;
      this.high = high;
   }

   static float units(float points) {
      return points / S;
   }

   float x(float points) {
      return (points - this.wide * 0.5F) / S;
   }

   float y(float points) {
      return (this.high * 0.5F - points) / S;
   }

   /** @param fov kleiner = weniger Tiefe; ex, ey verschieben das Auge, damit man Seiten und Oberseiten sieht */
   void look(float fov, float ex, float ey) {
      this.fov = fov;
      float d = this.high / S * 0.5F / (float)Math.tan(Math.toRadians(fov * 0.5F));
      this.eye.set(ex, ey, d);
      this.target.set(ex, ey, 0.0F);
      this.slideX = ex / d;
      this.slideY = ey / d;
      this.detail = 15.0F / d;
      this.begin();
   }

   Tex end(World light, float fogFrom, float fogTo) {
      return this.end(light, light, 0.0F, this.eye.z + fogFrom, this.eye.z + fogTo, this.wide, this.high);
   }

   // ------------------------------------------------------------ Koerper in der Lage, die das Netz gerade hat

   /**
    * Quader mit Bloecken, in der Mitte des Ursprungs.
    *
    * @param per so viele Einheiten ist ein Block gross
    */
   void brick(float hw, float hh, float hd, float per, int front, int side, int top, int color) {
      this.sheet(-hw, hh, hd, 1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, hw * 2.0F, hh * 2.0F, 0.0F, 0.0F, 1.0F, per, front, color);
      this.sheet(hw, hh, -hd, -1.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, hw * 2.0F, hh * 2.0F, 0.0F, 0.0F, -1.0F, per, front, color);
      this.sheet(-hw, hh, -hd, 0.0F, 0.0F, 1.0F, 0.0F, -1.0F, 0.0F, hd * 2.0F, hh * 2.0F, -1.0F, 0.0F, 0.0F, per, side, color);
      this.sheet(hw, hh, hd, 0.0F, 0.0F, -1.0F, 0.0F, -1.0F, 0.0F, hd * 2.0F, hh * 2.0F, 1.0F, 0.0F, 0.0F, per, side, color);
      this.sheet(-hw, hh, -hd, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, hw * 2.0F, hd * 2.0F, 0.0F, 1.0F, 0.0F, per, top, color);
      this.sheet(-hw, -hh, hd, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, hw * 2.0F, hd * 2.0F, 0.0F, -1.0F, 0.0F, per, top, color);
   }

   /** Flaeche ab einer Ecke, entlang zweier Richtungen mit Bloecken belegt. */
   void sheet(float x, float y, float z, float ax, float ay, float az, float bx, float by, float bz, float la, float lb, float nx, float ny, float nz, float per, int block, int color) {
      Mesh m = this.solid;
      float u = Blocks.u(block, 0);
      float v = Blocks.v(block, 0);
      float half = Blocks.span() * 0.5F;
      m.face(nx, ny, nz, color, Mesh.BLOCK, 0.0F);
      float step = per * 2.0F;
      for (float b = 0.0F; b < lb - 1.0E-3F; b += step) {
         float b1 = Math.min(lb, b + step);
         float v1 = v + half * (b1 - b) / per;
         for (float a = 0.0F; a < la - 1.0E-3F; a += step) {
            float a1 = Math.min(la, a + step);
            float u1 = u + half * (a1 - a) / per;
            m.corner(x + ax * a + bx * b, y + ay * a + by * b, z + az * a + bz * b, u, v);
            m.corner(x + ax * a + bx * b1, y + ay * a + by * b1, z + az * a + bz * b1, u, v1);
            m.corner(x + ax * a1 + bx * b1, y + ay * a1 + by * b1, z + az * a1 + bz * b1, u1, v1);
            m.corner(x + ax * a1 + bx * b, y + ay * a1 + by * b, z + az * a1 + bz * b, u1, v);
         }
      }
   }

   /** Kugel um den Ursprung. */
   void ball(float r, int color, int kind, float param) {
      turned(this.solid, 18, color, kind, param, new float[][]{
         {0.0F, r}, {0.38F * r, 0.92F * r}, {0.71F * r, 0.71F * r}, {0.92F * r, 0.38F * r}, {r, 0.0F}, {0.92F * r, -0.38F * r}, {0.71F * r, -0.71F * r}, {0.38F * r, -0.92F * r}, {0.0F, -r}
      });
   }

   /**
    * Gedrechselter Koerper um die Hochachse mit weichen Rundungen.
    *
    * @param line Umriss von oben nach unten: Halbmesser und Hoehe; zwei gleiche Punkte hintereinander machen eine Kante
    */
   static void turned(Mesh m, int parts, int color, int kind, float param, float[][] line) {
      int n = line.length;
      for (int i = 0; i < n - 1; i++) {
         float[] a = line[i];
         float[] b = line[i + 1];
         if (Math.abs(a[0] - b[0]) < 1.0E-5F && Math.abs(a[1] - b[1]) < 1.0E-5F) {
            continue;
         }

         float[] na = slope(line, i, true);
         float[] nb = slope(line, i + 1, false);
         m.face(0.0F, 1.0F, 0.0F, color, kind, param);
         for (int p = 0; p < parts; p++) {
            double w0 = Math.PI * 2.0 * p / parts;
            double w1 = Math.PI * 2.0 * (p + 1) / parts;
            float c0 = (float)Math.cos(w0);
            float s0 = (float)Math.sin(w0);
            float c1 = (float)Math.cos(w1);
            float s1 = (float)Math.sin(w1);
            m.normal(c0 * na[0], na[1], s0 * na[0]);
            m.corner(c0 * a[0], a[1], s0 * a[0]);
            m.normal(c0 * nb[0], nb[1], s0 * nb[0]);
            m.corner(c0 * b[0], b[1], s0 * b[0]);
            m.normal(c1 * nb[0], nb[1], s1 * nb[0]);
            m.corner(c1 * b[0], b[1], s1 * b[0]);
            m.normal(c1 * na[0], na[1], s1 * na[0]);
            m.corner(c1 * a[0], a[1], s1 * a[0]);
         }
      }
   }

   /** Richtung nach aussen an Punkt i: gemittelt ueber beide Nachbarstuecke, ausser an einer Kante. */
   private static float[] slope(float[][] line, int i, boolean down) {
      float x = 0.0F;
      float y = 0.0F;
      for (int k = -1; k <= 0; k++) {
         int at = i + k;
         if (at < 0 || at + 1 >= line.length) {
            continue;
         }

         float dx = line[at + 1][0] - line[at][0];
         float dy = line[at + 1][1] - line[at][1];
         float len = (float)Math.hypot(dx, dy);
         if (len < 1.0E-5F) {
            // Doppelter Punkt: nur das eigene Stueck zaehlt.
            return down ? alone(line, i) : alone(line, i - 1);
         }

         x += -dy / len;
         y += dx / len;
      }

      float len = Math.max(1.0E-5F, (float)Math.hypot(x, y));
      return new float[]{x / len, y / len};
   }

   private static float[] alone(float[][] line, int at) {
      float dx = line[at + 1][0] - line[at][0];
      float dy = line[at + 1][1] - line[at][1];
      float len = Math.max(1.0E-5F, (float)Math.hypot(dx, dy));
      return new float[]{-dy / len, dx / len};
   }

   // ------------------------------------------------------------ Der eigene Skin

   Figure rest() {
      return this.figure.rest();
   }

   /** Der Spieler mit den Fuessen auf einem Punkt des Bildschirms; die Haltung steht vorher in {@link #rest}. */
   void player(float px, float py, float z, float tall, float yaw, float lean, float wide, float flat) {
      PlayerSkin skin = Me.skin();
      Tex face = Me.texture(skin);
      if (face == null) {
         return;
      }

      float size = tall / S / 32.0F;
      Mesh m = this.solid;
      m.push();
      m.pose.translate(this.x(px), this.y(py), z).rotateZ((float)Math.toRadians(-lean)).rotateY((float)Math.toRadians(yaw)).scale(size * wide, size * flat, size * wide);
      this.figure.draw(m, face, Me.slim(skin));
      m.pop();
      m.texture(Blocks.texture());
   }
}
