package com.vexor.phone.games;

import com.vexor.phone.games.Rubble.Body;
import java.util.ArrayList;
import java.util.List;

/**
 * Die Regeln von GOLEM TOSS ohne Bild. In Kristallkaefigen sitzen gefangene Lichter; Golems bringen die Tuerme zum Einsturz und
 * zerschlagen die Kaefige. Jeder Golem kann im Flug einmal etwas Eigenes: Lehm stampft, Sturm blaest, Magnet zieht.
 */
final class Toss {
   static final float WIDE = 844.0F;
   static final float FLOOR = 338.0F;
   static final float HAND_X = 128.0F;
   static final float HAND_Y = 250.0F;
   static final float PULL = 72.0F;
   static final float FORCE = 9.4F;

   static final int GROUND = 0;
   static final int WOOD = 1;
   static final int STONE = 2;
   static final int ICE = 3;
   static final int CAGE = 4;
   static final int CLAY = 10;
   static final int STORM = 11;
   static final int LODE = 12;

   /** Ereignisse fuer Klang und Funken. */
   record Event(int what, float x, float y, int kind, float power) {
   }

   static final int BROKE = 1;
   static final int FREED = 2;
   static final int KNOCK = 3;
   static final int SPECIAL = 4;

   /**
    * @param golems L = Lehm, S = Sturm, M = Magnet
    * @param par so viele Wuerfe fuer drei Sterne
    * @param plan Teile als „Art x,unten,breit,hoch"; x ist die Mitte, unten zaehlt ab dem Boden. w Holz, s Stein, i Eis, c Kaefig (nur x,unten)
    */
   record Level(String en, String de, String golems, int par, String plan) {
   }

   static final Level[] LEVELS = {
      new Level("First light", "Erstes Licht", "LLL", 1, "w520,0,12,60 w580,0,12,60 w550,60,84,12 c550,0 w550,72,12,40"),
      new Level("The gate", "Das Tor", "LLL", 1, "w500,0,14,80 w590,0,14,80 w545,80,118,12 c545,92 i545,0,16,46"),
      new Level("Two rooms", "Zwei Zimmer", "LSL", 1, "w500,0,12,56 w560,0,12,56 w620,0,12,56 w527,56,66,12 w593,56,66,12 c530,0 c590,0 w530,68,12,40 w590,68,12,40 w560,108,92,12"),
      new Level("Ice house", "Eishaus", "SLL", 1, "i520,0,12,66 i600,0,12,66 i560,66,100,12 i535,78,12,46 i585,78,12,46 i560,124,76,12 c560,78 c560,0"),
      new Level("The wall", "Die Mauer", "LLS", 2, "s470,0,26,44 s470,44,26,44 s470,88,26,30 w560,0,12,50 w620,0,12,50 w590,50,84,12 c590,0 c590,62"),
      new Level("Long table", "Langer Tisch", "MLL", 1, "w500,0,14,70 w660,0,14,70 w580,0,14,70 w536.5,70,87,12 w623.5,70,87,12 c540,82 c620,82 s580,82,16,30"),
      new Level("Watchtower", "Wachturm", "LSM", 2, "s550,0,16,60 s610,0,16,60 w580,60,92,12 w556,72,12,56 w604,72,12,56 w580,128,76,12 c580,72 c580,140"),
      new Level("Stairs", "Treppe", "LMS", 2, "s500,0,50,28 s550,0,50,56 s600,0,50,84 s650,0,50,112 c500,28 c550,56 c600,84 w650,112,12,40"),
      new Level("Twin towers of ice", "Eiszwillinge", "SLL", 2, "i490,0,12,60 i540,0,12,60 i515,60,70,12 c515,72 c515,0 i640,0,12,60 i690,0,12,60 i665,60,70,12 c665,72 c665,0"),
      new Level("Swinging roof", "Schweres Dach", "MSL", 2, "w520,0,12,72 w640,0,12,72 w580,0,16,72 w580,72,148,12 s540,84,30,24 s620,84,30,24 c580,84 c550,0 c612,0"),
      new Level("Deep cellar", "Tiefer Keller", "LLM", 2, "s500,0,18,50 s600,0,18,50 s700,0,18,50 s545.5,50,109,14 s654.5,50,109,14 c550,0 c650,0 w600,64,12,48 w660,64,12,48 w630,112,84,12 c630,64"),
      new Level("Lighthouse", "Leuchtturm", "SLML", 2, "s580,0,70,24 w556,24,12,52 w604,24,12,52 w580,76,72,12 i558,88,12,46 i602,88,12,46 w580,134,68,12 c580,24 c580,88 c580,146 w480,0,12,40 w520,0,12,40 w500,40,60,12 c500,52"),
      new Level("Bridge of sighs", "Seufzerbrücke", "LSM", 2, "s490,0,24,90 s690,0,24,90 w534,90,112,12 w646,90,112,12 s590,0,16,90 c540,102 c640,102 c545,0 i640,0,12,60"),
      new Level("Crystal hall", "Kristallhalle", "SSLM", 2, "i480,0,12,80 i560,0,12,80 i640,0,12,80 i720,0,12,80 w517,80,86,12 w600,80,80,12 w683,80,86,12 c520,0 c600,0 c680,0 i560,92,12,44 i640,92,12,44 w600,136,100,12 c600,92"),
      new Level("The old fortress", "Die alte Festung", "LMSLS", 3, "s470,0,24,100 s740,0,24,70 w540,0,12,60 w600,0,12,60 w567,60,66,12 w660,0,12,60 w633,60,66,12 c570,0 c630,0 s570,72,30,26 w610,72,12,50 w660,72,12,50 w635,122,70,12 c635,72 c635,134 s690,0,20,40 c690,40"),
   };

   final Rubble world = new Rubble();
   final Level level;
   final List<Event> events = new ArrayList<>();
   Body golem;
   boolean special;
   float pulling;
   int next;
   int cages;
   int freed;
   float flown;
   float calm;
   private boolean slam;

   Toss(int index) {
      this.level = LEVELS[index];
      Body floor = this.world.box(WIDE * 0.5F, FLOOR + 100.0F, 4000.0F, 200.0F, 0.0F);
      floor.kind = GROUND;
      floor.friction = 0.8F;
      for (String part : this.level.plan.split(" ")) {
         char what = part.charAt(0);
         String[] n = part.substring(1).split(",");
         float x = Float.parseFloat(n[0]);
         float up = Float.parseFloat(n[1]);
         float w = what == 'c' ? 26.0F : Float.parseFloat(n[2]);
         float h = what == 'c' ? 26.0F : Float.parseFloat(n[3]);
         Body b = this.world.box(x, FLOOR - up - h * 0.5F, w, h, what == 's' ? 1.5F : what == 'i' ? 0.55F : what == 'c' ? 0.6F : 0.65F);
         b.kind = what == 's' ? STONE : what == 'i' ? ICE : what == 'c' ? CAGE : WOOD;
         b.friction = what == 'i' ? 0.45F : 0.7F;
         b.most = switch (b.kind) {
            case WOOD -> 1900.0F;
            case STONE -> 5200.0F;
            case ICE -> 520.0F;
            default -> 760.0F;
         };
         b.hp = b.most;
         if (b.kind == CAGE) {
            this.cages++;
         }
      }
   }

   int golems() {
      return this.level.golems.length();
   }

   int left() {
      return this.golems() - this.next;
   }

   int kind(int i) {
      return switch (this.level.golems.charAt(i)) {
         case 'S' -> STORM;
         case 'M' -> LODE;
         default -> CLAY;
      };
   }

   static float size(int kind) {
      return kind == LODE ? 12.5F : kind == STORM ? 11.0F : 13.0F;
   }

   boolean won() {
      return this.freed >= this.cages;
   }

   /** Alle Golems sind geworfen und es bewegt sich nichts mehr. */
   boolean lost() {
      return !this.won() && this.next >= this.golems() && this.golem == null;
   }

   int stars() {
      return this.next <= this.level.par ? 3 : this.next == this.level.par + 1 ? 2 : 1;
   }

   boolean ready() {
      return this.golem == null && this.next < this.golems() && !this.won();
   }

   void launch(float vx, float vy) {
      if (!this.ready()) {
         return;
      }

      int kind = this.kind(this.next++);
      Body g = this.world.ball(HAND_X, HAND_Y, size(kind), kind == LODE ? 1.7F : kind == STORM ? 0.95F : 1.3F);
      g.kind = kind;
      g.vx = vx;
      g.vy = vy;
      g.w = vx * 0.02F;
      g.bounce = 0.22F;
      this.golem = g;
      this.special = false;
      this.slam = false;
      this.pulling = 0.0F;
      this.flown = 0.0F;
      this.calm = 0.0F;
   }

   void power() {
      Body g = this.golem;
      if (g == null || this.special || this.flown < 0.08F) {
         return;
      }

      this.special = true;
      this.events.add(new Event(SPECIAL, g.x, g.y, g.kind, 1.0F));
      switch (g.kind) {
         case CLAY -> {
            g.vx *= 0.25F;
            g.vy = 760.0F;
            this.slam = true;
         }
         case STORM -> this.wave(g.x, g.y, 135.0F, 430.0F);
         default -> this.pulling = 0.75F;
      }
   }

   /** Druckwelle: leichte Teile fliegen weiter, nahe bekommen mehr ab. */
   private void wave(float x, float y, float reach, float speed) {
      for (Body b : this.world.bodies) {
         if (b.im == 0.0F || b == this.golem) {
            continue;
         }

         float dx = b.x - x;
         float dy = b.y - y;
         float d = Math.max(8.0F, (float)Math.hypot(dx, dy));
         if (d < reach) {
            float k = (1.0F - d / reach) * speed * Math.min(1.0F, 5.0F * b.im);
            b.vx += dx / d * k;
            b.vy += dy / d * k - k * 0.25F;
            b.w += dx / d * k * 0.01F;
            b.hit = Math.max(b.hit, k * 2.2F);
         }
      }
   }

   void step(float dt) {
      Body g = this.golem;
      if (g != null) {
         this.flown += dt;
         if (this.pulling > 0.0F) {
            this.pulling -= dt;
            g.vx *= (float)Math.exp(-dt * 5.0F);
            g.vy *= (float)Math.exp(-dt * 5.0F);
            g.pull = 0.15F;
            for (Body b : this.world.bodies) {
               float dx = g.x - b.x;
               float dy = g.y - b.y;
               float d = Math.max(20.0F, (float)Math.hypot(dx, dy));
               if (b.im > 0.0F && b != g && d < 165.0F) {
                  float k = 2300.0F * (1.0F - d / 175.0F) * Math.min(1.0F, 6.0F * b.im) * dt;
                  b.vx += dx / d * k;
                  b.vy += dy / d * k - 260.0F * dt;
               }
            }
         } else {
            g.pull = 1.0F;
         }
      }

      this.world.step(dt);
      if (g != null) {
         if (this.slam && g.hit > 0.0F) {
            this.slam = false;
            this.wave(g.x, g.y, 95.0F, 260.0F);
            this.events.add(new Event(KNOCK, g.x, g.y, CLAY, 3.0F));
         }

         this.calm = g.speed() < 26.0F ? this.calm + dt : 0.0F;
         if (g.x > WIDE + 60.0F || g.x < -60.0F || this.calm > 0.7F || this.flown > 7.5F) {
            g.gone = true;
            this.golem = null;
            this.events.add(new Event(BROKE, g.x, g.y, g.kind, 1.0F));
         }
      }

      for (Body b : this.world.bodies) {
         float hit = b.hit;
         b.hit = 0.0F;
         if (b.kind == GROUND || b.kind >= CLAY || hit <= 0.0F) {
            continue;
         }

         if (hit > 90.0F) {
            this.events.add(new Event(KNOCK, b.x, b.y, b.kind, Math.min(2.0F, hit / 900.0F)));
         }

         b.hp -= Math.max(0.0F, hit - 160.0F);
         if (b.hp <= 0.0F && !b.gone) {
            b.gone = true;
            this.events.add(new Event(b.kind == CAGE ? FREED : BROKE, b.x, b.y, b.kind, Math.max(b.hw, b.hh)));
            if (b.kind == CAGE) {
               this.freed++;
            }
         }
      }

      for (Body b : this.world.bodies) {
         if (b.kind == CAGE && !b.gone && (b.x > WIDE + 40.0F || b.x < -40.0F)) {
            b.gone = true;
            this.freed++;
         }
      }
   }

   /** Bewegt sich noch etwas Nennenswertes? */
   boolean moving() {
      for (Body b : this.world.bodies) {
         if (b.im > 0.0F && b.speed() > 24.0F) {
            return true;
         }
      }

      return false;
   }
}
