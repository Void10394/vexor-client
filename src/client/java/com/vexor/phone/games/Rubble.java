package com.vexor.phone.games;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kleine Physik fuer Kisten und Kugeln in der Ebene: Stoesse, Reibung, Drehung, stabile Stapel. y zaehlt nach unten. Kommt ohne Bild
 * und ohne Minecraft aus, damit sich jedes Level im Voraus durchrechnen laesst.
 */
final class Rubble {
   static final float GRAVITY = 620.0F;
   private static final float STEP = 1.0F / 120.0F;
   private static final int ROUNDS = 10;

   static final class Body {
      int id;
      float x;
      float y;
      float a;
      float vx;
      float vy;
      float w;
      /** Halbe Breite und Hoehe; bei Kugeln ist r groesser als 0. */
      float hw;
      float hh;
      float r;
      float im;
      float ii;
      float friction = 0.62F;
      float bounce = 0.05F;
      int kind;
      float hp = 1.0F;
      float most = 1.0F;
      /** Staerkster Stoss seit der letzten Abfrage. */
      float hit;
      float pull = 1.0F;
      boolean gone;

      float reach() {
         return this.r > 0.0F ? this.r : (float)Math.hypot(this.hw, this.hh);
      }

      float speed() {
         return (float)Math.hypot(this.vx, this.vy) + Math.abs(this.w) * 12.0F;
      }
   }

   private static final class Contact {
      Body a;
      Body b;
      float px;
      float py;
      float nx;
      float ny;
      float depth;
      float pn;
      float pt;
      float mn;
      float mt;
      float bias;
      float back;
      long key;
   }

   final List<Body> bodies = new ArrayList<>();
   private List<Contact> contacts = new ArrayList<>();
   private Map<Long, float[]> memory = new HashMap<>();
   private int ids;
   private float rest;

   Body box(float x, float y, float w, float h, float density) {
      Body b = new Body();
      b.x = x;
      b.y = y;
      b.hw = w * 0.5F;
      b.hh = h * 0.5F;
      if (density > 0.0F) {
         float m = w * h * density * 0.01F;
         b.im = 1.0F / m;
         b.ii = 12.0F / (m * (w * w + h * h));
      }

      return this.add(b);
   }

   Body ball(float x, float y, float r, float density) {
      Body b = new Body();
      b.x = x;
      b.y = y;
      b.r = r;
      float m = (float)Math.PI * r * r * density * 0.01F;
      b.im = 1.0F / m;
      b.ii = 2.0F / (m * r * r);
      return this.add(b);
   }

   private Body add(Body b) {
      b.id = ++this.ids;
      this.bodies.add(b);
      return b;
   }

   void step(float dt) {
      this.rest = Math.min(0.1F, this.rest + dt);
      while (this.rest >= STEP) {
         this.rest -= STEP;
         this.once();
      }
   }

   private void once() {
      this.bodies.removeIf(b -> b.gone);
      for (Body b : this.bodies) {
         if (b.im > 0.0F) {
            b.vy += GRAVITY * b.pull * STEP;
            b.w *= b.r > 0.0F ? 0.992F : 0.998F;
         }
      }

      this.contacts.clear();
      int n = this.bodies.size();
      for (int i = 0; i < n; i++) {
         Body a = this.bodies.get(i);
         for (int j = i + 1; j < n; j++) {
            Body b = this.bodies.get(j);
            if (a.im + b.im == 0.0F) {
               continue;
            }

            if (a.im > 0.0F && b.im > 0.0F) {
               float far = a.reach() + b.reach();
               float dx = b.x - a.x;
               float dy = b.y - a.y;
               if (dx * dx + dy * dy > far * far) {
                  continue;
               }
            }

            if (a.r > 0.0F && b.r > 0.0F) {
               this.balls(a, b);
            } else if (a.r > 0.0F) {
               this.mixed(b, a);
            } else if (b.r > 0.0F) {
               this.mixed(a, b);
            } else {
               this.boxes(a, b);
            }
         }
      }

      for (Contact c : this.contacts) {
         this.prepare(c);
      }

      for (int k = 0; k < ROUNDS; k++) {
         for (Contact c : this.contacts) {
            solve(c);
         }
      }

      this.memory.clear();
      for (Contact c : this.contacts) {
         this.memory.put(c.key, new float[]{c.pn, c.pt});
      }

      for (Body b : this.bodies) {
         if (b.im > 0.0F) {
            // Fast stehende Stuecke kommen ganz zur Ruhe, sonst kriechen hohe Tuerme.
            if (Math.abs(b.vx) + Math.abs(b.vy) < 5.0F && Math.abs(b.w) < 0.05F) {
               b.vx *= 0.9F;
               b.vy *= 0.9F;
               b.w *= 0.9F;
            }

            b.x += b.vx * STEP;
            b.y += b.vy * STEP;
            b.a += b.w * STEP;
         }
      }
   }

   // ------------------------------------------------------------ Beruehrungen suchen

   private void touch(Body a, Body b, float px, float py, float nx, float ny, float depth, int feature) {
      Contact c = new Contact();
      c.a = a;
      c.b = b;
      c.px = px;
      c.py = py;
      c.nx = nx;
      c.ny = ny;
      c.depth = depth;
      c.key = (long)a.id << 34 | (long)b.id << 4 | feature;
      this.contacts.add(c);
   }

   private void balls(Body a, Body b) {
      float dx = b.x - a.x;
      float dy = b.y - a.y;
      float d = (float)Math.sqrt(dx * dx + dy * dy);
      float depth = a.r + b.r - d;
      if (depth > 0.0F) {
         float nx = d > 0.001F ? dx / d : 0.0F;
         float ny = d > 0.001F ? dy / d : 1.0F;
         this.touch(a, b, a.x + nx * a.r, a.y + ny * a.r, nx, ny, depth, 0);
      }
   }

   private void mixed(Body box, Body ball) {
      float c = (float)Math.cos(box.a);
      float s = (float)Math.sin(box.a);
      float dx = ball.x - box.x;
      float dy = ball.y - box.y;
      float lx = dx * c + dy * s;
      float ly = -dx * s + dy * c;
      float qx = Math.max(-box.hw, Math.min(box.hw, lx));
      float qy = Math.max(-box.hh, Math.min(box.hh, ly));
      float nx;
      float ny;
      float depth;
      if (qx == lx && qy == ly) {
         float ox = box.hw - Math.abs(lx);
         float oy = box.hh - Math.abs(ly);
         if (ox < oy) {
            nx = Math.signum(lx);
            ny = 0.0F;
            depth = ox + ball.r;
         } else {
            nx = 0.0F;
            ny = ly < 0.0F ? -1.0F : 1.0F;
            depth = oy + ball.r;
         }
      } else {
         float ex = lx - qx;
         float ey = ly - qy;
         float d = (float)Math.sqrt(ex * ex + ey * ey);
         depth = ball.r - d;
         if (depth <= 0.0F) {
            return;
         }

         nx = ex / d;
         ny = ey / d;
      }

      float wx = nx * c - ny * s;
      float wy = nx * s + ny * c;
      this.touch(box, ball, ball.x - wx * ball.r, ball.y - wy * ball.r, wx, wy, depth, 0);
   }

   private final float[] pa = new float[8];
   private final float[] pb = new float[8];

   private static void corners(Body b, float[] out) {
      float c = (float)Math.cos(b.a);
      float s = (float)Math.sin(b.a);
      for (int i = 0; i < 4; i++) {
         float x = i == 0 || i == 3 ? -b.hw : b.hw;
         float y = i < 2 ? -b.hh : b.hh;
         out[i * 2] = b.x + x * c - y * s;
         out[i * 2 + 1] = b.y + x * s + y * c;
      }
   }

   /** Aussenrichtung der Seite i: oben, rechts, unten, links. */
   private static float normalX(Body b, int i) {
      return switch (i) {
         case 0 -> (float)Math.sin(b.a);
         case 1 -> (float)Math.cos(b.a);
         case 2 -> -(float)Math.sin(b.a);
         default -> -(float)Math.cos(b.a);
      };
   }

   private static float normalY(Body b, int i) {
      return switch (i) {
         case 0 -> -(float)Math.cos(b.a);
         case 1 -> (float)Math.sin(b.a);
         case 2 -> (float)Math.cos(b.a);
         default -> -(float)Math.sin(b.a);
      };
   }

   /** @return {Seite, Abstand} der Seite von a, an der b am wenigsten tief steckt */
   private static float[] widest(Body a, float[] va, float[] vb) {
      float best = Float.NEGATIVE_INFINITY;
      int side = 0;
      for (int i = 0; i < 4; i++) {
         float nx = normalX(a, i);
         float ny = normalY(a, i);
         float low = Float.POSITIVE_INFINITY;
         for (int k = 0; k < 4; k++) {
            low = Math.min(low, (vb[k * 2] - va[i * 2]) * nx + (vb[k * 2 + 1] - va[i * 2 + 1]) * ny);
         }

         if (low > best) {
            best = low;
            side = i;
         }
      }

      return new float[]{side, best};
   }

   private void boxes(Body a, Body b) {
      corners(a, this.pa);
      corners(b, this.pb);
      float[] fa = widest(a, this.pa, this.pb);
      if (fa[1] > 0.0F) {
         return;
      }

      float[] fb = widest(b, this.pb, this.pa);
      if (fb[1] > 0.0F) {
         return;
      }

      boolean flip = fb[1] > fa[1] * 0.95F + 0.15F;
      Body ref = flip ? b : a;
      Body in = flip ? a : b;
      float[] vr = flip ? this.pb : this.pa;
      float[] vi = flip ? this.pa : this.pb;
      int side = (int)(flip ? fb[0] : fa[0]);
      float nx = normalX(ref, side);
      float ny = normalY(ref, side);
      int other = 0;
      float least = Float.POSITIVE_INFINITY;
      for (int i = 0; i < 4; i++) {
         float d = normalX(in, i) * nx + normalY(in, i) * ny;
         if (d < least) {
            least = d;
            other = i;
         }
      }

      float x0 = vi[other * 2];
      float y0 = vi[other * 2 + 1];
      float x1 = vi[(other + 1) % 4 * 2];
      float y1 = vi[(other + 1) % 4 * 2 + 1];
      float rx = vr[side * 2];
      float ry = vr[side * 2 + 1];
      float tx = -ny;
      float ty = nx;
      float len = side % 2 == 0 ? ref.hw * 2.0F : ref.hh * 2.0F;
      float s0 = (x0 - rx) * tx + (y0 - ry) * ty;
      float s1 = (x1 - rx) * tx + (y1 - ry) * ty;
      for (int i = 0; i < 2; i++) {
         float s = i == 0 ? s0 : s1;
         float t = s1 == s0 ? i : (Math.max(0.0F, Math.min(len, s)) - s0) / (s1 - s0);
         if (t < 0.0F || t > 1.0F) {
            continue;
         }

         float px = x0 + (x1 - x0) * t;
         float py = y0 + (y1 - y0) * t;
         float depth = -((px - rx) * nx + (py - ry) * ny);
         if (depth >= -0.4F) {
            this.touch(a, b, px, py, flip ? -nx : nx, flip ? -ny : ny, depth, i | (flip ? 2 : 0) | side << 2 & 12);
         }
      }
   }

   // ------------------------------------------------------------ Aufloesen

   private void prepare(Contact c) {
      Body a = c.a;
      Body b = c.b;
      float ax = c.px - a.x;
      float ay = c.py - a.y;
      float bx = c.px - b.x;
      float by = c.py - b.y;
      float an = ax * c.ny - ay * c.nx;
      float bn = bx * c.ny - by * c.nx;
      c.mn = 1.0F / (a.im + b.im + a.ii * an * an + b.ii * bn * bn);
      float at = ax * c.nx + ay * c.ny;
      float bt = bx * c.nx + by * c.ny;
      c.mt = 1.0F / (a.im + b.im + a.ii * at * at + b.ii * bt * bt);
      c.bias = 0.18F / STEP * Math.max(0.0F, Math.min(6.0F, c.depth - 0.25F));
      float vn = (b.vx - b.w * by - a.vx + a.w * ay) * c.nx + (b.vy + b.w * bx - a.vy - a.w * ax) * c.ny;
      c.back = vn < -60.0F ? -vn * Math.max(a.bounce, b.bounce) : 0.0F;
      if (vn < -55.0F) {
         float power = (-vn - 55.0F) / (a.im + b.im);
         a.hit = Math.max(a.hit, power);
         b.hit = Math.max(b.hit, power);
      }

      float[] old = this.memory.get(c.key);
      if (old != null) {
         c.pn = old[0];
         c.pt = old[1];
         push(c, c.nx * c.pn - c.ny * c.pt, c.ny * c.pn + c.nx * c.pt);
      }
   }

   private static void push(Contact c, float ix, float iy) {
      Body a = c.a;
      Body b = c.b;
      a.vx -= ix * a.im;
      a.vy -= iy * a.im;
      a.w -= ((c.px - a.x) * iy - (c.py - a.y) * ix) * a.ii;
      b.vx += ix * b.im;
      b.vy += iy * b.im;
      b.w += ((c.px - b.x) * iy - (c.py - b.y) * ix) * b.ii;
   }

   private static void solve(Contact c) {
      Body a = c.a;
      Body b = c.b;
      float ax = c.px - a.x;
      float ay = c.py - a.y;
      float bx = c.px - b.x;
      float by = c.py - b.y;
      float dx = b.vx - b.w * by - a.vx + a.w * ay;
      float dy = b.vy + b.w * bx - a.vy - a.w * ax;
      float vn = dx * c.nx + dy * c.ny;
      float old = c.pn;
      c.pn = Math.max(0.0F, old + (Math.max(c.bias, c.back) - vn) * c.mn);
      float p = c.pn - old;
      push(c, c.nx * p, c.ny * p);
      dx = b.vx - b.w * by - a.vx + a.w * ay;
      dy = b.vy + b.w * bx - a.vy - a.w * ax;
      float vt = -dx * c.ny + dy * c.nx;
      float most = (float)Math.sqrt(a.friction * b.friction) * c.pn;
      old = c.pt;
      c.pt = Math.max(-most, Math.min(most, old - vt * c.mt));
      p = c.pt - old;
      push(c, -c.ny * p, c.nx * p);
   }
}
