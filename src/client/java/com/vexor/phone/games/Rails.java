package com.vexor.phone.games;

import com.vexor.phone.gfx.Mesh;
import com.vexor.phone.ui.Look;

/**
 * Die Laender mit Gleisen: Schotter, Schwellen und Schienen, das Land links und rechts davon, Fluesse, Signale und Zuege.
 * Alles entsteht aus der Nummer der Stelle, nichts davon wird gespeichert.
 */
class Rails extends Stage {
   /** Halbe Breite des Schotters; danach Bordstein und drei Stufen Land. */
   private static final float BED = 2.4F;
   private static final float KERB = 2.8F;
   private static final float ONE = 4.4F;
   private static final float TWO = 7.6F;
   private static final float THREE = 14.0F;
   private static final float WIDE = 48.0F;
   private static final float DIP = -0.12F;
   private static final float WATER = -0.95F;
   /** So viele Platten lang bleibt das Land gleich hoch. */
   private static final int CELL = 5;
   private static final float SPAN = CELL * SLAB;
   private static final float BLOCK = 0.8F;
   private static final int WHITE = 0xFFFFFFFF;
   private static final int STEEL = 0xFF8E98A6;
   private static final int DARK = 0xFF2C3038;
   private static final int GLASS = 0xFF1C2D45;
   private static final int HAY = Blocks.of("hay_block_side");
   private static final int HAY_TOP = Blocks.of("hay_block_top");
   float time;
   private int first;
   private int[] gaps = new int[128];

   Rails(String label) {
      super(label);
      this.soft = false;
   }

   static World world(double z) {
      return World.at((int)Math.floor(Math.max(0.0, z) / Run.WORLD));
   }

   private int gap(int slab) {
      int at = slab - this.first;
      return at >= 0 && at < this.gaps.length ? this.gaps[at] : 0;
   }

   private static float height(int cell, int side, int strip) {
      int h = hash(cell * 2 + (side + 1) / 2 + 57);
      float one = BLOCK * (h % 3);
      return strip == 1 ? one : one + BLOCK * (1 + h / 7 % 3);
   }

   /** Alles, was zu den Gleisen gehoert, ausser den Hindernissen. */
   void land(Run run, float lo, float hi) {
      this.first = (int)Math.floor((run.z + lo) / SLAB);
      int last = (int)Math.floor((run.z + hi) / SLAB);
      int n = last - this.first + 2;
      if (this.gaps.length < n) {
         this.gaps = new int[n + 16];
      }

      boolean rails = false;

      for (int i = 0; i < this.gaps.length; i++) {
         double at = (this.first + i) * (double)SLAB;
         rails |= i < n && world(at).rails;
         this.gaps[i] = i < n ? run.gap(at + SLAB * 0.5) : 0;
      }

      if (!rails) {
         return;
      }

      for (int i = last; i >= this.first; i--) {
         World w = world(i * (double)SLAB);
         if (w.rails) {
            this.slab(i, (float)(run.z - i * (double)SLAB), w);
         }
      }

      this.sleepers(run, lo, hi);
      this.steel(run, last);
      this.signals(run, lo, hi);
      this.scenery(run, lo, hi);
      if (run.z < 60.0) {
         // Am Anfang wartet nebenan ein Zug.
         this.train(-Run.LANE, (float)run.z + 21.2F, 18.0F, 16, world(0.0), 2);
      }
   }

   // ------------------------------------------------------------ Boden

   private void ground(float x0, float z0, float x1, float z1, float y, int block, int color, boolean far) {
      if (far) {
         this.flat(x0, z0, x1, z1, y, times(Blocks.tone(block), color), Mesh.COLOR);
      } else {
         this.top(x0, z0, x1, z1, y, block, color);
      }
   }

   private void slab(int i, float z0, World w) {
      float z1 = z0 - SLAB;
      boolean far = Math.abs(this.eye.z - z0) > 46.0F;
      boolean river = this.gap(i) != 0;
      boolean beyond = this.gap(i + 1) != 0;
      boolean on = world((i + 1) * (double)SLAB).rails;
      boolean begins = i > 0 && !world((i - 1) * (double)SLAB).rails;
      int cell = Math.floorDiv(i, CELL);
      int next = Math.floorDiv(i + 1, CELL);
      int h = hash(i * 7 + 3);
      int plain = dim(WHITE, 0.9F + part(h, 1) * 0.1F);
      int green = dim(w.grass, 0.92F + part(h, 2) * 0.12F);
      if (river) {
         this.water(i, z0, z1, w);
         this.bridge(i, z0, z1, w);
      } else {
         this.ground(-BED, z0, BED, z1, DIP, w.bed, plain, far);

         for (int s = -1; s <= 1; s += 2) {
            this.ground(s < 0 ? -KERB : BED, z0, s < 0 ? -BED : KERB, z1, 0.06F, w.curb, plain, far);
            if (!far) {
               this.along(z0, z1, DIP, 0.06F, s * BED, s < 0, w.curb, dim(plain, 0.88F), 1.0F);
            }
         }

         this.edges(i, z0, z1, w, on);
      }

      if (on) {
         this.step(-KERB, KERB, river ? WATER : DIP, beyond ? WATER : DIP, z1, w, plain, far);
      }

      for (int s = -1; s <= 1; s += 2) {
         float a = river ? WATER : 0.0F;
         float b = river ? WATER : height(cell, s, 1);
         float c = river ? WATER : height(cell, s, 2);
         if (!river) {
            this.ground(s < 0 ? -ONE : KERB, z0, s < 0 ? -KERB : ONE, z1, a, w.bank, green, far);
            this.ground(s < 0 ? -TWO : ONE, z0, s < 0 ? -ONE : TWO, z1, b, w.bank, green, far);
            this.ground(s < 0 ? -THREE : TWO, z0, s < 0 ? -TWO : THREE, z1, c, w.bank, green, far);
            this.flat(s < 0 ? -WIDE : THREE, z0, s < 0 ? -THREE : WIDE, z1, c, times(Blocks.tone(w.bank), green), Mesh.COLOR);
            this.wall(z0, z1, a, b, s * ONE, s < 0, w, plain);
            this.wall(z0, z1, b, c, s * TWO, s < 0, w, plain);
            if (!far) {
               this.tufts(i, s, z0, w);
            }
         }

         if (on) {
            float a2 = beyond ? WATER : 0.0F;
            float b2 = beyond ? WATER : height(next, s, 1);
            float c2 = beyond ? WATER : height(next, s, 2);
            this.step(s < 0 ? -ONE : KERB, s < 0 ? -KERB : ONE, a, a2, z1, w, plain, far);
            this.step(s < 0 ? -TWO : ONE, s < 0 ? -ONE : TWO, b, b2, z1, w, plain, far);
            this.step(s < 0 ? -THREE : TWO, s < 0 ? -TWO : THREE, c, c2, z1, w, plain, far);
            this.step(s < 0 ? -WIDE : THREE, s < 0 ? -THREE : WIDE, c, c2, z1, w, plain, true);
         }

         if (begins) {
            // Wo das Leere endet, faengt das Land mit einer Klippe an.
            this.step(s < 0 ? -ONE : 0.0F, s < 0 ? 0.0F : ONE, -4.0F, DIP, z0, w, plain, false);
            this.step(s < 0 ? -TWO : ONE, s < 0 ? -ONE : TWO, -4.0F, b, z0, w, plain, false);
            this.step(s < 0 ? -THREE : TWO, s < 0 ? -TWO : THREE, -4.0F, c, z0, w, plain, false);
         }
      }
   }

   /** Stufe zwischen zwei Platten: zu sehen ist sie nur von der tieferen Seite aus. */
   private void step(float x0, float x1, float here, float there, float z, World w, int color, boolean far) {
      if (Math.abs(here - there) < 0.01F) {
         return;
      }

      boolean near = there > here;
      if (near ? this.eye.z <= z : this.eye.z >= z) {
         return;
      }

      float lo = Math.min(here, there);
      float hi = Math.max(here, there);
      if (far) {
         this.panel(x0, lo, x1, hi, z, near ? 1.0F : -1.0F, times(Blocks.tone(w.bankSide), color), Mesh.COLOR);
         return;
      }

      float edge = Math.max(lo, hi - BLOCK);
      this.across(x0, x1, edge, hi, z, near, w.bankEdge, color, 1.0F);
      if (edge > lo + 0.01F) {
         this.across(x0, x1, lo, edge, z, near, w.bankSide, color, 0.7F);
      }
   }

   private void wall(float z0, float z1, float y0, float y1, float x, boolean toRight, World w, int color) {
      if (y1 < y0 + 0.01F || (toRight ? this.eye.x < x : this.eye.x > x)) {
         return;
      }

      float edge = Math.max(y0, y1 - BLOCK);
      this.along(z0, z1, edge, y1, x, toRight, w.bankEdge, color, 1.0F);
      if (edge > y0 + 0.01F) {
         this.along(z0, z1, y0, edge, x, toRight, w.bankSide, color, 0.8F);
      }
   }

   /** Ufer: rote Leiste vor der Luecke, helle danach, dazu blinkende Pfosten. */
   private void edges(int i, float z0, float z1, World w, boolean on) {
      int ahead = on ? this.gap(i + 1) : 0;
      int behind = this.gap(i - 1);

      for (int l = 0; l < 3; l++) {
         float x = Run.lane(l);
         if ((ahead >> l & 1) != 0) {
            this.stripes(x - 0.82F, x + 0.82F, z1 + 0.34F, z1, 0.02F, w.warn);
         }

         if ((behind >> l & 1) != 0) {
            this.lamp(x - 0.82F, DIP, z0, x + 0.82F, 0.04F, z0 - 0.12F, w.accent);
         }
      }

      if (ahead != 0) {
         boolean lit = (int)(this.time * 3.4F) % 2 == 0;

         for (int s = -1; s <= 1; s += 2) {
            float x = s * 2.6F;
            this.plain(x - 0.06F, 0.0F, z1 + 0.3F, x + 0.06F, 0.95F, z1 + 0.18F, DARK);
            this.lamp(x - 0.12F, 0.95F, z1 + 0.36F, x + 0.12F, 1.19F, z1 + 0.12F, lit == s < 0 ? w.warn : dim(w.warn, 0.35F));
            if (lit == s < 0) {
               this.halo(x, 1.07F, z1 + 0.4F, 0.7F, Look.alpha(w.warn, 0.6F));
            }
         }
      }
   }

   /** Warnstreifen auf dem Boden. */
   private void stripes(float x0, float x1, float z0, float z1, float y, int color) {
      this.flat(x0, z0, x1, z1, y, 0xFFF6F6F6, Mesh.GLOW);
      Mesh m = this.solid;
      m.face(0.0F, 1.0F, 0.0F, color, Mesh.GLOW, 0.0F);
      float part = (x1 - x0) / 6.0F;

      for (int i = 0; i < 3; i++) {
         float a = x0 + i * 2.0F * part;
         m.corner(a + part, y + 0.004F, z1);
         m.corner(a, y + 0.004F, z0);
         m.corner(a + part, y + 0.004F, z0);
         m.corner(a + 2.0F * part, y + 0.004F, z1);
      }
   }

   private void water(int i, float z0, float z1, World w) {
      this.flat(-WIDE, z0, WIDE, z1, WATER, dim(w.water, 0.9F + 0.08F * (float)Math.sin(this.time * 1.7F + i * 1.9F)), Mesh.GLOW);
      int light = mixed(w.water, WHITE, 0.5F);

      for (int k = 0; k < 7; k++) {
         int h = hash(i * 13 + k);
         float x = (part(h, 1) * 26.0F + this.time * (0.8F + part(h, 2) * 1.2F)) % 26.0F - 13.0F;
         float z = z0 - SLAB * part(h, 3) * 0.9F;
         this.flat(x, z, x + 0.5F + part(h, 4) * 1.4F, z - 0.08F, WATER + 0.02F, light, Mesh.GLOW);
      }
   }

   /** Was von der Bruecke noch steht. */
   private void bridge(int i, float z0, float z1, World w) {
      int gap = this.gap(i);

      for (int l = 0; l < 3; l++) {
         if ((gap >> l & 1) != 0) {
            continue;
         }

         float x = Run.lane(l);
         this.top(x - 0.8F, z0, x + 0.8F, z1, DIP, w.sleeper, 0xFFD0D0D0);
         if (this.eye.x < x - 0.8F) {
            this.along(z0, z1, DIP - 0.35F, DIP, x - 0.8F, false, w.trunk, 0xFFC4C4C4, 1.0F);
         } else if (this.eye.x > x + 0.8F) {
            this.along(z0, z1, DIP - 0.35F, DIP, x + 0.8F, true, w.trunk, 0xFFC4C4C4, 1.0F);
         }

         if (Math.floorMod(i, 2) == 0) {
            this.box(x - 0.6F, WATER - 0.4F, z0 - 0.5F, x + 0.6F, DIP - 0.35F, z0 - 1.0F, w.trunk, w.trunk, 0xFFA8A8A8, 1.0F);
         }
      }
   }

   private void sleepers(Run run, float lo, float hi) {
      int from = (int)Math.floor(run.z + Math.max(lo, -44.0F));
      int to = (int)Math.floor(run.z + Math.min(hi, 38.0F));

      for (int i = to; i >= from; i--) {
         World w = world(i);
         if (!w.rails) {
            continue;
         }

         float z = (float)(run.z - i) - 0.5F;
         float d = Math.abs(this.eye.z - z);
         if (d > 40.0F) {
            continue;
         }

         int gap = this.gap((int)Math.floor((i + 0.5) / SLAB));
         float a = z + 0.18F;
         float b = z - 0.18F;

         for (int l = 0; l < 3; l++) {
            if ((gap >> l & 1) != 0) {
               continue;
            }

            float x = Run.lane(l);
            int c = dim(WHITE, 0.72F + part(hash(i * 3 + l), 1) * 0.28F);
            if (d < 25.0F) {
               this.top(x - 0.68F, a, x + 0.68F, b, 0.0F, w.sleeper, c);
               if (this.eye.z > a) {
                  this.across(x - 0.68F, x + 0.68F, DIP, 0.0F, a, true, w.sleeper, dim(c, 0.62F), 1.0F);
               } else if (this.eye.z < b) {
                  this.across(x - 0.68F, x + 0.68F, DIP, 0.0F, b, false, w.sleeper, dim(c, 0.62F), 1.0F);
               }
            } else {
               // In der Ferne gehen sie im Schotter auf, sonst flimmern sie.
               int plain = mixed(times(Blocks.tone(w.sleeper), c), Blocks.tone(w.bed), (d - 25.0F) / 15.0F);
               this.flat(x - 0.68F, a, x + 0.68F, b, 0.0F, plain, Mesh.COLOR);
            }
         }
      }
   }

   /** Je Schiene ein langes Band, unterbrochen nur an den Luecken. */
   private void steel(Run run, int last) {
      for (int l = 0; l < 3; l++) {
         int end = Integer.MIN_VALUE;

         for (int i = last; i >= this.first - 1; i--) {
            boolean on = i >= this.first && world(i * (double)SLAB).rails && (this.gap(i) >> l & 1) == 0;
            if (on && end == Integer.MIN_VALUE) {
               end = i;
            } else if (!on && end != Integer.MIN_VALUE) {
               float z0 = (float)(run.z - (i + 1) * (double)SLAB);
               float z1 = (float)(run.z - (end + 1) * (double)SLAB);

               for (int s = -1; s <= 1; s += 2) {
                  float x = Run.lane(l) + s * 0.5F;
                  this.flat(x - 0.05F, z0, x + 0.05F, z1, 0.1F, STEEL, Mesh.COLOR);
                  boolean right = this.eye.x > x;
                  this.pane(x + (right ? 0.05F : -0.05F), z0, z1, 0.0F, 0.1F, right ? 1.0F : -1.0F, 0xFF5B636F, Mesh.COLOR);
               }

               end = Integer.MIN_VALUE;
            }
         }
      }
   }

   // ------------------------------------------------------------ Signale

   private static boolean blocked(Run run, int lane, double at) {
      for (Run.Thing t : run.things) {
         if (!t.gone && t.lane == lane && (t.kind == Run.TOWER || t.kind == Run.SLED && !t.ramp)) {
            double from = t.front(run.z);
            if (from < at + 28.0 && from + t.length > at - 1.0) {
               return true;
            }
         }
      }

      return false;
   }

   /** Signalbruecke: rot heisst, in dieser Spur kommt gleich etwas, durch das man nicht durchkommt. */
   private void signals(Run run, float lo, float hi) {
      for (int k = (int)Math.ceil((run.z + lo - 20.0) / 48.0); k * 48.0 + 20.0 < run.z + hi; k++) {
         double at = k * 48.0 + 20.0;
         double into = Math.floorMod((long)at, (long)Run.WORLD);
         World w = world(at);
         float z = (float)(run.z - at);
         if (!w.rails || at > 100.0 && (into < 16.0 || into > Run.WORLD - 16.0F) || run.gap(at) != 0 || Math.abs(z - this.eye.z) < 0.6F) {
            continue;
         }

         for (int s = -1; s <= 1; s += 2) {
            float x = s * 3.2F;
            this.box(x - 0.2F, 0.0F, z + 0.2F, x + 0.2F, 9.0F, z - 0.2F, w.tower, w.towerTop, 0xFFE8E8E8, 0.7F);
         }

         this.box(-3.6F, 8.7F, z + 0.24F, 3.6F, 9.1F, z - 0.24F, w.tower, w.towerTop, WHITE, 1.0F);

         for (int l = 0; l < 3; l++) {
            float x = Run.lane(l);
            int c = blocked(run, l, at) ? 0xFFFF4B4B : 0xFF55F58E;
            this.plain(x - 0.27F, 8.0F, z + 0.14F, x + 0.27F, 8.72F, z - 0.14F, 0xFF20242C);
            this.lamp(x - 0.17F, 8.17F, z + 0.17F, x + 0.17F, 8.51F, z + 0.14F, c);
            this.shine(x, 8.34F, z + 0.24F, 0.85F, Look.alpha(c, 0.75F));
         }
      }
   }

   // ------------------------------------------------------------ Landschaft

   /** Kleines am Wegrand. */
   private void tufts(int i, int side, float z0, World w) {
      int h = hash(i * 31 + side * 7 + 5);
      if (part(h, 1) > 0.36F) {
         return;
      }

      float x = side * (3.05F + part(h, 2) * 1.1F);
      float z = z0 - part(h, 3) * 1.4F;
      switch (w.scene) {
         case World.MEADOW, World.CHERRY -> {
            int[] colors = w.scene == World.MEADOW ? new int[]{0xFFFF5A5A, 0xFFFFD94A, 0xFFFFFFFF, 0xFF7FA6FF} : new int[]{0xFFFFB6D6, 0xFFFFFFFF, 0xFFF58BBB};

            for (int k = 0; k < 2; k++) {
               float px = x + (part(h, 6 + k) - 0.5F) * 0.7F;
               float pz = z - part(h, 9 + k) * 0.4F;
               this.plain(px - 0.02F, 0.0F, pz + 0.02F, px + 0.02F, 0.24F, pz - 0.02F, 0xFF4E9A3C);
               this.plain(px - 0.07F, 0.24F, pz + 0.07F, px + 0.07F, 0.36F, pz - 0.07F, colors[(h >> 4 + k) % colors.length]);
            }
         }
         case World.NETHER -> this.crystal(x, 0.16F, z, 0.09F, 0.22F + 0.05F * (float)Math.sin(this.time * 9.0F + i), this.time * 2.0F, w.accent);
         case World.SNOW -> this.box(x - 0.3F, 0.0F, z + 0.26F, x + 0.3F, 0.22F, z - 0.26F, w.bank, w.bank, WHITE, 1.0F);
         default -> {
            // Tang, der sich im Wasser wiegt
            float sway = (float)Math.sin(this.time * 1.3F + i) * 0.09F;

            for (int k = 0; k < 4; k++) {
               float px = x + sway * k * k * 0.3F;
               this.plain(px - 0.05F, k * 0.3F, z + 0.05F, px + 0.05F, k * 0.3F + 0.3F, z - 0.05F, k % 2 == 0 ? 0xFF2E9C6A : 0xFF3BB87C);
            }
         }
      }
   }

   private void scenery(Run run, float lo, float hi) {
      int from = (int)Math.floor((run.z + lo) / SPAN);
      int to = (int)Math.floor((run.z + hi) / SPAN);

      for (int cell = to; cell >= from; cell--) {
         World w = world(cell * (double)SPAN);
         if (!w.rails || !world((cell + 1) * (double)SPAN).rails) {
            continue;
         }

         for (int s = -1; s <= 1; s += 2) {
            int h = hash(cell * 2 + (s + 1) / 2 + 911);
            double at = cell * (double)SPAN + 2.8 + part(h, 1) * 2.4;
            if (run.gap(at - 2.4) == 0 && run.gap(at) == 0 && run.gap(at + 2.4) == 0) {
               this.place(h, s, (float)(run.z - at), w, height(cell, s, 1), height(cell, s, 2), cell);
            }
         }
      }
   }

   private void place(int h, int side, float z, World w, float low, float high, int cell) {
      float r = part(h, 2);
      float near = side * (5.7F + r * 0.7F);
      float far = side * (10.2F + r * 1.6F);
      int kind = h / 5 % 10;
      switch (w.scene) {
         case World.MEADOW -> {
            switch (kind) {
               case 0, 1, 2 -> this.tree(far, high, z, true, w, h);
               case 3, 4 -> this.tree(near, low, z, false, w, h);
               case 5, 6 -> this.house(far, high, z, side, w, h);
               case 7 -> this.windmill(far, high, z, w, h);
               case 8 -> {
                  this.bales(near, low, z, h);
                  this.tree(far, high, z - 1.0F, true, w, h);
               }
               default -> {
                  this.tree(near, low, z + 1.6F, false, w, h);
                  this.tree(far, high, z - 1.2F, true, w, h + 3);
               }
            }

            if (side < 0) {
               this.wires(z, cell, h);
            }
         }
         case World.CHERRY -> {
            switch (kind) {
               case 0, 1, 2, 3 -> this.tree(far, high, z, true, w, h);
               case 4, 5, 6 -> this.tree(near, low, z, false, w, h);
               case 7 -> this.house(far, high, z, side, w, h);
               default -> this.lantern(near, low, z, w);
            }
         }
         case World.NETHER -> {
            switch (kind) {
               case 0, 1, 2 -> this.fungus(far, high, z, 1.0F, w, h);
               case 3, 4 -> this.fungus(near, low, z, 0.62F, w, h);
               case 5, 6 -> this.lavafall(far, high, z, side, w, h);
               default -> this.columns(kind == 7 ? near : far, kind == 7 ? low : high, z, w, h);
            }
         }
         case World.SNOW -> {
            switch (kind) {
               case 0, 1, 2 -> this.tree(far, high, z, true, w, h);
               case 3, 4 -> this.tree(near, low, z, false, w, h);
               case 5, 6 -> this.spike(kind == 5 ? near : far, kind == 5 ? low : high, z, w, h);
               case 7 -> this.snowman(near, low, z, side);
               default -> this.house(far, high, z, side, w, h);
            }
         }
         default -> {
            switch (kind) {
               case 0, 1, 2, 3 -> this.coral(near, low, z, h);
               case 4, 5, 6 -> this.coral(far, high, z, h);
               case 7, 8 -> this.pillar(near, low, z, w);
               default -> this.columns(far, high, z, w, h);
            }

            this.bubbles(near, low, z, h);
         }
      }
   }

   private void tree(float x, float y, float z, boolean big, World w, int h) {
      float t = big ? 0.4F : 0.24F;
      float trunk = (big ? 2.4F : 1.5F) + (h % 3) * 0.4F;
      if (w.scene == World.SNOW) {
         // Fichte mit Schnee auf jeder Stufe
         float s = big ? 1.0F : 0.62F;
         this.box(x - t, y, z + t, x + t, y + 1.2F * s, z - t, w.trunk, w.trunk, WHITE, 0.7F);

         for (int k = 0; k < 4; k++) {
            float half = (2.0F - k * 0.45F) * s;
            float low = y + (0.9F + k * 1.15F) * s;
            this.box(x - half, low, z + half, x + half, low + 0.85F * s, z - half, w.leaf, w.bank, w.leafTint, 0.55F);
         }

         return;
      }

      this.box(x - t, y, z + t, x + t, y + trunk, z - t, w.trunk, w.trunk, WHITE, 0.7F);
      float half = big ? 2.0F : 1.2F;
      float high = big ? 1.6F : 1.2F;
      float base = y + trunk - 0.6F;
      this.box(x - half, base, z + half, x + half, base + high, z - half, w.leaf, w.leaf, w.leafTint, 0.62F);
      float up = half * 0.62F;
      this.box(x - up, base + high, z + up, x + up, base + high * 1.8F, z - up, w.leaf, w.leaf, dim(w.leafTint, 1.08F), 0.9F);
      if (w.scene == World.CHERRY && big) {
         // Zweite, tiefere Krone zur Seite
         float s = h % 2 == 0 ? 1.7F : -1.7F;
         this.box(x + s - 1.0F, base - 0.5F, z + 1.5F, x + s + 1.0F, base + 0.6F, z - 0.9F, w.leaf, w.leaf, w.leafTint, 0.6F);
      }
   }

   private void house(float x, float y, float z, int side, World w, int h) {
      float a = 2.0F;
      float wall = 2.4F;
      this.box(x - a, y, z + a, x + a, y + wall, z - a, w.wall, w.wall, WHITE, 0.8F);

      // Balken an den Ecken
      for (int i = -1; i <= 1; i += 2) {
         this.box(x + i * a - 0.14F, y, z + a + 0.06F, x + i * a + 0.14F, y + wall, z + a - 0.2F, w.trunk, w.trunk, WHITE, 0.9F);
         this.box(x + i * a - 0.14F, y, z - a + 0.2F, x + i * a + 0.14F, y + wall, z - a - 0.06F, w.trunk, w.trunk, WHITE, 0.9F);
      }

      for (int k = 0; k < 3; k++) {
         float half = 2.4F - k * 0.8F;
         this.box(x - half, y + wall + k * 0.55F, z + 2.3F, x + half, y + wall + (k + 1) * 0.55F, z - 2.3F, w.roof, w.roof, WHITE, 1.0F);
      }

      boolean day = w.scene == World.MEADOW;
      int light = day ? GLASS : 0xFFFFE3A0;
      float face = x - side * (a + 0.012F);

      for (int i = -1; i <= 1; i += 2) {
         float at = z + i * 1.05F;
         this.pane(face, at + 0.36F, at - 0.36F, y + 1.05F, y + 1.75F, -side, 0xFF6B4A2C, Mesh.COLOR);
         this.pane(face - side * 0.012F, at + 0.28F, at - 0.28F, y + 1.13F, y + 1.67F, -side, light, Mesh.GLOW);
      }

      this.panel(x - 0.42F, y, x + 0.42F, y + 1.55F, z + a + 0.012F, 1.0F, 0xFF6B4A2C, Mesh.COLOR);
      this.panel(x - 1.55F, y + 1.05F, x - 0.85F, y + 1.75F, z + a + 0.012F, 1.0F, light, Mesh.GLOW);
      this.panel(x + 0.85F, y + 1.05F, x + 1.55F, y + 1.75F, z + a + 0.012F, 1.0F, light, Mesh.GLOW);
      if (!day) {
         this.halo(x - side * (a + 0.2F), y + 1.4F, z, 2.2F, Look.alpha(0xFFFFC870, 0.32F));
      }

      if (h % 2 == 0) {
         float cx = x + side * 0.9F;
         this.box(cx - 0.3F, y + 3.2F, z + 0.9F, cx + 0.3F, y + 4.6F, z + 0.3F, w.tower, w.tower, WHITE, 1.0F);

         for (int k = 0; k < 3; k++) {
            float up = (this.time * 0.35F + k / 3.0F) % 1.0F;
            this.halo(cx + up * 0.7F, y + 4.8F + up * 1.9F, z + 0.6F, 0.35F + up * 0.6F, Look.alpha(0xFFE8ECF2, 0.34F * (1.0F - up)));
         }
      }
   }

   private void windmill(float x, float y, float z, World w, int h) {
      this.box(x - 1.4F, y, z + 1.4F, x + 1.4F, y + 2.4F, z - 1.4F, w.tower, w.tower, WHITE, 0.8F);
      this.box(x - 1.1F, y + 2.4F, z + 1.1F, x + 1.1F, y + 5.2F, z - 1.1F, w.wall, w.wall, WHITE, 1.0F);
      this.box(x - 1.35F, y + 5.2F, z + 1.35F, x + 1.35F, y + 5.75F, z - 1.35F, w.roof, w.roof, WHITE, 1.0F);
      this.box(x - 0.8F, y + 5.75F, z + 0.8F, x + 0.8F, y + 6.4F, z - 0.8F, w.roof, w.roof, WHITE, 1.0F);
      this.panel(x - 0.4F, y, x + 0.4F, y + 1.5F, z + 1.412F, 1.0F, 0xFF6B4A2C, Mesh.COLOR);
      this.panel(x - 0.3F, y + 3.0F, x + 0.3F, y + 3.6F, z + 1.112F, 1.0F, GLASS, Mesh.GLOW);
      float hub = y + 4.75F;
      float front = z + 1.5F;
      this.plain(x - 0.18F, hub - 0.18F, front, x + 0.18F, hub + 0.18F, z + 1.1F, 0xFF5A4632);
      Mesh m = this.solid;
      m.push();
      m.pose.translate(x, hub, front).rotateZ(this.time * 0.8F + h % 7);

      for (int k = 0; k < 4; k++) {
         m.pose.rotateZ((float)Math.PI * 0.5F);
         m.face(0.0F, 0.0F, 1.0F, 0xFF6E5438, Mesh.COLOR, 0.0F);
         m.corner(-0.05F, 3.1F, 0.0F);
         m.corner(-0.05F, 0.0F, 0.0F);
         m.corner(0.05F, 0.0F, 0.0F);
         m.corner(0.05F, 3.1F, 0.0F);
         m.color(0xFFF4EEDF);
         m.corner(0.05F, 3.0F, -0.02F);
         m.corner(0.05F, 0.6F, -0.02F);
         m.corner(0.72F, 0.6F, -0.02F);
         m.corner(0.72F, 3.0F, -0.02F);
      }

      m.pop();
   }

   private void bales(float x, float y, float z, int h) {
      this.box(x - 0.8F, y, z + 0.6F, x, y + 0.8F, z - 0.4F, HAY, HAY_TOP, WHITE, 0.7F);
      this.box(x + 0.05F, y, z + 0.5F, x + 0.85F, y + 0.8F, z - 0.5F, HAY, HAY_TOP, 0xFFF2F2F2, 0.7F);
      if (h % 2 == 0) {
         this.box(x - 0.4F, y + 0.8F, z + 0.5F, x + 0.4F, y + 1.6F, z - 0.4F, HAY, HAY_TOP, WHITE, 0.9F);
      }
   }

   /** Masten mit zwei Draehten von einem zum naechsten. */
   private void wires(float z, int cell, int h) {
      float at = z - 2.8F + part(h, 1) * 2.4F + 2.8F;
      float x = -3.9F;
      this.plain(x - 0.09F, 0.0F, at + 0.09F, x + 0.09F, 5.4F, at - 0.09F, 0xFF6B5138);
      this.plain(x - 0.62F, 4.8F, at + 0.05F, x + 0.62F, 4.92F, at - 0.05F, 0xFF5B452F);

      for (int s = -1; s <= 1; s += 2) {
         float wx = x + s * 0.55F;
         this.plain(wx - 0.05F, 4.92F, at + 0.05F, wx + 0.05F, 5.08F, at - 0.05F, 0xFFDFE7EC);
         this.line(wx, 5.02F, at, wx, 4.62F, at - SPAN * 0.5F);
         this.line(wx, 4.62F, at - SPAN * 0.5F, wx, 5.02F, at - SPAN);
      }
   }

   private void line(float ax, float ay, float az, float bx, float by, float bz) {
      Mesh m = this.solid;
      m.face(0.0F, 1.0F, 0.0F, 0xFF39414D, Mesh.GLOW, 0.0F);
      m.corner(ax - 0.014F, ay, az);
      m.corner(ax + 0.014F, ay, az);
      m.corner(bx + 0.014F, by, bz);
      m.corner(bx - 0.014F, by, bz);
   }

   private void lantern(float x, float y, float z, World w) {
      this.box(x - 0.4F, y, z + 0.4F, x + 0.4F, y + 0.35F, z - 0.4F, w.rock, w.rock, WHITE, 0.9F);
      this.box(x - 0.18F, y + 0.35F, z + 0.18F, x + 0.18F, y + 1.3F, z - 0.18F, w.rock, w.rock, WHITE, 0.9F);
      this.lamp(x - 0.26F, y + 1.3F, z + 0.26F, x + 0.26F, y + 1.78F, z - 0.26F, 0xFFFFE2A0);
      this.box(x - 0.5F, y + 1.78F, z + 0.5F, x + 0.5F, y + 2.0F, z - 0.5F, w.rock, w.rock, WHITE, 1.0F);
      this.halo(x, y + 1.54F, z, 1.8F, Look.alpha(0xFFFFCE7A, 0.5F));
   }

   private void fungus(float x, float y, float z, float s, World w, int h) {
      float trunk = (3.0F + (h % 3) * 0.7F) * s;
      float half = 2.0F * s;
      this.box(x - 0.4F * s, y, z + 0.4F * s, x + 0.4F * s, y + trunk, z - 0.4F * s, w.trunk, w.trunk, WHITE, 0.7F);
      this.box(x - half, y + trunk - 0.4F * s, z + half, x + half, y + trunk + 0.9F * s, z - half, w.leaf, w.leaf, WHITE, 0.62F);
      this.box(x - half * 0.6F, y + trunk + 0.9F * s, z + half * 0.6F, x + half * 0.6F, y + trunk + 1.7F * s, z - half * 0.6F, w.leaf, w.leaf, WHITE, 0.9F);

      for (int k = 0; k < 3; k++) {
         float px = x + (part(h, 11 + k) - 0.5F) * 3.0F * s;
         float a = 0.2F * s;
         this.lamp(px - a, y + trunk + (0.1F + k * 0.12F) * s, z + half + 0.03F, px + a, y + trunk + (0.5F + k * 0.12F) * s, z + half - 0.1F, 0xFFFFB45C);
      }

      this.halo(x, y + trunk, z + half, 1.7F * s, Look.alpha(0xFFFF9A3C, 0.28F));
   }

   private void columns(float x, float y, float z, World w, int h) {
      for (int k = 0; k < 3; k++) {
         float s = 0.55F - k * 0.09F;
         float px = x + (k - 1) * 0.95F;
         float pz = z + (part(h, 21 + k) - 0.5F) * 1.4F;
         float high = 1.2F + part(h, 25 + k) * 3.4F;
         this.box(px - s, y, pz + s, px + s, y + high, pz - s, w.rock, w.rock, WHITE, 0.6F);
      }
   }

   private void lavafall(float x, float y, float z, int side, World w, int h) {
      float high = 5.0F + part(h, 31) * 1.8F;
      this.box(x - 1.6F, y, z + 1.6F, x + 1.6F, y + high, z - 1.6F, w.bankSide, w.rock, 0xFFE0E0E0, 0.6F);
      this.box(x - 1.0F, y + high, z + 1.0F, x + 1.0F, y + high + 0.9F, z - 1.0F, w.rock, w.rock, WHITE, 1.0F);
      float fx = x - side * 1.63F;
      float flow = this.time * 1.6F % 1.6F;
      this.pane(fx, z + 0.55F, z - 0.55F, y, y + high, -side, w.water, Mesh.GLOW);
      this.panel(x - 0.6F, y, x + 0.6F, y + high, z + 1.63F, 1.0F, w.water, Mesh.GLOW);

      for (float at = high - flow; at > 0.2F; at -= 1.6F) {
         float to = Math.max(0.0F, at - 0.5F);
         this.pane(fx - side * 0.01F, z + 0.4F, z - 0.2F, y + to, y + at, -side, 0xFFFFD36A, Mesh.GLOW);
         this.panel(x - 0.3F, y + to, x + 0.45F, y + at, z + 1.64F, 1.0F, 0xFFFFD36A, Mesh.GLOW);
      }

      this.halo(x - side * 1.8F, y + 0.6F, z + 0.8F, 3.2F, Look.alpha(w.water, 0.5F));
   }

   private void spike(float x, float y, float z, World w, int h) {
      float s = 0.8F + part(h, 33) * 0.35F;

      for (int k = 0; k < 4; k++) {
         float half = (0.95F - k * 0.24F) * s;
         float low = y + k * 1.35F * s;
         this.box(x - half, low, z + half, x + half, low + 1.35F * s, z - half, w.rock, w.rock, WHITE, k == 0 ? 0.7F : 1.0F);
      }

      this.halo(x, y + 2.4F * s, z, 2.2F * s, Look.alpha(w.accent, 0.22F));
   }

   private void snowman(float x, float y, float z, int side) {
      int snow = 0xFFF4F9FF;
      this.plain(x - 0.55F, y, z + 0.55F, x + 0.55F, y + 0.95F, z - 0.55F, snow);
      this.plain(x - 0.42F, y + 0.95F, z + 0.42F, x + 0.42F, y + 1.65F, z - 0.42F, snow);
      this.plain(x - 0.3F, y + 1.65F, z + 0.3F, x + 0.3F, y + 2.2F, z - 0.3F, snow);
      this.plain(x - 0.42F, y + 2.2F, z + 0.42F, x + 0.42F, y + 2.28F, z - 0.42F, DARK);
      this.plain(x - 0.27F, y + 2.28F, z + 0.27F, x + 0.27F, y + 2.65F, z - 0.27F, DARK);
      this.plain(x - 0.46F, y + 1.56F, z + 0.46F, x + 0.46F, y + 1.72F, z - 0.46F, 0xFFD9434F);

      for (int k = -1; k <= 1; k += 2) {
         this.panel(x + k * 0.13F - 0.04F, y + 1.94F, x + k * 0.13F + 0.04F, y + 2.02F, z + 0.312F, 1.0F, 0xFF10131A, Mesh.GLOW);
      }

      this.plain(x - 0.05F, y + 1.8F, z + 0.6F, x + 0.05F, y + 1.9F, z + 0.3F, 0xFFFF8A2E);
   }

   private void coral(float x, float y, float z, int h) {
      int one = World.CORALS[h % World.CORALS.length];
      int two = World.CORALS[(h / 11 + 1) % World.CORALS.length];
      float high = 1.2F + part(h, 41) * 1.6F;
      this.box(x - 0.4F, y, z + 0.4F, x + 0.4F, y + high, z - 0.4F, one, one, WHITE, 0.7F);
      this.box(x + 0.4F, y + high * 0.45F, z + 0.3F, x + 1.2F, y + high * 0.45F + 0.5F, z - 0.3F, one, one, WHITE, 0.9F);
      this.box(x + 0.8F, y + high * 0.45F + 0.5F, z + 0.3F, x + 1.2F, y + high * 0.45F + 1.4F, z - 0.3F, one, one, WHITE, 1.0F);
      this.box(x - 1.3F, y, z + 0.9F, x - 0.6F, y + high * 0.6F, z + 0.2F, two, two, WHITE, 0.7F);
      this.box(x - 1.7F, y + high * 0.6F, z + 1.1F, x - 0.4F, y + high * 0.6F + 0.5F, z, two, two, WHITE, 1.0F);
   }

   private void pillar(float x, float y, float z, World w) {
      this.box(x - 0.4F, y, z + 0.4F, x + 0.4F, y + 2.0F, z - 0.4F, w.curb, w.curb, WHITE, 0.7F);
      this.box(x - 0.4F, y + 2.0F, z + 0.4F, x + 0.4F, y + 2.8F, z - 0.4F, w.hurdle, w.hurdle, 0xFFFFFFFF, 1.0F);
      this.halo(x, y + 2.4F, z, 2.0F, Look.alpha(w.accent, 0.42F));
   }

   private void bubbles(float x, float y, float z, int h) {
      for (int k = 0; k < 4; k++) {
         float up = (this.time * (0.22F + part(h, 51 + k) * 0.14F) + part(h, 55 + k)) % 1.0F;
         float s = 0.05F + part(h, 61 + k) * 0.05F;
         float px = x + (part(h, 65 + k) - 0.5F) * 1.6F + (float)Math.sin(this.time * 2.0F + k) * 0.1F;
         float py = y + up * 6.0F;
         this.lamp(px - s, py - s, z + s, px + s, py + s, z - s, 0xFFB6FFF2);
      }
   }

   // ------------------------------------------------------------ Hindernisse

   /** Absperrung zum Drueberspringen. */
   void barrier(float x, float z, Run.Thing t, World w) {
      float mid = z - t.length * 0.5F;
      this.pool(x, 0.02F, mid, 1.1F, 0.7F, 0x80000000, true);
      boolean lit = (int)(this.time * 3.0F + t.look % 2) % 2 == 0;

      for (int s = -1; s <= 1; s += 2) {
         float px = x + s * 0.6F;
         this.plain(px - 0.1F, 0.0F, mid + 0.3F, px + 0.1F, 0.08F, mid - 0.3F, DARK);
         this.plain(px - 0.05F, 0.08F, mid + 0.05F, px + 0.05F, 0.78F, mid - 0.05F, 0xFF4A505C);
         boolean on = lit == s < 0;
         this.lamp(px - 0.1F, 0.78F, mid + 0.1F, px + 0.1F, 0.95F, mid - 0.1F, on ? 0xFFFFC23A : 0xFF7A5A1C);
         if (on) {
            this.halo(px, 0.87F, mid + 0.15F, 0.6F, 0x8CFFC23A);
         }
      }

      for (int k = 0; k < 2; k++) {
         float y = k == 0 ? 0.46F : 0.14F;
         float high = k == 0 ? 0.28F : 0.2F;
         this.plain(x - 0.74F, y, mid + 0.1F, x + 0.74F, y + high, mid + 0.04F, 0xFFF7F7F7);
         this.hazard(x - 0.74F, x + 0.74F, y, y + high, mid + 0.108F, w.warn, 7);
      }
   }

   /** Schraege Streifen auf einer Flaeche quer zum Weg. */
   final void hazard(float x0, float x1, float y0, float y1, float z, int color, int n) {
      Mesh m = this.solid;
      m.face(0.0F, 0.0F, 1.0F, color, Mesh.COLOR, 0.12F);
      float part = (x1 - x0) / n;
      float lean = Math.min(part * 0.5F, (y1 - y0) * 0.6F);

      for (int i = 0; i < n; i += 2) {
         float a = x0 + i * part;
         m.corner(Math.min(x1, a + lean), y1, z);
         m.corner(a, y0, z);
         m.corner(a + part - lean * 0.3F, y0, z);
         m.corner(Math.min(x1, a + part + lean * 0.7F), y1, z);
      }
   }

   /** Kistenstapel: hier geht es nicht durch. */
   void crates(float x, float z, Run.Thing t, World w) {
      float back = z - t.length;
      this.pool(x, 0.02F, (z + back) * 0.5F, 1.25F, 1.2F, 0xA0000000, true);
      float y = 0.0F;

      for (int k = 0; k < 3; k++) {
         float half = 0.75F - k * 0.05F;
         float off = (part(t.look, 3 + k) - 0.5F) * 0.12F * k;
         float high = 1.08F + part(t.look, 7 + k) * 0.08F;
         boolean stone = (t.look >> k & 3) == 0;
         this.box(x - half + off, y, z - k * 0.04F, x + half + off, y + high, back + k * 0.04F, stone ? w.tower : w.crate, stone ? w.tower : w.crateTop, WHITE, k == 0 ? 0.6F : 0.86F);
         y += high;
      }

      this.panel(x - 0.44F, 1.06F, x + 0.44F, 1.94F, z + 0.016F, 1.0F, 0xFF31121A, Mesh.COLOR);
      this.cross(x, 1.5F, z + 0.028F);
   }

   /** Rotes Kreuz: gesperrt. */
   void cross(float x, float y, float z) {
      Mesh m = this.solid;
      m.face(0.0F, 0.0F, 1.0F, 0xFFFF5470, Mesh.GLOW, 0.0F);

      for (int s = -1; s <= 1; s += 2) {
         m.corner(x - s * 0.3F - 0.07F, y + 0.3F, z);
         m.corner(x + s * 0.3F - 0.07F, y - 0.3F, z);
         m.corner(x + s * 0.3F + 0.07F, y - 0.3F, z);
         m.corner(x - s * 0.3F + 0.07F, y + 0.3F, z);
      }

      this.shine(x, y, z + 0.06F, 0.95F, 0x59FF5470);
   }

   /**
    * Zug aus mehreren Wagen.
    *
    * @param kind 0 = steht, 1 = kommt entgegen, 2 = steht und schaut nach vorn, 3 = steht hinter einer Rampe
    */
   void train(float x, float z, float length, int look, World w, int kind) {
      float back = z - length;
      int n = Math.max(1, Math.round(length / 6.0F));
      float each = length / n;
      float head = 0.34F;
      this.pool(x, 0.02F, (z + back) * 0.5F, 1.2F, length * 0.62F, 0xB0000000, true);
      boolean load = (kind == 0 || kind == 3) && look % 5 < 2;
      int paint = w.paints[look / 7 % w.paints.length];

      for (int k = n - 1; k >= 0; k--) {
         float a = z - k * each - (k == 0 ? kind == 1 ? head : 0.0F : 0.13F);
         float b = z - (k + 1) * each + (k == n - 1 ? kind == 2 ? head : 0.0F : 0.13F);
         if (b < this.eye.z || kind == 2) {
            this.wagon(x, a, b, load, load ? w.paints[(look / 7 + k) % w.paints.length] : paint, w);
         }
      }

      if (kind == 1) {
         this.nose(x, z, 1.0F, paint, w);
      } else if (kind == 2) {
         this.nose(x, back, -1.0F, paint, w);
      } else if (kind == 0 && z < this.eye.z) {
         this.tail(x, z, load, paint, w);
      }
   }

   private void wagon(float x, float z0, float z1, boolean load, int paint, World w) {
      float l = x - 0.74F;
      float r = x + 0.74F;
      float side = this.eye.x < l ? -1.0F : this.eye.x > r ? 1.0F : 0.0F;
      this.plain(x - 0.6F, 0.26F, z0 - 0.1F, x + 0.6F, 0.5F, z1 + 0.1F, DARK);

      for (int k = 0; k < 4; k++) {
         float at = k < 2 ? z0 - 0.62F - k * 0.72F : z1 + 0.62F + (k - 2) * 0.72F;
         for (int s = -1; s <= 1; s += 2) {
            if (side == s || side == 0.0F && k == 0) {
               float px = x + s * 0.56F;
               this.plain(px - 0.08F, 0.08F, at + 0.24F, px + 0.08F, 0.46F, at - 0.24F, 0xFF14171C);
            }
         }
      }

      if (load) {
         this.box(l, 0.5F, z0 - 0.05F, r, 1.95F, z1 + 0.05F, w.crate, w.crateTop, WHITE, 0.72F);

         for (int s = -1; s <= 1; s += 2) {
            float px = x + s * 0.7F;
            this.plain(px - 0.06F, 0.48F, z0 - 0.02F, px + 0.06F, 1.95F, z0 - 0.16F, paint);
            this.plain(px - 0.06F, 0.48F, z1 + 0.16F, px + 0.06F, 1.95F, z1 + 0.02F, paint);
         }

         if (side != 0.0F) {
            float middle = (z0 + z1) * 0.5F;
            float px = side < 0.0F ? l - 0.012F : r + 0.012F;
            this.pane(px, middle + 0.07F, middle - 0.07F, 0.5F, 1.95F, side, paint, Mesh.COLOR);
            this.pane(px, z0 - 0.05F, z1 + 0.05F, 0.5F, 0.62F, side, paint, Mesh.COLOR);
         }
      } else {
         this.box(l, 0.5F, z0, r, 1.95F, z1, w.body, w.body, paint, 0.8F);
         if (side != 0.0F) {
            float px = side < 0.0F ? l - 0.012F : r + 0.012F;
            this.pane(px, z0, z1, 0.72F, 0.84F, side, 0xFFF3F6FA, Mesh.COLOR);
            int n = Math.max(2, Math.round((z0 - z1 - 0.4F) / 1.05F));
            float each = (z0 - z1 - 0.4F) / n;

            for (int k = 0; k < n; k++) {
               float a = z0 - 0.2F - k * each - 0.12F;
               float b = a - each + 0.24F;
               this.pane(px, a, b, 1.1F, 1.66F, side, GLASS, Mesh.GLOW);
               this.pane(px + side * 0.006F, a, b, 1.5F, 1.66F, side, 0xFF4F76A3, Mesh.GLOW);
            }
         }
      }

      this.box(l - 0.02F, 1.93F, z0 + 0.02F, r + 0.02F, Run.HIGH, z1 - 0.02F, w.sledTop, w.sledTop, 0xFFF4F4F4, 1.0F);
      this.lamp(l - 0.035F, Run.HIGH - 0.05F, z0, l + 0.03F, Run.HIGH + 0.02F, z1, w.accent);
      this.lamp(r - 0.03F, Run.HIGH - 0.05F, z0, r + 0.035F, Run.HIGH + 0.02F, z1, w.accent);
   }

   /** Rueckseite eines stehenden Zuges. */
   private void tail(float x, float z, boolean load, int paint, World w) {
      float f = z + 0.014F;
      if (!load) {
         this.panel(x - 0.25F, 0.56F, x + 0.25F, 1.8F, f, 1.0F, dim(paint, 0.62F), Mesh.COLOR);
         this.panel(x - 0.17F, 1.22F, x + 0.17F, 1.68F, f + 0.006F, 1.0F, GLASS, Mesh.GLOW);

         for (int s = -1; s <= 1; s += 2) {
            this.panel(x + s * 0.48F - 0.15F, 1.22F, x + s * 0.48F + 0.15F, 1.68F, f, 1.0F, GLASS, Mesh.GLOW);
         }
      }

      this.plain(x - 0.76F, 0.3F, z + 0.1F, x + 0.76F, 0.52F, z, 0xFFF7F7F7);
      this.hazard(x - 0.76F, x + 0.76F, 0.3F, 0.52F, z + 0.108F, w.warn, 9);

      for (int s = -1; s <= 1; s += 2) {
         this.lamp(x + s * 0.56F - 0.1F, 0.72F, z + 0.05F, x + s * 0.56F + 0.1F, 0.92F, z, 0xFFFF4258);
         this.shine(x + s * 0.56F, 0.82F, z + 0.1F, 0.5F, 0x8CFF4258);
      }
   }

   /** Fuehrerstand mit Scheinwerfern; {@code dir} = 1 zeigt zum Laeufer hin. */
   private void nose(float x, float z, float dir, int paint, World w) {
      boolean seen = dir > 0.0F ? this.eye.z > z : this.eye.z < z;
      float near = Math.max(z, z - dir * 0.34F);
      float far = Math.min(z, z - dir * 0.34F);
      this.box(x - 0.68F, 0.42F, near, x + 0.68F, 1.16F, far, w.body, w.body, paint, 0.85F);
      this.plain(x - 0.74F, 0.2F, near, x + 0.74F, 0.42F, far, DARK);
      if (!seen) {
         return;
      }

      float f = z + dir * 0.014F;
      float glass = z - dir * 0.34F + dir * 0.014F;
      this.panel(x - 0.6F, 1.22F, x + 0.6F, 1.78F, glass, dir, GLASS, Mesh.GLOW);
      this.panel(x - 0.6F, 1.6F, x + 0.6F, 1.78F, glass + dir * 0.006F, dir, 0xFF5B86B8, Mesh.GLOW);
      this.panel(x - 0.03F, 1.22F, x + 0.03F, 1.78F, glass + dir * 0.012F, dir, dim(paint, 0.7F), Mesh.COLOR);
      this.panel(x - 0.68F, 0.92F, x + 0.68F, 1.02F, f, dir, 0xFFF3F6FA, Mesh.COLOR);
      float flick = 0.92F + 0.08F * (float)Math.sin(this.time * 23.0F);

      for (int s = -1; s <= 1; s += 2) {
         float px = x + s * 0.44F;
         this.lamp(px - 0.13F, 0.56F, Math.max(z, z + dir * 0.05F), px + 0.13F, 0.82F, Math.min(z, z + dir * 0.05F), 0xFFFFF6D8);
         this.shine(px, 0.69F, z + dir * 0.12F, 1.05F, Look.alpha(0xFFFFEBB0, 0.72F * flick));
      }

      if (dir > 0.0F) {
         this.pool(x, 0.04F, z + 3.0F, 1.0F, 3.4F, Look.alpha(0xFFFFE7A8, 0.42F * flick), false);
         this.crystal(x, 2.24F, z - 0.7F, 0.13F, 0.18F, this.time * 6.0F, 0xFFFF5470);
         this.halo(x, 2.24F, z - 0.6F, 0.8F, 0x73FF5470);
      }
   }
}
