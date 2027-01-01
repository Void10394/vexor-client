package com.vexor.phone.games;

import com.vexor.phone.Me;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Figure;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Ui;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Zeichnet VOIDWAY: Gleise und schwebende Strasse, was darauf liegt, und den Spieler mit seinem eigenen Skin.
 *
 * Der Laeufer steht dabei immer bei z = 0 und die Strecke zieht unter ihm durch; vorwaerts ist hier -z.
 */
final class Road extends Rails {
   static final float SIZE = 1.86F / 32.0F;
   static final String[][] ITEMS = {
      {"WW...WW", "WW...WW", "RR...RR", "RR...RR", "RRR.RRR", ".RRRRR.", "..RRR.."},
      {"BBBBBBB", "BLLLWWB", "BLLLWWB", "BLLLWWB", ".BLLWB.", "..BLB..", "...B..."},
      {"...Y...", "...Y...", "YYYYYYY", ".YYYYY.", "..YYY..", ".YY.YY.", ".Y...Y."},
      {"W.....W", "WW...WW", "WWW.WWW", "WWWPWWW", ".WWPWW.", "..WPW..", "...P..."},
      {"WWWWWWW", ".GGGG..", "...GGG.", ".GGGG..", "...GGG.", ".GGGG..", "WWWWWWW"}
   };
   static final int[] ITEM_COLORS = {0xFFFF5C7A, 0xFF5AB0FF, 0xFFFFCE4A, 0xFFC9A5FF, 0xFF6FE08A};
   private static final int GOLD = 0xFFFFC63A;
   private static final float KERB = 2.56F;
   private static final int TRAIL = 22;
   private final Figure figure = new Figure();
   private final float[] trailX = new float[TRAIL];
   private final float[] trailY = new float[TRAIL];
   private final double[] trailZ = new double[TRAIL];
   private int trailAt;
   private double trailLast;
   private double zBefore;
   private float phase;
   private float bank;
   private float camY;
   private float camX;
   private float shake;
   private float wake;
   private float drizzle;
   /** 0 = Nox ist weit weg, 1 = er greift nach dem Laeufer. */
   private float hunt;
   private float noxX;

   Road() {
      super("voidway");
   }

   static int color(char c) {
      return switch (c) {
         case 'W' -> 0xFFF4F6FF;
         case 'R' -> 0xFFFF4F6E;
         case 'B' -> 0xFF2E7BFF;
         case 'L' -> 0xFF7CC4FF;
         case 'Y' -> 0xFFFFC93A;
         case 'P' -> 0xFFB48CFF;
         case 'G' -> 0xFF4FD071;
         default -> 0;
      };
   }

   void reset(Run run) {
      this.zBefore = run.z;
      this.trailLast = run.z;
      this.camX = run.x;
      this.camY = 0.0F;
      this.shake = 0.0F;
      this.hunt = 0.0F;
      this.noxX = run.x + 0.62F;
      this.clearSparks();

      for (int i = 0; i < TRAIL; i++) {
         this.trailX[i] = run.x;
         this.trailY[i] = run.y;
         this.trailZ[i] = run.z;
      }
   }

   void shake(float by) {
      this.shake = Math.max(this.shake, by);
   }

   /**
    * @param behind 0 = die Kamera schaut dem Spieler ins Gesicht (Startseite), 1 = sie laeuft hinter ihm her
    * @param playing laeuft er, oder steht er und wartet?
    */
   Tex draw(Run run, float behind, boolean playing, float dt, Trail trail) {
      this.time = (this.time + dt) % 3600.0F;
      float t = Ui.ease(behind);
      this.portrait = 1.0F - t;
      this.camera(run, t, dt);
      this.begin();
      float drift = (float)(run.z - this.zBefore);
      this.zBefore = run.z;
      float lo = t < 0.999F ? -72.0F : -7.0F;
      float hi = t > 0.001F ? 86.0F : 6.0F;
      this.land(run, lo, hi);
      this.floor(run, lo, hi);
      this.sides(run, lo, hi);
      if (playing) {
         this.things(run);
         this.shards(run);
         this.powers(run);
      }

      this.runner(run, playing, dt, t);
      this.nox(run, playing, dt, t);
      this.trail(run, playing, trail);
      this.effects(run, playing, dt, t);
      this.sparks(dt, 0.0F, drift);
      this.shake *= (float)Math.exp(-dt * 6.0F);
      int now = Math.max(0, run.world());
      float k = now == 0 ? 1.0F : Ui.ease((float)(run.z % Run.WORLD) / 20.0F);
      World a = World.at(Math.max(0, now - 1));
      float from = mix(26.0F, 34.0F, t);
      return this.end(a, World.at(now), k, from, mix(68.0F, 82.0F, t), Canvas.W, Canvas.H);
   }

   /** Der Himmel gehoert vor das Bild von {@link #draw}. */
   void sky(Canvas c, Run run) {
      int now = Math.max(0, run.world());
      float k = Ui.ease((float)(run.z % Run.WORLD) / 20.0F);
      float drift = -this.camX * 16.0F + (this.eye.z < 0.0F ? -40.0F : 0.0F);
      float horizon = this.horizon();
      if (now > 0 && k < 1.0F) {
         World.at(now - 1).draw(c, this.time, horizon, drift, true);
         c.push();
         c.alpha(k);
         World.at(now).draw(c, this.time, horizon, drift, true);
         c.pop();
      } else {
         World.at(now).draw(c, this.time, horizon, drift, true);
      }
   }

   private void camera(Run run, float t, float dt) {
      float follow = 1.0F - (float)Math.exp(-dt * 9.0F);
      float ground = run.flying() ? run.y : Math.max(0.0F, run.fell ? 0.0F : run.y);
      this.camY += ((run.ground || run.flying() ? ground : ground * 0.55F) - this.camY) * (1.0F - (float)Math.exp(-dt * 5.5F));
      this.camX += (run.x - this.camX) * follow;
      double angle = mix(0.44F, (float)Math.PI, t);
      float far = mix(4.75F, 5.5F, t);
      // Erst wenn die Kamera fast hinter ihm ist, schaut sie nach vorn; vorher bleibt er in der Mitte.
      float ahead = t * t * t * t;
      float quick = (run.speed() - 12.5F) / 15.0F;
      float sx = (float)Math.sin(this.time * 61.0F) * this.shake * 0.16F;
      float sy = (float)Math.sin(this.time * 47.0F + 1.0F) * this.shake * 0.16F;
      float cx = this.camX * mix(1.0F, 0.64F, t);
      this.eye.set(cx + (float)Math.sin(angle) * far + sx, mix(1.25F, 3.65F, t) + this.camY * 0.82F + sy, -(float)Math.cos(angle) * far);
      this.target.set(mix(this.camX, this.camX * 0.74F, t) + sx, mix(1.02F, 1.0F, t) + this.camY * 0.72F, -4.9F * ahead);
      this.fov = mix(45.0F, 71.0F + quick * 5.0F, t);
   }


   // ------------------------------------------------------------ Strasse

   private void floor(Run run, float lo, float hi) {
      int first = (int)Math.floor((run.z + lo) / SLAB);
      int last = (int)Math.floor((run.z + hi) / SLAB);
      double half = SLAB * 0.5;

      for (int i = last; i >= first; i--) {
         double at = i * (double)SLAB;
         World w = world(at);
         if (w.rails) {
            continue;
         }

         float z0 = (float)(run.z - at);
         float z1 = z0 - SLAB + 0.07F;
         float mid = (z0 + z1) * 0.5F;

         for (int l = 0; l < 3; l++) {
            if (run.hole(at + half, l)) {
               continue;
            }

            int h = hash(i * 5 + l);
            boolean mark = h % 11 == 0;
            float x0 = Run.lane(l) - 0.81F;
            float x1 = x0 + 1.62F;
            int tone = dim(0xFFFFFFFF, 0.86F + part(h, 1) * 0.18F);
            this.top(x0, z0, x1, z1, 0.0F, mark ? w.floorMark : w.floor, tone);
            boolean open = run.hole(at - half, l);
            if (open && this.eye.z > z0) {
               this.across(x0, x1, -0.75F, 0.0F, z0, true, w.floor, 0xFFB0B0B0, 0.35F);
               this.lamp(x0, -0.04F, z0 + 0.03F, x1, 0.02F, z0 - 0.05F, w.accent);
            }

            if (run.hole(at + half + SLAB, l)) {
               this.lamp(x0, -0.03F, z1 + 0.09F, x1, 0.025F, z1, w.accent);
            }

            if (l > 0 && run.hole(at + half, l - 1) && this.eye.x < x0) {
               this.along(z0, z1, -0.6F, 0.0F, x0, false, w.floor, 0xFFB0B0B0, 0.35F);
            }

            if (l < 2 && run.hole(at + half, l + 1) && this.eye.x > x1) {
               this.along(z0, z1, -0.6F, 0.0F, x1, true, w.floor, 0xFFB0B0B0, 0.35F);
            }
         }

         // Bordstein mit Lichtkante; er traegt den Weg auch ueber die Luecken.
         for (int side = -1; side <= 1; side += 2) {
            float a = side < 0 ? -KERB - 0.36F : KERB;
            this.box(a, -0.42F, z0, a + 0.36F, 0.24F, z0 - SLAB, w.curb, w.curb, 0xFFEDEDED, 0.75F);
         }

         if (i % 2 == 0) {
            float len = SLAB * 2.0F;
            this.lamp(-KERB - 0.05F, 0.24F, z0 + SLAB, -KERB, 0.285F, z0 + SLAB - len, w.accent);
            this.lamp(KERB, 0.24F, z0 + SLAB, KERB + 0.05F, 0.285F, z0 + SLAB - len, w.accent);
         }

         if (i % 8 == 0) {
            for (int side = -1; side <= 1; side += 2) {
               float x = side * (KERB + 0.18F);
               this.box(x - 0.07F, 0.24F, mid + 0.07F, x + 0.07F, 1.25F, mid - 0.07F, w.towerTop, w.towerTop, 0xFFFFFFFF, 0.7F);
               this.lamp(x - 0.15F, 1.25F, mid + 0.15F, x + 0.15F, 1.55F, mid - 0.15F, side < 0 ? w.accent : w.accent2);
               this.halo(x, 1.4F, mid, 0.85F, Look.alpha(side < 0 ? w.accent : w.accent2, 0.42F));
            }
         }
      }

      // Tore zwischen den Welten
      for (int k = Math.max(1, (int)Math.floor((run.z + lo) / Run.WORLD)); k * Run.WORLD < run.z + hi; k++) {
         this.portal((float)(run.z - k * (double)Run.WORLD), World.at(k));
      }
   }

   private void portal(float z, World w) {
      if (Math.abs(z - this.eye.z) < 0.8F) {
         return;
      }

      for (int side = -1; side <= 1; side += 2) {
         float x = side * 3.45F;
         this.box(x - 0.5F, -2.0F, z + 0.5F, x + 0.5F, 9.4F, z - 0.5F, w.tower, w.towerTop, 0xFFFFFFFF, 0.6F);
         float in = side < 0 ? x + 0.5F : x - 0.5F;
         this.lamp(Math.min(in, in - side * 0.07F), 0.0F, z + 0.3F, Math.max(in, in - side * 0.07F), 8.6F, z - 0.3F, w.accent);
      }

      // Hoch genug, dass auch jemand mit Fluegeln darunter durchpasst
      this.box(-3.95F, 8.6F, z + 0.5F, 3.95F, 9.8F, z - 0.5F, w.tower, w.towerTop, 0xFFFFFFFF, 1.0F);
      this.lamp(-2.95F, 8.53F, z + 0.3F, 2.95F, 8.6F, z - 0.3F, w.accent);
      float pulse = 0.27F + 0.06F * (float)Math.sin(this.time * 3.0F);
      Mesh m = this.light;
      m.face(0.0F, 0.0F, 1.0F, Look.alpha(w.accent, pulse), Mesh.HALO, 0.0F);
      m.corner(-2.9F, 8.6F, z, -0.62F, 0.62F);
      m.corner(-2.9F, 0.0F, z, -0.62F, -0.62F);
      m.corner(2.9F, 0.0F, z, 0.62F, -0.62F);
      m.corner(2.9F, 8.6F, z, 0.62F, 0.62F);
   }

   // ------------------------------------------------------------ Landschaft

   private void sides(Run run, float lo, float hi) {
      int first = (int)Math.floor((run.z + lo) / 8.0);
      int last = (int)Math.floor((run.z + hi) / 8.0);

      for (int i = last; i >= first; i--) {
         for (int side = -1; side <= 1; side += 2) {
            int h = hash(i * 2 + (side + 1) / 2 + 31);
            double at = i * 8.0 + part(h, 1) * 6.0;
            if (!world(at).rails) {
               this.debris(h, side, (float)(run.z - at), world(at), i);
            }
         }
      }
   }

   private void debris(int h, int side, float z, World w, int cell) {
      float r = part(h, 2);
      float q = part(h, 3);
      float bob = (float)Math.sin(this.time * 0.7F + h % 17) * 0.18F;
      switch (h % 7) {
         case 0, 1, 2 -> {
            // Schwebende Insel
            float s = 1.5F + r * 1.5F;
            float x = side * (6.4F + q * 9.0F + s * 0.5F);
            float y = -4.5F + part(h, 4) * 7.0F + bob;
            this.box(x - s, y - 0.8F, z + s, x + s, y, z - s, w.isleTop, w.isleTop, 0xFFFFFFFF, 0.72F);
            this.box(x - s * 0.72F, y - 1.9F, z + s * 0.72F, x + s * 0.72F, y - 0.8F, z - s * 0.72F, w.isle, w.isle, 0xFFD8D8D8, 0.6F);
            this.box(x - s * 0.36F, y - 3.0F, z + s * 0.36F, x + s * 0.36F, y - 1.9F, z - s * 0.36F, w.isle, w.isle, 0xFFB8B8B8, 0.5F);
            if (h % 2 == 0) {
               float cx = x + (part(h, 5) - 0.5F) * s;
               this.crystal(cx, y + 0.55F, z, 0.24F, 0.75F, h % 6, w.accent);
               this.crystal(cx + 0.45F, y + 0.3F, z + 0.2F, 0.16F, 0.45F, h % 5, w.accent2);
               this.halo(cx, y + 0.6F, z, 1.5F, Look.alpha(w.accent, 0.3F));
            } else {
               float cx = x + (part(h, 5) - 0.5F) * s * 0.8F;
               this.box(cx - 0.16F, y, z + 0.16F, cx + 0.16F, y + 1.1F, z - 0.16F, w.tower, w.towerTop, 0xFFFFFFFF, 0.8F);
               this.box(cx - 0.75F, y + 1.1F, z + 0.75F, cx + 0.75F, y + 2.2F, z - 0.75F, w.gate, w.gate, 0xFFFFFFFF, 0.8F);
               this.box(cx - 0.42F, y + 2.2F, z + 0.42F, cx + 0.42F, y + 2.75F, z - 0.42F, w.gate, w.gate, 0xFFFFFFFF, 1.0F);
            }
         }
         case 3, 4 -> {
            // Saeule aus der Tiefe
            float x = side * (5.2F + r * 5.0F);
            float top = -0.6F + q * 6.5F;
            float s = 0.5F + part(h, 4) * 0.35F;
            this.box(x - s, -13.0F, z + s, x + s, top, z - s, w.tower, w.towerTop, 0xFFF0F0F0, 0.12F);
            this.box(x - s - 0.16F, top, z + s + 0.16F, x + s + 0.16F, top + 0.42F, z - s - 0.16F, w.curb, w.curb, 0xFFFFFFFF, 1.0F);
            this.lamp(x - s - 0.02F, top - 0.5F, z + s + 0.02F, x + s + 0.02F, top - 0.38F, z - s - 0.02F, side < 0 ? w.accent : w.accent2);
         }
         case 5 -> {
            // Grosser Kristall, der langsam schwebt
            float x = side * (5.0F + r * 5.5F);
            float y = 1.6F + q * 3.6F + bob;
            float s = 0.42F + part(h, 4) * 0.4F;
            this.crystal(x, y, z, s, s * 1.9F, this.time * 0.5F + h % 6, side < 0 ? w.accent2 : w.accent);
            this.halo(x, y, z, s * 4.2F, Look.alpha(side < 0 ? w.accent2 : w.accent, 0.34F));
         }
         default -> {
            // Truemmer
            for (int i = 0; i < 4; i++) {
               float s = 0.16F + part(h, 10 + i) * 0.3F;
               float x = side * (4.6F + part(h, 20 + i) * 6.0F);
               float y = -1.5F + part(h, 30 + i) * 6.0F + bob * (i % 2 == 0 ? 1.0F : -1.0F);
               float zz = z - part(h, 40 + i) * 5.0F;
               this.box(x - s, y - s, zz + s, x + s, y + s, zz - s, i % 2 == 0 ? w.isle : w.tower, w.isleTop, 0xFFF4F4F4, 1.0F);
            }
         }
      }

      if (side == 1 && Math.floorMod(cell, 6) == 0) {
         // Bogen quer ueber den Weg
         float y = 8.4F + r * 1.2F;
         this.box(-4.55F, -6.0F, z + 0.4F, -3.75F, y, z - 0.4F, w.curb, w.curb, 0xFFFFFFFF, 0.3F);
         this.box(3.75F, -6.0F, z + 0.4F, 4.55F, y, z - 0.4F, w.curb, w.curb, 0xFFFFFFFF, 0.3F);
         this.box(-4.9F, y, z + 0.55F, 4.9F, y + 0.7F, z - 0.55F, w.gate, w.gate, 0xFFFFFFFF, 1.0F);
         this.lamp(-3.75F, y - 0.09F, z + 0.12F, 3.75F, y, z - 0.12F, w.accent2);
      }
   }

   // ------------------------------------------------------------ Hindernisse

   private void things(Run run) {
      for (int i = run.things.size() - 1; i >= 0; i--) {
         Run.Thing t = run.things.get(i);
         float z = (float)(run.z - t.front(run.z));
         if (t.gone || z < -88.0F || z - t.length > this.eye.z) {
            continue;
         }

         World w = world(t.z);
         float x = Run.lane(t.lane);
         switch (t.kind) {
            case Run.HURDLE -> {
               if (w.rails) {
                  this.barrier(x, z, t, w);
               } else {
                  this.hurdle(x, z, t, w);
               }
            }
            case Run.GATE -> this.gate(x, z, w);
            case Run.TOWER -> {
               if (w.rails) {
                  this.crates(x, z, t, w);
               } else {
                  this.tower(x, z, t, w);
               }
            }
            default -> {
               if (!w.rails) {
                  this.sled(x, z, t, w);
               } else {
                  this.train(x, z, t.length, t.look, w, t.moving ? 1 : t.ramp ? 3 : 0);
                  if (t.ramp && z < this.eye.z) {
                     this.ramp(x, z, w);
                  }
               }
            }
         }
      }
   }

   private void hurdle(float x, float z, Run.Thing t, World w) {
      float back = z - t.length;
      this.pool(x, 0.02F, (z + back) * 0.5F, 1.15F, 0.95F, 0x8C000000, true);
      this.box(x - 0.74F, 0.0F, z, x + 0.74F, 0.58F, back, w.hurdle, w.hurdle, 0xFFFFFFFF, 0.55F);
      this.lamp(x - 0.75F, 0.58F, z + 0.01F, x + 0.75F, 0.645F, z - 0.1F, w.accent);

      for (int i = 0; i < 3; i++) {
         float h = 0.2F + part(t.look, i) * 0.12F;
         this.crystal(x - 0.46F + i * 0.46F, 0.6F, z - 0.34F, 0.12F, h, t.look % 7 + i, i == 1 ? w.accent2 : w.accent);
      }

      this.shine(x, 0.7F, z + 0.04F, 1.15F, Look.alpha(w.accent, 0.3F));
   }

   private void gate(float x, float z, World w) {
      float back = z - 0.5F;
      this.pool(x, 0.02F, (z + back) * 0.5F, 1.1F, 0.8F, 0x73000000, true);
      this.box(x - 0.8F, 0.0F, z, x - 0.64F, 2.9F, back, w.towerTop, w.towerTop, 0xFFFFFFFF, 0.6F);
      this.box(x + 0.64F, 0.0F, z, x + 0.8F, 2.9F, back, w.towerTop, w.towerTop, 0xFFFFFFFF, 0.6F);
      this.box(x - 0.64F, 1.2F, z - 0.04F, x + 0.64F, 2.9F, back + 0.04F, w.gate, w.gate, 0xFFFFFFFF, 0.8F);
      this.lamp(x - 0.64F, 1.1F, z, x + 0.64F, 1.2F, back, w.accent2);
      if (w.rails) {
         this.hazard(x - 0.64F, x + 0.64F, 1.2F, 1.44F, z - 0.03F, w.warn, 7);
      }

      this.chevron(x, 1.98F, z, -1.0F, w.accent2);
      this.chevron(x, 1.66F, z, -1.0F, Look.alpha(w.accent2, 1.0F));
      this.shine(x, 1.15F, z + 0.06F, 1.2F, Look.alpha(w.accent2, 0.36F));
   }

   /** Pfeil auf einer Flaeche quer zum Weg: nach unten heisst rutschen. */
   private void chevron(float x, float y, float z, float dir, int color) {
      Mesh m = this.solid;
      float front = z - 0.025F;
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.GLOW, 0.0F);
      float t = 0.085F;

      for (int s = -1; s <= 1; s += 2) {
         m.corner(x, y + dir * 0.13F + t, front);
         m.corner(x, y + dir * 0.13F - t, front);
         m.corner(x + s * 0.3F, y - dir * 0.13F - t, front);
         m.corner(x + s * 0.3F, y - dir * 0.13F + t, front);
      }
   }

   private void tower(float x, float z, Run.Thing t, World w) {
      float back = z - t.length;
      float high = 2.9F + part(t.look, 1) * 0.7F;
      this.pool(x, 0.02F, (z + back) * 0.5F, 1.25F, 1.2F, 0xA6000000, true);
      this.box(x - 0.75F, 0.0F, z, x + 0.75F, high, back, w.tower, w.towerTop, 0xFFFFFFFF, 0.45F);
      this.box(x - 0.82F, 0.0F, z + 0.07F, x + 0.82F, 0.3F, back - 0.07F, w.towerTop, w.towerTop, 0xFFDDDDDD, 0.6F);
      this.cross(x, 1.5F, z + 0.025F);
   }

   private void sled(float x, float z, Run.Thing t, World w) {
      float back = z - t.length;
      float low = 0.26F;
      float high = Run.HIGH;
      float front = Math.min(z, this.eye.z - 0.3F);
      this.pool(x, 0.02F, (z + back) * 0.5F, 1.2F, t.length * 0.62F, 0xB3000000, true);
      this.box(x - 0.74F, low, front, x + 0.74F, high, back, w.sled, w.sledTop, 0xFFFFFFFF, 0.6F);
      this.lamp(x - 0.765F, high - 0.06F, front, x - 0.72F, high + 0.025F, back, w.accent);
      this.lamp(x + 0.72F, high - 0.06F, front, x + 0.765F, high + 0.025F, back, w.accent);

      // Es schwebt: Licht unter dem Rumpf
      for (float at = z - 1.2F; at > back + 0.6F; at -= 3.0F) {
         this.pool(x, 0.05F, at, 1.15F, 1.7F, Look.alpha(w.accent, 0.42F), false);
      }

      if (z > this.eye.z) {
         return;
      }

      if (t.ramp) {
         this.ramp(x, z, w);
      } else if (t.moving) {
         // Scheinwerfer: dieser hier kommt entgegen.
         float flick = 0.9F + 0.1F * (float)Math.sin(this.time * 23.0F);
         for (int s = -1; s <= 1; s += 2) {
            this.lamp(x + s * 0.44F - 0.14F, 0.72F, z + 0.05F, x + s * 0.44F + 0.14F, 0.98F, z, 0xFFFFF3D0);
            this.shine(x + s * 0.44F, 0.85F, z + 0.1F, 1.1F, Look.alpha(0xFFFFE7A8, 0.7F * flick));
         }

         this.pool(x, 0.04F, z + 3.0F, 1.0F, 3.4F, Look.alpha(0xFFFFE7A8, 0.4F * flick), false);
         this.lamp(x - 0.5F, 1.42F, z + 0.03F, x + 0.5F, 1.5F, z, 0xFFFF5470);
      } else {
         this.lamp(x - 0.5F, 1.15F, z + 0.03F, x + 0.5F, 1.23F, z, 0xFFFF5470);
         this.lamp(x - 0.5F, 0.85F, z + 0.03F, x + 0.5F, 0.93F, z, 0xFFFF5470);
      }
   }

   private void ramp(float x, float z, World w) {
      Mesh m = this.solid;
      float near = z + Run.RAMP;
      float len = (float)Math.hypot(Run.RAMP, Run.HIGH);
      float ny = Run.RAMP / len;
      float nz = Run.HIGH / len;
      int parts = 3;
      float s = Blocks.span();
      int wood = w.rails ? w.sleeper : w.sledTop;
      float u = Blocks.u(wood, 0);
      float v = Blocks.v(wood, 0);

      for (int i = 0; i < parts; i++) {
         float a = i / (float)parts;
         float b = (i + 1) / (float)parts;
         float za = near - Run.RAMP * a;
         float zb = near - Run.RAMP * b;
         m.face(0.0F, ny, nz, dim(0xFFFFFFFF, 0.82F + 0.18F * b), Mesh.BLOCK, 0.0F);
         m.corner(x - 0.74F, Run.HIGH * b, zb, u, v);
         m.corner(x - 0.74F, Run.HIGH * a, za, u, v + s * 0.9F);
         m.corner(x + 0.74F, Run.HIGH * a, za, u + s * 0.92F, v + s * 0.9F);
         m.corner(x + 0.74F, Run.HIGH * b, zb, u + s * 0.92F, v);
      }

      float su = Blocks.u(w.rails ? w.sleeper : w.sled, 0);
      float sv = Blocks.v(w.rails ? w.sleeper : w.sled, 0);
      for (int side = -1; side <= 1; side += 2) {
         if (side < 0 ? this.eye.x < x - 0.74F : this.eye.x > x + 0.74F) {
            m.face(side, 0.0F, 0.0F, 0xFFC8C8C8, Mesh.BLOCK, 0.0F);
            m.corner(x + side * 0.74F, Run.HIGH, z, su + s, sv);
            m.corner(x + side * 0.74F, 0.0F, z, su + s, sv + s);
            m.corner(x + side * 0.74F, 0.0F, near, su, sv + s);
            m.corner(x + side * 0.74F, 0.0F, near, su, sv + s);
         }
      }

      // Pfeile, die den Weg hinauf laufen
      for (int i = 0; i < 3; i++) {
         float k = (i / 3.0F + this.time * 0.9F) % 1.0F;
         float a = 0.1F + k * 0.72F;
         int c = Look.alpha(w.accent, Math.min(1.0F, Math.min(k, 1.0F - k) * 5.0F));

         for (int side = -1; side <= 1; side += 2) {
            m.face(0.0F, ny, nz, c, Mesh.GLOW, 0.0F);
            float up = 0.025F;
            m.corner(x, Run.HIGH * (a + 0.12F) + up, near - Run.RAMP * (a + 0.12F));
            m.corner(x, Run.HIGH * (a + 0.04F) + up, near - Run.RAMP * (a + 0.04F));
            m.corner(x + side * 0.42F, Run.HIGH * (a - 0.04F) + up, near - Run.RAMP * (a - 0.04F));
            m.corner(x + side * 0.42F, Run.HIGH * (a + 0.04F) + up, near - Run.RAMP * (a + 0.04F));
         }
      }
   }

   // ------------------------------------------------------------ Splitter und Kraefte

   private void shards(Run run) {
      for (int i = run.shards.size() - 1; i >= 0; i--) {
         Run.Shard s = run.shards.get(i);
         float z = (float)(run.z - s.z);
         if (s.taken || z < -80.0F || z > this.eye.z - 0.6F) {
            continue;
         }

         World w = world(s.z);
         float spin = this.time * 2.4F + (float)(s.z * 0.45);
         float y = s.y + (float)Math.sin(this.time * 3.0F + s.z * 0.6) * 0.05F;
         this.crystal(s.x, y, z, 0.17F, 0.3F, spin, w.accent2);
         if (z > -46.0F) {
            this.halo(s.x, y, z, 0.62F, Look.alpha(w.accent2, 0.4F));
         }
      }
   }

   private void powers(Run run) {
      for (Run.Power p : run.powers) {
         float z = (float)(run.z - p.z);
         if (p.taken || z < -80.0F || z > this.eye.z - 0.6F) {
            continue;
         }

         float x = Run.lane(p.lane);
         float y = 1.05F + (float)Math.sin(this.time * 2.6F) * 0.08F;
         boolean letter = p.kind == Run.LETTER;
         if (letter && run.letters >= run.word.length()) {
            continue;
         }

         int c = letter ? GOLD : ITEM_COLORS[p.kind];
         if (letter) {
            this.voxels(DayWord.shape(run.word.charAt(run.letters)), sign -> sign == '#' ? GOLD : 0, x, y + 0.06F, z, 0.15F, (float)Math.sin(this.time * 1.8F) * 0.45F);
         } else {
            this.voxels(ITEMS[p.kind], Road::color, x, y, z, 0.125F, (float)Math.sin(this.time * 1.8F) * 0.9F);
         }

         this.halo(x, y, z, 1.7F, Look.alpha(c, 0.62F));
         this.pool(x, 0.03F, z, 1.0F, 1.0F, Look.alpha(c, 0.7F), false);
      }
   }

   // ------------------------------------------------------------ Spieler

   private void runner(Run run, boolean playing, float dt, float behind) {
      PlayerSkin skin = Me.skin();
      Tex face = Me.texture(skin);
      if (face == null) {
         return;
      }

      Figure f = this.figure.rest();
      float v = run.speed();
      float want = playing && !run.over ? (Run.lane(run.lane) - run.x) : 0.0F;
      this.bank += (want - this.bank) * (1.0F - (float)Math.exp(-dt * 16.0F));
      float turnX = 0.0F;
      float turnY = 180.0F;
      float turnZ = 0.0F;
      float up = 0.0F;
      float back = 0.0F;
      float middle = 0.9F;
      float tm = this.time;
      if (!playing) {
         // Wartet auf der Strasse: atmet, schaut sich um und winkt ab und zu.
         float breath = (float)Math.sin(tm * 1.9F);
         f.rightArm = breath * 2.5F;
         f.leftArm = -breath * 2.5F;
         f.rightArmOut = 4.0F + breath;
         f.leftArmOut = 4.0F + breath;
         f.headYaw = (float)Math.sin(tm * 0.55F) * 13.0F;
         f.headPitch = (float)Math.sin(tm * 0.8F) * 4.0F;
         turnY = 180.0F - 17.0F * (1.0F - behind);
         float wave = tm % 7.0F;
         if (wave > 1.0F && wave < 3.0F) {
            float k = Ui.ease(Math.min(1.0F, Math.min(wave - 1.0F, 3.0F - wave) * 4.0F));
            f.rightArm = 172.0F * k;
            f.rightArmOut = mix(4.0F, -18.0F + 16.0F * (float)Math.sin(tm * 11.0F), k);
         }
      } else if (run.over && !run.fell) {
         float k = Ui.ease(run.overFor / 0.42F);
         turnX = 84.0F * k;
         up = (float)Math.sin(Math.min(1.0F, run.overFor / 0.42F) * Math.PI) * 0.55F + 0.12F * k;
         back = 0.95F * k;
         f.rightArm = 60.0F + 90.0F * k;
         f.leftArm = 30.0F + 130.0F * k;
         f.rightArmOut = 30.0F * k;
         f.leftArmOut = 34.0F * k;
         f.rightLeg = 34.0F * k;
         f.leftLeg = 12.0F * k;
      } else if (run.over) {
         turnX = run.overFor * 190.0F;
         f.rightArm = 150.0F + 40.0F * (float)Math.sin(tm * 17.0F);
         f.leftArm = 150.0F + 40.0F * (float)Math.sin(tm * 15.0F + 2.0F);
         f.rightArmOut = 40.0F;
         f.leftArmOut = 40.0F;
         f.rightLeg = 40.0F * (float)Math.sin(tm * 13.0F);
         f.leftLeg = -f.rightLeg;
      } else if (run.flying()) {
         turnX = -66.0F;
         middle = 1.0F;
         float beat = (float)Math.sin(tm * 9.0F);
         f.rightArm = 14.0F;
         f.leftArm = 14.0F;
         f.rightArmOut = 62.0F + beat * 14.0F;
         f.leftArmOut = 62.0F + beat * 14.0F;
         f.rightLeg = 4.0F * beat - 6.0F;
         f.leftLeg = -4.0F * beat - 6.0F;
         f.headPitch = -52.0F;
         turnZ = this.bank * 26.0F;
      } else if (run.slide > 0.0F) {
         float k = Math.min(1.0F, (0.62F - run.slide) * 9.0F) * Math.min(1.0F, run.slide * 9.0F);
         turnX = 72.0F * k;
         up = 0.16F * k;
         back = 0.35F * k;
         f.rightLeg = 12.0F * k;
         f.leftLeg = -10.0F * k;
         f.rightArm = -30.0F * k;
         f.leftArm = 70.0F * k;
         f.rightArmOut = 26.0F * k;
         f.headPitch = 34.0F * k;
         middle = 0.0F;
      } else if (!run.ground) {
         float rise = Math.max(-1.0F, Math.min(1.0F, run.vy / 9.0F));
         f.rightLeg = 52.0F;
         f.leftLeg = -28.0F - rise * 14.0F;
         f.rightArm = -40.0F - rise * 20.0F;
         f.leftArm = 128.0F + rise * 24.0F;
         f.rightArmOut = 22.0F;
         f.leftArmOut = 14.0F;
         f.bodyLean = 8.0F;
         if (run.flip) {
            turnX = -360.0F * Ui.ease(Math.min(1.0F, run.airTime / 0.56F));
         }
      } else {
         this.phase += dt * (10.2F + v * 0.34F);
         float swing = (float)Math.sin(this.phase);
         f.rightLeg = swing * 56.0F;
         f.leftLeg = -swing * 56.0F;
         f.rightArm = -swing * 62.0F + 12.0F;
         f.leftArm = swing * 62.0F + 12.0F;
         f.rightArmOut = 7.0F;
         f.leftArmOut = 7.0F;
         f.bodyLean = 11.0F;
         f.headPitch = -7.0F;
         up = Math.abs((float)Math.cos(this.phase)) * 0.1F;
         if (run.stumble > 2.9F) {
            f.bodyLean = 30.0F;
            f.rightArmOut = 40.0F;
            f.leftArmOut = 40.0F;
         }
      }

      if (playing && !run.over && !run.flying()) {
         turnY -= this.bank * 15.0F;
         turnZ -= this.bank * 9.0F;
      }

      boolean blink = run.safe > 0.0F && run.left[Run.SHIELD] <= 0.0F && !run.over && (int)(tm * 14.0F) % 2 == 0;
      f.glow = blink ? 0.9F : 0.0F;
      Mesh m = this.solid;
      m.push();
      m.pose.translate(run.x, run.y + up + middle, back).rotateY((float)Math.toRadians(turnY));
      m.pose.rotateX((float)Math.toRadians(-turnX)).rotateZ((float)Math.toRadians(turnZ)).translate(0.0F, -middle, 0.0F).scale(SIZE);
      f.draw(m, face, Me.slim(skin));
      m.pop();
      m.texture(Blocks.texture());
      if (!run.fell) {
         float ground = run.ground ? run.y : run.hole(run.z, Math.round(run.x / Run.LANE) + 1) ? -100.0F : run.y > Run.HIGH - 0.1F && !run.flying() ? this.below(run) : 0.0F;
         float fade = Math.max(0.0F, 1.0F - (run.y - ground) / 6.0F);
         this.pool(run.x, ground + 0.03F, back * 0.8F, 0.62F, 0.62F, Look.alpha(0xFF000000, 0.62F * fade), true);
      }

      if (run.flying() && !run.over) {
         this.wings(run, tm);
      }
   }

   /**
    * Nox, der Verfolger: dicht hinter dem Laeufer am Anfang, nach einem Rempler und am Ende. Er zeigt nur, wie knapp es gerade
    * ist; die Regeln kennen ihn nicht.
    */
   private void nox(Run run, boolean playing, float dt, float behind) {
      float want = 0.0F;
      if (playing && run.over) {
         want = run.fell ? 0.0F : 1.0F;
      } else if (playing) {
         want = Math.max(1.0F - Math.max(0.0F, (float)run.z - 18.0F) / 14.0F, Math.min(1.0F, run.stumble / 1.1F));
      }

      this.hunt += (Math.max(0.0F, want) - this.hunt) * (1.0F - (float)Math.exp(-dt * (want > this.hunt ? 6.0F : 1.9F)));
      // Immer etwas daneben, damit er den Laeufer nicht verdeckt.
      float beside = run.x + (run.x > 0.6F ? -1.0F : 1.0F) * (run.over ? 0.95F : 0.62F);
      this.noxX += (beside - this.noxX) * (1.0F - (float)Math.exp(-dt * 5.0F));
      if (this.hunt < 0.03F || behind < 0.6F) {
         return;
      }

      float k = Ui.ease(this.hunt);
      float z = mix(6.8F, run.over ? 1.45F : 2.35F, k);
      float y = 1.02F + run.y * 0.72F + (float)Math.sin(this.time * 3.1F) * 0.08F;
      float x = this.noxX + (float)Math.sin(this.time * 1.7F) * 0.16F;
      // Am Ende dreht er sich zur Kamera um und freut sich.
      float turn = run.over ? (float)Math.PI * Ui.ease((run.overFor - 0.35F) / 0.5F) : (float)Math.sin(this.time * 2.3F) * 0.12F;
      int skin = 0xFF35205A;
      Mesh m = this.solid;
      m.push();
      m.pose.translate(x, y, z).rotateY(turn).rotateX(run.over ? 0.0F : -0.16F).scale(0.86F);
      m.box(-0.36F, -0.36F, -0.36F, 0.36F, 0.36F, 0.36F, skin, Mesh.COLOR, 0.2F);
      m.box(-0.40F, -0.40F, -0.30F, 0.40F, -0.24F, 0.40F, 0xFF241540, Mesh.COLOR, 0.2F);

      for (int s = -1; s <= 1; s += 2) {
         m.box(s * 0.27F - 0.07F, 0.36F, -0.12F, s * 0.27F + 0.07F, 0.62F, 0.04F, 0xFF241540, Mesh.COLOR, 0.2F);
         m.box(s * 0.3F - 0.05F, 0.62F, -0.1F, s * 0.3F + 0.05F, 0.74F, 0.02F, 0xFFC77DFF, Mesh.GLOW, 0.0F);
         float reach = run.over ? 0.12F * (float)Math.sin(this.time * 12.0F + s) : 0.09F * (float)Math.sin(this.time * 7.0F + s * 1.4F);
         m.box(s * 0.58F - 0.12F, -0.16F + reach, -0.72F, s * 0.58F + 0.12F, 0.1F + reach, -0.46F, 0xFF4A2F78, Mesh.COLOR, 0.2F);
      }

      // Gesicht: vorn, also zum Laeufer hin
      float look = Math.max(-0.08F, Math.min(0.08F, (run.x - x) * 0.3F));
      m.box(-0.2F, -0.08F, -0.4F, 0.2F, 0.2F, -0.36F, 0xFFFFE9F2, Mesh.GLOW, 0.0F);
      m.box(-0.08F + look, -0.03F, -0.43F, 0.08F + look, 0.16F, -0.4F, 0xFFE0296A, Mesh.GLOW, 0.0F);
      m.box(-0.18F, -0.26F, -0.39F, 0.18F, -0.17F, -0.36F, 0xFFFFB3D1, Mesh.GLOW, 0.0F);
      m.box(-0.13F, -0.13F, 0.36F, 0.13F, 0.13F, 0.39F, 0xFFC77DFF, Mesh.GLOW, 0.0F);

      for (int i = 0; i < 6; i++) {
         double a = this.time * 1.9 + i * Math.PI / 3.0;
         float sx = (float)Math.cos(a) * 0.72F;
         float sz = (float)Math.sin(a) * 0.72F;
         float sy = (float)Math.sin(this.time * 2.6F + i * 1.3F) * 0.32F;
         m.box(sx - 0.05F, sy - 0.05F, sz - 0.05F, sx + 0.05F, sy + 0.05F, sz + 0.05F, i % 2 == 0 ? 0xFFC77DFF : 0xFF6B47B0, Mesh.GLOW, 0.0F);
      }

      m.pop();
      this.halo(x, y, z, 1.35F, Look.alpha(0xFFB45CFF, 0.42F * k));
      this.pool(x, 0.03F, z, 0.6F, 0.6F, Look.alpha(0xFF000000, 0.5F * k), true);
   }

   private float below(Run run) {
      for (Run.Thing t : run.things) {
         double from = t.front(run.z);
         if (t.kind == Run.SLED && !t.gone && Math.abs(run.x - Run.lane(t.lane)) < 0.8F && run.z > from && run.z < from + t.length) {
            return Run.HIGH;
         }
      }

      return 0.0F;
   }

   private void wings(Run run, float tm) {
      float beat = (float)Math.sin(tm * 9.0F) * 0.35F;
      int c = ITEM_COLORS[Run.WINGS];
      Mesh m = this.light;

      for (int s = -1; s <= 1; s += 2) {
         for (int i = 0; i < 5; i++) {
            float a = 0.35F + i * 0.24F + beat * (0.6F + i * 0.1F);
            float len = 1.55F - i * 0.17F;
            float ex = run.x + s * (0.2F + (float)Math.cos(a) * len);
            float ey = run.y + 1.15F + (float)Math.sin(a) * len * 0.7F;
            m.face(0.0F, 1.0F, 0.0F, Look.alpha(0xFFFFFFFF, 0.13F), Mesh.HALO, 0.0F);
            m.corner(run.x + s * 0.15F, run.y + 1.2F, 0.0F, 0.0F, 0.6F);
            m.corner(run.x + s * 0.15F, run.y + 0.95F, 0.15F, 0.0F, -0.6F);
            m.color(Look.alpha(c, 0.36F));
            m.corner(ex, ey - 0.12F, 0.55F, 0.0F, -0.75F);
            m.corner(ex, ey + 0.18F, 0.35F, 0.0F, 0.75F);
         }
      }

      this.halo(run.x, run.y + 1.0F, 0.2F, 1.7F, Look.alpha(c, 0.22F));
   }

   private void trail(Run run, boolean playing, Trail kind) {
      if (run.z < this.trailLast) {
         this.reset(run);
      }

      if (run.z - this.trailLast > 0.34) {
         this.trailLast = run.z;
         this.trailAt = (this.trailAt + 1) % TRAIL;
         this.trailX[this.trailAt] = run.x;
         this.trailY[this.trailAt] = run.y + (run.slide > 0.0F ? 0.35F : 0.95F);
         this.trailZ[this.trailAt] = run.z;
      }

      if (!playing || run.over) {
         return;
      }

      World w = world(run.z);
      float px = run.x;
      float py = run.y + (run.slide > 0.0F ? 0.35F : 0.95F);
      float pz = 0.1F;

      for (int i = 0; i < TRAIL - 1; i++) {
         int at = Math.floorMod(this.trailAt - i, TRAIL);
         float z = (float)(run.z - this.trailZ[at]);
         if (z > this.eye.z - 0.7F) {
            break;
         }

         float a = 1.0F - i / (float)TRAIL;
         float b = 1.0F - (i + 1) / (float)TRAIL;
         int ca = Look.alpha(kind.color(w, i / (float)TRAIL, this.time), a * a * 0.62F);
         int cb = Look.alpha(kind.color(w, (i + 1) / (float)TRAIL, this.time), b * b * 0.62F);
         this.band(px, py, pz, 0.5F * a, ca, this.trailX[at], this.trailY[at], z, 0.5F * b, cb);
         px = this.trailX[at];
         py = this.trailY[at];
         pz = z;
      }
   }

   private void effects(Run run, boolean playing, float dt, float behind) {
      World w = world(run.z);
      if (!playing) {
         this.pool(0.0F, 0.02F, 0.0F, 1.7F, 1.7F, Look.alpha(w.accent, 0.34F), false);
         this.dust(dt, w);
         return;
      }

      if (run.left[Run.SHIELD] > 0.0F && !run.over) {
         float end = run.left[Run.SHIELD] < 2.0F && (int)(this.time * 8.0F) % 2 == 0 ? 0.3F : 1.0F;
         this.halo(run.x, run.y + 0.95F, 0.0F, 1.75F, Look.alpha(ITEM_COLORS[Run.SHIELD], 0.55F * end));

         for (int i = 0; i < 6; i++) {
            double a = this.time * 2.2 + i * Math.PI / 3.0;
            float x = run.x + (float)Math.cos(a) * 0.85F;
            float z = (float)Math.sin(a) * 0.85F;
            float y = run.y + 0.95F + (float)Math.sin(this.time * 3.0F + i) * 0.35F;
            this.lamp(x - 0.05F, y - 0.05F, z + 0.05F, x + 0.05F, y + 0.05F, z - 0.05F, 0xFF9CD2FF);
         }
      }

      if (run.left[Run.MAGNET] > 0.0F && !run.over) {
         float k = this.time * 1.6F % 1.0F;
         this.pool(run.x, run.y + 0.05F, -0.2F, 0.6F + k * 2.2F, 0.6F + k * 2.2F, Look.alpha(ITEM_COLORS[Run.MAGNET], 0.5F * (1.0F - k)), false);
      }

      if (run.left[Run.SPRING] > 0.0F && !run.over) {
         float k = this.time * 2.4F % 1.0F;
         int c = ITEM_COLORS[Run.SPRING];
         this.pool(run.x, run.y + 0.05F, 0.0F, 0.9F - k * 0.5F, 0.9F - k * 0.5F, Look.alpha(c, 0.55F * k), false);

         for (int i = 0; i < 3; i++) {
            // Windungen unter den Fuessen; in der Luft ziehen sie sich auseinander.
            float y = run.y + 0.03F - (run.ground ? 0.0F : i * 0.13F);
            this.lamp(run.x - 0.24F, y, 0.2F, run.x + 0.24F, y + 0.035F, -0.2F, i % 2 == 0 ? c : 0xFFE9FFF0);
         }
      }

      if (run.left[Run.TWICE] > 0.0F && !run.over) {
         this.halo(run.x, run.y + 1.0F, 0.1F, 1.3F, Look.alpha(ITEM_COLORS[Run.TWICE], 0.32F));
      }

      if (run.over) {
         return;
      }

      float v = run.speed();
      this.air(run, dt, w);
      int dirt = w.rails ? dim(Blocks.tone(w.bed), 1.25F) : dim(w.accent, 0.8F);
      this.wake += dt * (run.slide > 0.0F ? 70.0F : run.ground ? v * 0.45F : 0.0F);
      while (this.wake > 1.0F) {
         this.wake -= 1.0F;
         float spread = (this.random.nextFloat() - 0.5F) * 0.5F;
         if (run.slide > 0.0F) {
            this.spark(run.x + spread, run.y + 0.06F, 0.2F, spread * 3.0F, 1.2F + this.random.nextFloat() * 1.8F, -v * 0.55F, 0.4F, 0.035F, 9.0F, this.random.nextBoolean() ? w.accent : 0xFFFFFFFF);
         } else {
            this.spark(run.x + spread, run.y + 0.05F, 0.1F, spread, 0.5F + this.random.nextFloat() * 0.6F, -v * 0.7F, 0.35F, 0.035F, 2.0F, dirt);
         }
      }

      // Fahrtwind
      float quick = Math.max(0.0F, (v - 16.0F) / 11.0F);
      if (quick > 0.0F && behind > 0.9F) {
         for (int i = 0; i < 10; i++) {
            int h = hash(i * 131 + 7);
            float span = 62.0F;
            float z = (float)((part(h, 1) * span + run.z * 1.5) % span) - span + 5.0F;
            float x = (h % 2 == 0 ? -1.0F : 1.0F) * (3.1F + part(h, 2) * 4.0F);
            float y = 0.6F + part(h, 3) * 5.0F;
            int c = Look.alpha(0xFFFFFFFF, 0.2F * quick);
            this.band(x, y, z, 0.03F, c, x, y, z - 4.0F - 3.0F * quick, 0.03F, 0x00FFFFFF);
         }
      }
   }

   /** Was in der Luft liegt: Blueten, Schnee, Glut oder Blasen. */
   private void air(Run run, float dt, World w) {
      if (!w.rails || w.scene == World.MEADOW) {
         return;
      }

      boolean falls = w.scene == World.CHERRY || w.scene == World.SNOW;
      this.drizzle += dt * (w.scene == World.SNOW ? 34.0F : 18.0F);

      while (this.drizzle > 1.0F) {
         this.drizzle -= 1.0F;
         float x = this.camX + (this.random.nextFloat() - 0.5F) * 13.0F;
         float y = falls ? 3.0F + this.random.nextFloat() * 4.0F : this.random.nextFloat() * 2.0F;
         float z = -6.0F - this.random.nextFloat() * 26.0F;
         float sway = (this.random.nextFloat() - 0.5F) * 1.6F;
         int c = switch (w.scene) {
            case World.CHERRY -> this.random.nextBoolean() ? 0xFFFFB9DA : 0xFFFFE1EF;
            case World.SNOW -> 0xFFF7FCFF;
            case World.NETHER -> this.random.nextBoolean() ? w.accent : w.accent2;
            default -> 0xFFB6FFF2;
         };
         this.spark(x, y, z, sway, falls ? -1.3F : 1.1F, 0.0F, 1.9F, w.scene == World.SNOW ? 0.045F : 0.055F, 0.0F, c);
      }
   }

   private void dust(float dt, World w) {
      this.wake += dt * 7.0F;
      while (this.wake > 1.0F) {
         this.wake -= 1.0F;
         float a = this.random.nextFloat() * 6.2832F;
         float r = 0.6F + this.random.nextFloat() * 1.6F;
         this.spark((float)Math.cos(a) * r, 0.1F + this.random.nextFloat() * 0.4F, (float)Math.sin(a) * r, 0.0F, 0.35F + this.random.nextFloat() * 0.4F, 0.0F, 2.4F, 0.022F, 0.0F, this.random.nextBoolean() ? w.accent : w.accent2);
      }
   }
}
