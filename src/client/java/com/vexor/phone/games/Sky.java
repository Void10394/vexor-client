package com.vexor.phone.games;

import com.vexor.phone.Me;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Figure;
import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Ui;
import net.minecraft.world.entity.player.PlayerSkin;

/** Zeichnet SKYHOP von der Seite: Tore aus Bloecken, Inseln in der Tiefe und den Spieler mit leuchtenden Fluegeln. */
final class Sky extends Stage {
   private static final float SIZE = 1.42F / 32.0F;
   private static final int TRAIL = 26;
   private final Figure figure = new Figure();
   private final double[] trailX = new double[TRAIL];
   private final float[] trailY = new float[TRAIL];
   private int trailAt;
   /** So viele Punkte der Spur sind schon geflogen; am Anfang waechst sie erst. */
   private int trailLength;
   private double trailLast;
   private double xBefore;
   private float time;
   private float turn = 62.0F;
   private float shake;
   private float camY = 5.4F;
   private World from = World.sky(0);
   private World to = World.sky(0);
   private float blend = 1.0F;

   Sky() {
      super("skyhop");
   }

   void reset(Hop hop) {
      this.xBefore = hop.x;
      this.trailLast = hop.x;
      this.trailLength = 0;
      this.shake = 0.0F;
      this.clearSparks();
   }

   void shake(float by) {
      this.shake = Math.max(this.shake, by);
   }

   Tex draw(Hop hop, float dt, Trail style) {
      this.time = (this.time + dt) % 3600.0F;
      World now = World.sky(hop.world());
      if (now != this.to) {
         this.from = this.to;
         this.to = now;
         this.blend = 0.0F;
      }

      this.blend = Math.min(1.0F, this.blend + dt / 1.6F);
      this.shake *= (float)Math.exp(-dt * 6.0F);
      this.camY += (hop.y - this.camY) * (1.0F - (float)Math.exp(-dt * 3.0F));
      float sx = (float)Math.sin(this.time * 61.0F) * this.shake * 0.14F;
      float sy = (float)Math.sin(this.time * 47.0F + 1.0F) * this.shake * 0.14F;
      float lift = (this.camY - 5.4F) * 0.12F;
      this.eye.set(-0.35F + sx, 5.75F + lift + sy, 13.4F);
      this.target.set(1.4F + sx, 5.45F + lift * 0.6F + sy, 0.0F);
      this.fov = 52.0F;
      this.begin();
      float drift = (float)(hop.x - this.xBefore);
      this.xBefore = hop.x;
      this.islands(hop);

      for (Hop.Gate g : hop.gates) {
         this.gate(hop, g);
      }

      this.trail(hop, style);
      this.flyer(hop, dt, style);
      this.sparks(dt, -drift, 0.0F);
      return this.end(this.from, this.to, Ui.ease(this.blend), 15.0F, 62.0F, Canvas.W, Canvas.H);
   }

   void sky(Canvas c, Hop hop) {
      float horizon = this.horizon() + 40.0F;
      // Planet und Sterne ziehen ganz langsam mit
      float drift = 24.0F * (float)Math.sin(hop.x * 0.012);
      float k = Ui.ease(this.blend);
      if (k < 1.0F) {
         this.from.draw(c, this.time, horizon, drift, false);
         c.push();
         c.alpha(k);
         this.to.draw(c, this.time, horizon, drift, false);
         c.pop();
      } else {
         this.to.draw(c, this.time, horizon, drift, false);
      }
   }

   private World world() {
      return this.blend < 0.5F ? this.from : this.to;
   }

   // ------------------------------------------------------------ Tore

   private void gate(Hop hop, Hop.Gate g) {
      float x = (float)(g.x - hop.x);
      if (x > 7.5F || x < -5.5F) {
         return;
      }

      World w = World.sky((g.number - 1) / Hop.WORLD);
      float middle = g.at(hop.time);
      float low = middle - g.gap * 0.5F;
      float high = middle + g.gap * 0.5F;
      float s = Hop.WIDE - 0.1F;
      boolean moves = g.swing > 0.0F;
      int glow = moves ? w.accent2 : w.accent;
      // Unten: Saeule aus der Tiefe
      this.box(x - s, -5.0F, s, x + s, low - 0.55F, -s, w.tower, w.towerTop, 0xFFFFFFFF, 0.25F);
      this.box(x - Hop.WIDE, low - 0.55F, Hop.WIDE, x + Hop.WIDE, low, -Hop.WIDE, w.curb, w.curb, 0xFFFFFFFF, 0.85F);
      this.lamp(x - Hop.WIDE - 0.02F, low - 0.1F, Hop.WIDE + 0.02F, x + Hop.WIDE + 0.02F, low + 0.015F, -Hop.WIDE - 0.02F, glow);
      // Oben: haengt aus dem Himmel
      this.box(x - s, high + 0.55F, s, x + s, 16.0F, -s, w.tower, w.towerTop, 0xFFFFFFFF, 1.0F);
      this.box(x - Hop.WIDE, high, Hop.WIDE, x + Hop.WIDE, high + 0.55F, -Hop.WIDE, w.curb, w.curb, 0xFFFFFFFF, 1.0F);
      if (this.eye.y < high) {
         this.under(x - Hop.WIDE, Hop.WIDE, x + Hop.WIDE, -Hop.WIDE, high, w.curb, 0xFFFFFFFF);
      }

      this.lamp(x - Hop.WIDE - 0.02F, high - 0.015F, Hop.WIDE + 0.02F, x + Hop.WIDE + 0.02F, high + 0.1F, -Hop.WIDE - 0.02F, glow);
      this.shine(x, low - 0.05F, Hop.WIDE + 0.08F, 1.25F, Look.alpha(glow, 0.3F));
      this.shine(x, high + 0.05F, Hop.WIDE + 0.08F, 1.25F, Look.alpha(glow, 0.3F));
      float gleam = g.passed ? 0.35F : 1.0F;
      // Zahl der Kristalle auf dem Sims haengt vom Tor ab
      for (int i = 0; i < 3; i++) {
         float h = 0.16F + part(g.look, i) * 0.2F;
         this.crystal(x - 0.45F + i * 0.45F, low + 0.02F, -0.25F, 0.09F, h, g.look % 7 + i, i == 1 ? w.accent2 : w.accent);
      }

      if (moves) {
         // Doppelpfeil: dieses Tor gleitet auf und ab
         for (int i = -1; i <= 1; i += 2) {
            this.arrow(x, i < 0 ? low - 1.35F : high + 1.35F, s + 0.03F, i, Look.alpha(glow, gleam));
         }
      }

      if (g.shard) {
         float y = middle + (float)Math.sin(this.time * 3.0F + g.number) * 0.08F;
         this.crystal(x, y, 0.0F, 0.2F, 0.34F, this.time * 2.2F, w.accent2);
         this.halo(x, y, 0.0F, 0.9F, Look.alpha(w.accent2, 0.5F));
      }
   }

   private void arrow(float x, float y, float z, float dir, int color) {
      Mesh m = this.solid;
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.GLOW, 0.0F);

      for (int s = -1; s <= 1; s += 2) {
         m.corner(x, y + dir * 0.16F + 0.06F, z);
         m.corner(x, y + dir * 0.16F - 0.06F, z);
         m.corner(x + s * 0.28F, y - dir * 0.1F - 0.06F, z);
         m.corner(x + s * 0.28F, y - dir * 0.1F + 0.06F, z);
      }
   }

   // ------------------------------------------------------------ Tiefe

   private void islands(Hop hop) {
      World w = this.world();

      for (int layer = 0; layer < 3; layer++) {
         float z = layer == 0 ? -8.0F : layer == 1 ? -17.0F : -30.0F;
         float wide = 5.5F + layer * 2.0F;
         float reach = (13.4F - z) * 0.36F + 4.0F;
         int first = (int)Math.floor((hop.x - reach) / wide);
         int last = (int)Math.floor((hop.x + reach + 3.0F) / wide);

         for (int i = first; i <= last; i++) {
            int h = hash(i * 7 + layer * 1009 + 5);
            float x = (float)(i * (double)wide + part(h, 1) * wide * 0.6F - hop.x);
            float y = -3.0F - layer * 1.5F + part(h, 2) * (13.0F + layer * 6.0F) + (float)Math.sin(this.time * 0.6F + h % 13) * 0.2F;
            float s = (0.7F + part(h, 3) * 1.1F) * (1.0F + layer * 0.35F);
            if (h % 4 == 0) {
               this.crystal(x, y, z, s * 0.5F, s, this.time * 0.4F + h % 5, w.accent);
               this.halo(x, y, z, s * 2.2F, Look.alpha(w.accent, 0.3F));
               continue;
            }

            this.box(x - s, y - 0.6F, z + s, x + s, y, z - s, w.isleTop, w.isleTop, 0xFFFFFFFF, 0.72F);
            this.box(x - s * 0.7F, y - 1.5F, z + s * 0.7F, x + s * 0.7F, y - 0.6F, z - s * 0.7F, w.isle, w.isle, 0xFFDADADA, 0.6F);
            this.box(x - s * 0.35F, y - 2.4F, z + s * 0.35F, x + s * 0.35F, y - 1.5F, z - s * 0.35F, w.isle, w.isle, 0xFFBDBDBD, 0.5F);
            if (h % 4 == 1) {
               this.box(x - 0.13F, y, z + 0.13F, x + 0.13F, y + 0.9F, z - 0.13F, w.tower, w.towerTop, 0xFFFFFFFF, 0.8F);
               this.box(x - 0.6F, y + 0.9F, z + 0.6F, x + 0.6F, y + 1.75F, z - 0.6F, w.gate, w.gate, 0xFFFFFFFF, 0.8F);
            } else {
               this.crystal(x, y + 0.35F, z, 0.16F, 0.5F, h % 6, w.accent2);
            }
         }
      }
   }

   // ------------------------------------------------------------ Spieler

   private void flyer(Hop hop, float dt, Trail style) {
      PlayerSkin skin = Me.skin();
      Tex face = Me.texture(skin);
      if (face == null) {
         return;
      }

      float want = hop.over ? this.turn + 400.0F * dt : Math.max(34.0F, Math.min(118.0F, 66.0F - hop.vy * (hop.vy > 0.0F ? 4.4F : 5.0F)));
      this.turn = hop.over ? want : this.turn + (want - this.turn) * (1.0F - (float)Math.exp(-dt * (hop.vy > 0.0F ? 22.0F : 8.0F)));
      Figure f = this.figure.rest();
      float beat = Math.max(0.0F, 1.0F - hop.flapFor * 3.4F);
      f.rightArm = 28.0F + 60.0F * beat;
      f.leftArm = 28.0F + 60.0F * beat;
      f.rightArmOut = 24.0F;
      f.leftArmOut = 24.0F;
      f.rightLeg = 6.0F + (float)Math.sin(this.time * 7.0F) * 9.0F;
      f.leftLeg = -6.0F - (float)Math.sin(this.time * 7.0F) * 9.0F;
      f.headPitch = -Math.min(58.0F, this.turn * 0.62F);
      f.headYaw = 12.0F;
      f.glow = 0.22F;
      if (hop.over) {
         f.rightArm = 120.0F + 50.0F * (float)Math.sin(this.time * 17.0F);
         f.leftArm = 120.0F + 50.0F * (float)Math.sin(this.time * 15.0F + 2.0F);
         f.headPitch = 0.0F;
      }

      Mesh m = this.solid;
      m.push();
      m.pose.translate(0.0F, hop.y, 0.0F).rotateZ((float)Math.toRadians(-this.turn)).rotateY((float)Math.toRadians(66.0));
      m.pose.translate(0.0F, -17.0F * SIZE, 0.0F).scale(SIZE);
      f.draw(m, face, Me.slim(skin));
      m.pop();
      m.texture(Blocks.texture());
      if (!hop.over) {
         this.wings(hop, style);
      }
   }

   /** Fluegel aus Licht: schlagen bei jedem Tippen einmal kraeftig nach unten. */
   private void wings(Hop hop, Trail style) {
      float t = hop.flapFor;
      float a = t < 0.09F ? mix(1.05F, -0.75F, t / 0.09F) : t < 0.34F ? mix(-0.75F, 0.62F, Ui.ease((t - 0.09F) / 0.25F)) : 0.62F + 0.2F * (float)Math.sin(this.time * 4.0F);
      double body = Math.toRadians(this.turn);
      // Ansatz am Ruecken, zwischen den Schultern
      float bx = (float)(Math.sin(body) * 0.17 - Math.cos(body) * 0.12);
      float by = hop.y + (float)(Math.cos(body) * 0.17 + Math.sin(body) * 0.12);
      World w = this.world();
      Mesh m = this.light;

      for (int s = -1; s <= 1; s += 2) {
         for (int i = 0; i < 5; i++) {
            float k = i / 4.0F;
            float len = 1.5F - k * 0.55F;
            float up = a + 0.12F - k * 0.5F;
            float tx = bx - 0.25F - k * 0.75F;
            float ty = by + (float)Math.sin(up) * len;
            float tz = s * (0.12F + (float)Math.cos(up) * len * 0.75F);
            int c = style.color(w, k * 0.8F, this.time);
            m.face(0.0F, 0.0F, 1.0F, Look.alpha(0xFFFFFFFF, 0.45F), Mesh.HALO, 0.0F);
            m.corner(bx + 0.08F, by + 0.1F, s * 0.05F, 0.0F, 0.55F);
            m.corner(bx - 0.1F, by - 0.1F, s * 0.05F, 0.0F, -0.55F);
            m.color(Look.alpha(c, 0.85F));
            m.corner(tx - 0.14F, ty - 0.1F, tz, 0.0F, -0.7F);
            m.corner(tx + 0.14F, ty + 0.1F, tz, 0.0F, 0.7F);
         }
      }

      this.halo(bx, by, 0.0F, 1.15F, Look.alpha(style.color(w, 0.2F, this.time), 0.34F));
   }

   private void trail(Hop hop, Trail style) {
      if (hop.x - this.trailLast > 0.16) {
         this.trailLast = hop.x;
         this.trailAt = (this.trailAt + 1) % TRAIL;
         this.trailX[this.trailAt] = hop.x;
         this.trailY[this.trailAt] = hop.y;
         this.trailLength = Math.min(TRAIL, this.trailLength + 1);
      }

      if (hop.over) {
         return;
      }

      World w = this.world();
      float px = 0.0F;
      float py = hop.y;

      for (int i = 0; i < this.trailLength; i++) {
         int at = Math.floorMod(this.trailAt - i, TRAIL);
         float x = (float)(this.trailX[at] - hop.x);
         float a = 1.0F - i / (float)this.trailLength;
         float b = 1.0F - (i + 1) / (float)this.trailLength;
         this.band(px, py, 0.0F, 0.42F * a, Look.alpha(style.color(w, 1.0F - a, this.time), a * a * 0.55F), x, this.trailY[at], 0.0F, 0.42F * b, Look.alpha(style.color(w, 1.0F - b, this.time), b * b * 0.55F));
         px = x;
         py = this.trailY[at];
      }
   }
}
