package com.vexor.phone.games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Regeln von RIFTKEEP ohne jedes Bild: zwei Laender, dazwischen der Riss mit drei Uebergaengen. Wer den Schrein auf dem mittleren
 * haelt, bekommt schneller Energie zum Ausspielen. Seite 0 ist unten, Seite 1 oben; beide laufen nach genau denselben Regeln.
 * Gleicher Anfang und gleiche Befehle geben auf jedem Rechner genau denselben Verlauf; darauf baut das Spiel gegen Freunde.
 */
final class Rift {
   static final float W = 390.0F;
   static final float H = 600.0F;
   static final float TOP = 286.0F;
   static final float BOTTOM = 314.0F;
   static final float[] CROSS = {85.0F, 195.0F, 305.0F};
   static final float[] WIDE = {23.0F, 32.0F, 23.0F};
   static final float STEP = 1.0F / 30.0F;
   static final float TIME = 150.0F;
   static final float EXTRA = 60.0F;
   static final float RUSH = 45.0F;
   static final float FULL = 10.0F;

   static final int FLY = 1;
   /** Trifft auch Fliegendes. */
   static final int AIR = 2;
   /** Laeuft an allem vorbei zum naechsten Bauwerk. */
   static final int SIEGE = 4;
   static final int HOUSE = 8;
   static final int SPELL = 16;
   static final int HEALER = 32;

   /** @param wins so viele Siege braucht es, bis die Karte im Vorrat liegt */
   record Card(String title, String titel, String en, String de, int cost, int count, int hp, int hit, float every, float range, float speed, float splash, float size, int flags, int wins) {
      boolean is(int flag) {
         return (this.flags & flag) != 0;
      }

      String name() {
         return com.vexor.phone.ui.Tx.t(this.title, this.titel);
      }
   }

   static final int MOSSBACK = 0;
   static final int THORNLINGS = 1;
   static final int REEDSHOT = 2;
   static final int RAMBEETLE = 3;
   static final int MOTHS = 4;
   static final int CINDERTOAD = 5;
   static final int SHELLGUARD = 6;
   static final int STORMRAY = 7;
   static final int SPOREPOT = 8;
   static final int HAILFALL = 9;
   static final int ROOTSNARE = 10;
   static final int WELLKEEPER = 11;
   static final int LANTERN = 12;
   static final int HEART = 13;

   static final Card[] CARDS = {
      new Card("Stone Golem", "Steingolem", "Slow, and takes an enormous amount of hits.", "Langsam, hält aber enorm viel aus.", 5, 1, 1750, 120, 1.5F, 12.0F, 25.0F, 0.0F, 17.0F, 0, 0),
      new Card("Runners", "Läufer", "Three fast fighters with daggers. Cheap.", "Drei schnelle Kämpfer mit Dolchen. Billig.", 2, 3, 105, 44, 1.0F, 8.0F, 56.0F, 0.0F, 7.5F, 0, 0),
      new Card("Archer", "Bogenschütze", "Shoots far, at the sky too.", "Schießt weit, auch in den Himmel.", 3, 1, 330, 78, 1.0F, 112.0F, 38.0F, 0.0F, 10.0F, AIR, 0),
      new Card("Battering Ram", "Rammbock", "Ignores everyone and goes for buildings.", "Beachtet niemanden und rammt Bauwerke.", 4, 1, 1050, 175, 1.5F, 8.0F, 54.0F, 0.0F, 14.0F, SIEGE, 0),
      new Card("Night Bats", "Fledermäuse", "Two bats that fly straight over the rift.", "Zwei Fledermäuse, die direkt über den Riss fliegen.", 3, 2, 230, 58, 1.0F, 42.0F, 48.0F, 0.0F, 10.0F, FLY | AIR, 0),
      new Card("Magma Thrower", "Magmawerfer", "Lobs magma that hits whole groups.", "Wirft Magma und trifft ganze Gruppen.", 4, 1, 520, 112, 1.6F, 92.0F, 36.0F, 34.0F, 12.0F, AIR, 1),
      new Card("Shield Guard", "Schildwache", "Heavy armour and a tower shield. Solid front line.", "Schwere Rüstung und Turmschild. Steht vorne sicher.", 3, 1, 880, 92, 1.2F, 10.0F, 41.0F, 0.0F, 12.0F, 0, 0),
      new Card("Storm Drake", "Sturmdrache", "Flies over everything and throws lightning.", "Fliegt über alles hinweg und wirft Blitze.", 5, 1, 820, 128, 1.5F, 58.0F, 42.0F, 32.0F, 16.0F, FLY | AIR, 6),
      new Card("Turret", "Geschützturm", "Stands firm and shoots bolts for 30 seconds.", "Steht fest und schießt 30 Sekunden lang Bolzen.", 3, 1, 780, 55, 0.7F, 124.0F, 0.0F, 0.0F, 14.0F, HOUSE | AIR, 0),
      new Card("Hailstorm", "Hagelsturm", "Hail on a circle. Drop it anywhere.", "Hagel auf einen Kreis. Überall einsetzbar.", 4, 1, 0, 300, 0.0F, 0.0F, 0.0F, 62.0F, 0.0F, SPELL, 3),
      new Card("Root Trap", "Wurzelfalle", "Holds everything on the ground in place.", "Hält alles am Boden fest.", 2, 1, 0, 135, 0.0F, 0.0F, 0.0F, 66.0F, 0.0F, SPELL, 0),
      new Card("Healer", "Heilerin", "Heals allies nearby.", "Heilt Verbündete in der Nähe.", 3, 1, 460, 42, 1.2F, 78.0F, 36.0F, 0.0F, 11.0F, HEALER, 10),
      new Card("Tower", "Turm", "", "", 0, 1, 1500, 56, 0.8F, 148.0F, 0.0F, 0.0F, 22.0F, HOUSE | AIR, 0),
      new Card("Keep", "Burg", "", "", 0, 1, 2600, 66, 1.0F, 138.0F, 0.0F, 0.0F, 30.0F, HOUSE | AIR, 0)
   };
   static final int DECK = 12;
   static final int[] FIRST = {MOSSBACK, THORNLINGS, REEDSHOT, RAMBEETLE, MOTHS, SHELLGUARD, SPOREPOT, ROOTSNARE};

   static final class Unit {
      final int id;
      final int side;
      final int card;
      final Card what;
      float x;
      float y;
      float hp;
      final float most;
      final float power;
      /** Bis die Karte fertig aus dem Boden gewachsen ist. */
      float rise;
      float wait;
      float rooted;
      float life = -1.0F;
      Unit target;
      /** Nur fuers Bild. */
      float hurt;
      float struck;
      float healed;
      float stride;
      boolean left;

      Unit(int id, int side, int card, float x, float y, float force) {
         this.id = id;
         this.side = side;
         this.card = card;
         this.what = CARDS[card];
         this.x = x;
         this.y = y;
         this.most = this.what.hp * force;
         this.hp = this.most;
         this.power = this.what.hit * force;
      }

      boolean house() {
         return this.what.is(HOUSE);
      }

      boolean flies() {
         return this.what.is(FLY);
      }

      boolean tower() {
         return this.card >= LANTERN;
      }
   }

   static final class Shot {
      float x;
      float y;
      float toX;
      float toY;
      final Unit to;
      final int side;
      final int card;
      final float power;
      final float splash;
      final boolean air;

      Shot(Unit from, Unit to) {
         this.x = from.x;
         this.y = from.y - from.what.size * 0.7F;
         this.to = to;
         this.toX = to.x;
         this.toY = to.y;
         this.side = from.side;
         this.card = from.card;
         this.power = from.power;
         this.splash = from.what.splash;
         this.air = from.what.is(AIR);
      }
   }

   static final int DEPLOYED = 0;
   static final int SHOOT = 1;
   static final int STRIKE = 2;
   static final int DIED = 3;
   static final int FELL = 4;
   static final int CAST = 5;
   static final int BURST = 6;
   static final int SHRINE = 7;
   static final int HEAL = 8;

   record Event(int what, float x, float y, int side, int card) {
   }

   final List<Unit> units = new ArrayList<>();
   final List<Shot> shots = new ArrayList<>();
   final List<Event> events = new ArrayList<>();
   final float[] energy = {5.0F, 5.0F};
   final int[][] hand = new int[2][4];
   final int[] upcoming = new int[2];
   final int[] fallen = new int[2];
   final int[] played = new int[DECK];
   private final int[] plays = new int[2];
   private final List<List<Integer>> piles = List.of(new ArrayList<>(), new ArrayList<>());
   private final int[][] levels;
   private final Random random;
   private final Mind[] minds = new Mind[2];
   /** -1 niemand, sonst die Seite. */
   int shrine = -1;
   /** Von -1 (Seite 1) bis 1 (Seite 0). */
   float pull;
   float time;
   boolean extra;
   boolean over;
   /** -1 unentschieden */
   int winner = -1;
   private int ids;
   private float left;

   /** @param levels Stufe je Karte, zuletzt (Platz 12) die der Bauwerke */
   Rift(int[] deck0, int[] deck1, int[] levels0, int[] levels1, long seed) {
      this.levels = new int[][]{levels0, levels1};
      this.random = new Random(seed);
      int[][] decks = {deck0, deck1};
      for (int s = 0; s < 2; s++) {
         List<Integer> pile = this.piles.get(s);
         for (int c : decks[s]) {
            pile.add(c);
         }

         java.util.Collections.shuffle(pile, this.random);
         for (int i = 0; i < 4; i++) {
            this.hand[s][i] = pile.remove(0);
         }

         this.upcoming[s] = pile.remove(0);
         this.build(s, LANTERN, 85.0F, 452.0F);
         this.build(s, LANTERN, 305.0F, 452.0F);
         this.build(s, HEART, 195.0F, 540.0F);
      }
   }

   /** Pruefzahl ueber alles, was den weiteren Verlauf bestimmt. */
   int sum() {
      int h = this.ids * 31 + this.fallen[0] * 7 + this.fallen[1];
      for (Unit u : this.units) {
         h = h * 31 + Float.floatToIntBits(u.x);
         h = h * 31 + Float.floatToIntBits(u.y);
         h = h * 31 + Float.floatToIntBits(u.hp);
      }

      return h * 31 + Float.floatToIntBits(this.energy[0]) * 17 + Float.floatToIntBits(this.energy[1]);
   }

   static float force(int level) {
      return 1.0F + 0.05F * (level - 1);
   }

   /** Wie viele Karten diese Seite schon ausgespielt hat. */
   int played(int side) {
      return this.plays[side];
   }

   private static float flip(int side, float y) {
      return side == 0 ? y : H - y;
   }

   private void build(int side, int card, float x, float y) {
      this.units.add(new Unit(++this.ids, side, card, x, flip(side, y), force(this.levels[side][DECK])));
   }

   void mind(int side, float skill) {
      this.minds[side] = new Mind(side, skill);
   }

   Unit tower(int side, int which) {
      for (Unit u : this.units) {
         if (u.side == side && (which == 2 ? u.card == HEART : u.card == LANTERN && u.x > 195.0F == (which == 1))) {
            return u;
         }
      }

      return null;
   }

   float left() {
      return Math.max(0.0F, (this.extra ? TIME + EXTRA : TIME) - this.time);
   }

   boolean rush() {
      return this.extra || this.time > TIME - RUSH;
   }

   float flow(int side) {
      return (this.rush() ? 2.0F : 1.0F) * (this.shrine == side ? 1.3F : 1.0F) / 2.6F;
   }

   // ------------------------------------------------------------ Karten

   /** Darf diese Seite die Karte dort ausspielen? */
   boolean may(int side, int card, float x, float y) {
      if (x < 12.0F || x > W - 12.0F || y < 12.0F || y > H - 12.0F) {
         return false;
      }

      if (CARDS[card].is(SPELL)) {
         return true;
      }

      float own = flip(side, y);
      boolean here = own >= BOTTOM + 12.0F || own >= 200.0F && own <= TOP - 12.0F && this.tower(1 - side, x > 195.0F ? 1 : 0) == null;
      if (!here) {
         return false;
      }

      for (Unit u : this.units) {
         if (u.house() && StrictMath.hypot(u.x - x, u.y - y) < u.what.size + 9.0F) {
            return false;
         }
      }

      return true;
   }

   boolean play(int side, int slot, float x, float y) {
      int card = this.hand[side][slot];
      Card c = CARDS[card];
      if (this.over || this.energy[side] < c.cost || !this.may(side, card, x, y)) {
         return false;
      }

      this.energy[side] -= c.cost;
      this.played[card]++;
      this.plays[side]++;
      List<Integer> pile = this.piles.get(side);
      this.hand[side][slot] = this.upcoming[side];
      pile.add(card);
      this.upcoming[side] = pile.remove(0);
      float force = force(this.levels[side][card]);
      if (c.is(SPELL)) {
         this.events.add(new Event(CAST, x, y, side, card));
         for (Unit u : this.units) {
            if (u.side != side && StrictMath.hypot(u.x - x, u.y - y) < c.splash + u.what.size * 0.5F && (card != ROOTSNARE || !u.flies())) {
               this.harm(u, c.hit * force * (u.tower() ? 0.35F : 1.0F));
               if (card == ROOTSNARE && !u.house()) {
                  u.rooted = 3.2F;
               }
            }
         }

         return true;
      }

      for (int i = 0; i < c.count; i++) {
         double a = Math.PI * 2.0 * i / c.count + (side == 0 ? -Math.PI / 2.0 : Math.PI / 2.0);
         float r = c.count == 1 ? 0.0F : 13.0F;
         Unit u = new Unit(++this.ids, side, card, x + (float)StrictMath.cos(a) * r, y + (float)StrictMath.sin(a) * r, force);
         u.rise = 0.9F;
         if (c.is(HOUSE)) {
            u.life = 30.0F;
         }

         this.units.add(u);
      }

      this.events.add(new Event(DEPLOYED, x, y, side, card));
      return true;
   }

   // ------------------------------------------------------------ Ablauf

   void run(float dt) {
      this.left = Math.min(0.2F, this.left + dt);
      while (this.left >= STEP && !this.over) {
         this.left -= STEP;
         this.step();
      }
   }

   void step() {
      this.time += STEP;
      for (int s = 0; s < 2; s++) {
         this.energy[s] = Math.min(FULL, this.energy[s] + this.flow(s) * STEP);
         if (this.minds[s] != null) {
            this.minds[s].step();
         }
      }

      this.holy();
      for (Unit u : this.units) {
         this.live(u);
      }

      this.fly();
      this.part();
      this.bury();
      this.judge();
   }

   private void holy() {
      int a = 0;
      int b = 0;
      for (Unit u : this.units) {
         if (!u.house() && u.rise <= 0.0F && StrictMath.hypot(u.x - CROSS[1], u.y - H * 0.5F) < 46.0) {
            if (u.side == 0) {
               a++;
            } else {
               b++;
            }
         }
      }

      if (a > 0 != b > 0) {
         this.pull = Math.max(-1.0F, Math.min(1.0F, this.pull + (a > 0 ? STEP : -STEP) / 1.4F));
         int now = this.pull >= 1.0F ? 0 : this.pull <= -1.0F ? 1 : this.shrine;
         if (now != this.shrine) {
            this.shrine = now;
            this.events.add(new Event(SHRINE, CROSS[1], H * 0.5F, now, 0));
         }
      }
   }

   private static float gap(Unit a, Unit b) {
      return (float)StrictMath.hypot(a.x - b.x, a.y - b.y) - a.what.size - b.what.size;
   }

   private static boolean across(Unit a, Unit b) {
      return a.y < H * 0.5F != b.y < H * 0.5F;
   }

   private boolean can(Unit u, Unit v) {
      return v.side != u.side && v.hp > 0.0F && v.rise <= 0.35F && (!v.flies() || u.what.is(AIR)) && (!u.what.is(SIEGE) || v.house());
   }

   private Unit look(Unit u) {
      Unit best = null;
      float near = Float.MAX_VALUE;
      boolean firm = u.house();
      for (Unit v : this.units) {
         if (!this.can(u, v)) {
            continue;
         }

         float d = gap(u, v);
         if (firm) {
            if (d > u.what.range) {
               continue;
            }
         } else if (!v.house()) {
            // Was hinter dem Riss steht, ist fuer Nahkaempfer am Boden weiter weg, als es aussieht.
            boolean far = across(u, v) && !u.flies() && u.what.range < 30.0F && !bridge(u.x, 8.0F);
            if (d > Math.max(95.0F, u.what.range) || far) {
               continue;
            }

            d -= 400.0F;
         }

         if (d < near) {
            near = d;
            best = v;
         }
      }

      return best;
   }

   private static boolean bridge(float x, float in) {
      for (int i = 0; i < 3; i++) {
         if (Math.abs(x - CROSS[i]) < WIDE[i] - in) {
            return true;
         }
      }

      return false;
   }

   private void live(Unit u) {
      u.hurt = Math.max(0.0F, u.hurt - STEP * 5.0F);
      u.struck = Math.max(0.0F, u.struck - STEP * 4.0F);
      u.healed = Math.max(0.0F, u.healed - STEP * 1.5F);
      if (u.hp <= 0.0F) {
         return;
      }

      if (u.rise > 0.0F) {
         u.rise -= STEP;
         return;
      }

      if (u.life > 0.0F) {
         u.life -= STEP;
         u.hp -= u.most * STEP / 32.0F;
      }

      if (u.rooted > 0.0F) {
         u.rooted -= STEP;
      }

      u.wait -= STEP;
      if (u.what.is(HEALER) && this.time % 1.0F < STEP) {
         boolean any = false;
         for (Unit v : this.units) {
            if (v != u && v.side == u.side && !v.house() && v.hp > 0.0F && v.hp < v.most && StrictMath.hypot(v.x - u.x, v.y - u.y) < 74.0) {
               v.hp = Math.min(v.most, v.hp + u.power * 1.05F);
               v.healed = 1.0F;
               any = true;
            }
         }

         if (any) {
            this.events.add(new Event(HEAL, u.x, u.y, u.side, u.card));
         }
      }

      boolean stay = u.target != null && this.can(u, u.target) && gap(u, u.target) <= u.what.range;
      if (!stay) {
         u.target = this.look(u);
      }

      Unit t = u.target;
      if (t == null) {
         return;
      }

      if (gap(u, t) <= u.what.range) {
         u.left = t.x < u.x;
         if (u.wait <= 0.0F) {
            u.wait = u.what.every;
            u.struck = 1.0F;
            if (u.what.range > 20.0F) {
               this.shots.add(new Shot(u, t));
               this.events.add(new Event(SHOOT, u.x, u.y, u.side, u.card));
            } else {
               this.harm(t, u.power);
               this.events.add(new Event(STRIKE, (u.x + t.x) * 0.5F, (u.y + t.y) * 0.5F, u.side, u.card));
            }
         }

         return;
      }

      if (u.what.speed > 0.0F && u.rooted <= 0.0F) {
         this.walk(u, t);
      }
   }

   private void walk(Unit u, Unit t) {
      float x = t.x;
      float y = t.y;
      if (!u.flies() && (across(u, t) || u.y > TOP && u.y < BOTTOM)) {
         int best = 0;
         float cost = Float.MAX_VALUE;
         for (int i = 0; i < 3; i++) {
            float way = (float)StrictMath.hypot(u.x - CROSS[i], u.y - H * 0.5F) + (float)StrictMath.hypot(t.x - CROSS[i], t.y - H * 0.5F);
            if (way < cost) {
               cost = way;
               best = i;
            }
         }

         boolean up = t.y < u.y;
         float in = up ? BOTTOM + 6.0F : TOP - 6.0F;
         float out = up ? TOP - 10.0F : BOTTOM + 10.0F;
         boolean on = Math.abs(u.x - CROSS[best]) < WIDE[best] - 5.0F && (up ? u.y < in + 8.0F : u.y > in - 8.0F);
         x = Math.max(CROSS[best] - WIDE[best] + 9.0F, Math.min(CROSS[best] + WIDE[best] - 9.0F, u.x));
         y = on ? out : in;
      }

      float dx = x - u.x;
      float dy = y - u.y;
      float d = (float)StrictMath.hypot(dx, dy);
      if (d > 0.5F) {
         float go = Math.min(d, u.what.speed * STEP);
         u.x += dx / d * go;
         u.y += dy / d * go;
         u.stride += go;
         if (Math.abs(dx) > 3.0F) {
            u.left = dx < 0.0F;
         }
      }
   }

   private void fly() {
      for (int i = this.shots.size() - 1; i >= 0; i--) {
         Shot s = this.shots.get(i);
         if (s.to.hp > 0.0F) {
            s.toX = s.to.x;
            s.toY = s.to.y;
         }

         float dx = s.toX - s.x;
         float dy = s.toY - s.y;
         float d = (float)StrictMath.hypot(dx, dy);
         float go = (s.splash > 0.0F ? 210.0F : 300.0F) * STEP;
         if (d > go) {
            s.x += dx / d * go;
            s.y += dy / d * go;
            continue;
         }

         this.shots.remove(i);
         if (s.splash > 0.0F) {
            this.events.add(new Event(BURST, s.toX, s.toY, s.side, s.card));
            for (Unit u : this.units) {
               if (u.side != s.side && (!u.flies() || s.air) && StrictMath.hypot(u.x - s.toX, u.y - s.toY) < s.splash + u.what.size * 0.6F) {
                  this.harm(u, s.power);
               }
            }
         } else if (s.to.hp > 0.0F) {
            this.harm(s.to, s.power);
         }
      }
   }

   private void harm(Unit u, float n) {
      if (u.hp > 0.0F) {
         u.hp -= n;
         u.hurt = 1.0F;
      }
   }

   /** Schiebt auseinander, was sich draengelt, und haelt alles am Boden aus dem Riss heraus. */
   private void part() {
      int n = this.units.size();
      for (int i = 0; i < n; i++) {
         Unit a = this.units.get(i);
         for (int j = i + 1; j < n; j++) {
            Unit b = this.units.get(j);
            if (a.flies() != b.flies() && !(a.house() && b.house()) || a.house() && b.house()) {
               continue;
            }

            float dx = b.x - a.x;
            float dy = b.y - a.y;
            float d = (float)StrictMath.hypot(dx, dy);
            float want = (a.what.size + b.what.size) * (a.house() || b.house() ? 0.98F : 0.82F);
            if (d >= want) {
               continue;
            }

            if (d < 0.01F) {
               dx = 0.1F;
               dy = (a.id % 2 == 0 ? 1 : -1) * 0.1F;
               d = 0.14F;
            }

            float push = Math.min(2.2F, (want - d) * 0.5F);
            float wa = a.house() ? 0.0F : b.house() ? 1.0F : b.most / (a.most + b.most);
            // Seitlich ausweichen, sonst steht einer ewig vor dem anderen.
            float sx = dx / d - dy / d * 0.25F;
            float sy = dy / d + dx / d * 0.25F;
            a.x -= sx * push * wa * 1.4F;
            a.y -= sy * push * wa * 1.4F;
            float wb = b.house() ? 0.0F : 1.0F - wa;
            b.x += sx * push * wb * 1.4F;
            b.y += sy * push * wb * 1.4F;
         }
      }

      for (Unit u : this.units) {
         if (u.house()) {
            continue;
         }

         u.x = Math.max(u.what.size, Math.min(W - u.what.size, u.x));
         u.y = Math.max(u.what.size, Math.min(H - u.what.size, u.y));
         if (!u.flies() && u.y > TOP && u.y < BOTTOM) {
            int best = 0;
            for (int i = 1; i < 3; i++) {
               if (Math.abs(u.x - CROSS[i]) - WIDE[i] < Math.abs(u.x - CROSS[best]) - WIDE[best]) {
                  best = i;
               }
            }

            float room = WIDE[best] - 4.0F;
            float off = u.x - CROSS[best];
            if (Math.abs(off) > room + 8.0F) {
               u.y = u.y < H * 0.5F ? TOP : BOTTOM;
            } else if (Math.abs(off) > room) {
               u.x = CROSS[best] + Math.signum(off) * room;
            }
         }
      }
   }

   private void bury() {
      for (int i = this.units.size() - 1; i >= 0; i--) {
         Unit u = this.units.get(i);
         if (u.hp <= 0.0F) {
            this.units.remove(i);
            if (u.tower()) {
               this.fallen[u.side]++;
               this.events.add(new Event(FELL, u.x, u.y, u.side, u.card));
               if (u.card == HEART) {
                  this.finish(1 - u.side);
               }
            } else {
               this.events.add(new Event(DIED, u.x, u.y, u.side, u.card));
            }
         }
      }
   }

   private float health(int side) {
      float all = 0.0F;
      for (Unit u : this.units) {
         if (u.side == side && u.tower()) {
            all += u.hp / u.most;
         }
      }

      return all;
   }

   private void judge() {
      if (this.over) {
         return;
      }

      if (this.time >= TIME && this.fallen[0] != this.fallen[1]) {
         this.finish(this.fallen[0] < this.fallen[1] ? 0 : 1);
      } else if (!this.extra && this.time >= TIME) {
         this.extra = true;
      } else if (this.time >= TIME + EXTRA) {
         float d = this.health(0) - this.health(1);
         this.finish(Math.abs(d) < 0.01F ? -1 : d > 0.0F ? 0 : 1);
      }
   }

   private void finish(int winner) {
      if (!this.over) {
         this.over = true;
         this.winner = winner;
      }
   }

   // ------------------------------------------------------------ Gegner

   /** Der Computer spielt nur, was auch ein Mensch duerfte, und sieht die Karten des anderen nicht. */
   private final class Mind {
      private final int me;
      private final float skill;
      private float wait = 2.5F;

      Mind(int me, float skill) {
         this.me = me;
         this.skill = Math.max(0.0F, Math.min(1.0F, skill));
      }

      private float y(float own) {
         return flip(this.me, own);
      }

      void step() {
         this.wait -= STEP;
         if (this.wait > 0.0F) {
            return;
         }

         Random r = Rift.this.random;
         float slow = 1.0F - this.skill;
         this.wait = 0.3F + slow * slow * (3.2F + r.nextFloat() * 4.2F) + slow * 0.5F;
         float has = Rift.this.energy[this.me];
         int slot = -1;
         float bestX = 0.0F;
         float bestY = 0.0F;
         float best = 0.0F;
         for (int i = 0; i < 4; i++) {
            int card = Rift.this.hand[this.me][i];
            if (CARDS[card].cost > has) {
               continue;
            }

            for (int k = 0; k < 7; k++) {
               float[] at = this.idea(card, k, r);
               if (at == null || !Rift.this.may(this.me, card, at[0], at[1])) {
                  continue;
               }

               float worth = at[2] + r.nextFloat() * (0.25F + (1.0F - this.skill) * 3.4F);
               if (worth > best) {
                  best = worth;
                  slot = i;
                  bestX = at[0];
                  bestY = at[1];
               }
            }
         }

         float need = has > 9.2F ? 0.4F : 1.9F;
         if (slot >= 0 && best > need) {
            float blur = (1.0F - this.skill) * 40.0F;
            float x = bestX + (r.nextFloat() - 0.5F) * blur;
            float y = bestY + (r.nextFloat() - 0.5F) * blur;
            if (!Rift.this.play(this.me, slot, x, y)) {
               Rift.this.play(this.me, slot, bestX, bestY);
            }
         }
      }

      /** Wo die Karte jetzt etwas braechte: x, y und wie viel. */
      private float[] idea(int card, int k, Random r) {
         Card c = CARDS[card];
         if (c.is(SPELL)) {
            return this.spell(card, k);
         }

         float has = Rift.this.energy[this.me];
         if (k < 4) {
            return this.defend(card, k);
         }

         // Angriff
         Unit front = null;
         for (Unit u : Rift.this.units) {
            if (u.side == this.me && !u.house() && !u.what.is(HEALER) && u.hp > 420.0F && flip(this.me, u.y) < 440.0F && (front == null || u.hp > front.hp)) {
               front = u;
            }
         }

         if (c.is(HOUSE)) {
            return k == 4 && has > 8.5F ? new float[]{195.0F, this.y(420.0F), 1.6F} : null;
         }

         if (k == 4 && front != null) {
            // Dem Anfuehrer folgen
            float back = Math.min(H - 20.0F, flip(this.me, front.y) + 34.0F);
            back = Math.max(BOTTOM + 14.0F, back);
            float worth = 1.5F + front.hp / 900.0F + (c.range > 30.0F ? 1.3F : 0.3F) + (c.is(HEALER) ? 1.2F : 0.0F) - Rift.this.danger(this.me) * 0.4F;
            return new float[]{Math.max(20.0F, Math.min(W - 20.0F, front.x)), this.y(back), worth};
         }

         // Schwaechere Seite suchen
         Unit a = Rift.this.tower(1 - this.me, 0);
         Unit b = Rift.this.tower(1 - this.me, 1);
         float ha = a == null ? 0.0F : a.hp / a.most;
         float hb = b == null ? 0.0F : b.hp / b.most;
         float lane = ha == hb ? r.nextBoolean() ? CROSS[0] : CROSS[2] : ha < hb ? CROSS[0] : CROSS[2];
         float calm = Rift.this.danger(this.me);
         if (k == 5) {
            if (c.is(HEALER)) {
               return null;
            }

            float worth = (has - 6.0F) * 0.5F + (c.hp * c.count > 850 ? 1.3F : 0.0F) + (c.is(SIEGE) ? 0.9F : 0.0F) - calm * 0.5F;
            if (c.hp > 1500) {
               // Der Langsame startet hinten, damit Tau fuer die Begleiter nachkommt.
               return new float[]{lane, this.y(505.0F), worth + 0.6F};
            }

            return new float[]{lane, this.y(BOTTOM + 16.0F), worth};
         }

         // Schrein
         if (Rift.this.shrine != this.me && !c.is(FLY) && !c.is(HEALER)) {
            return new float[]{CROSS[1], this.y(BOTTOM + 18.0F), 1.1F + this.skill * 0.9F + (has - 5.0F) * 0.3F + (c.cost <= 3 ? 0.7F : 0.0F) - calm * 0.5F};
         }

         return null;
      }

      private float[] defend(int card, int k) {
         Card c = CARDS[card];
         if (c.is(HEALER)) {
            return null;
         }

         Unit foe = null;
         float worst = 0.0F;
         int seen = 0;
         float allHp = 0.0F;
         int crowd = 0;
         for (Unit u : Rift.this.units) {
            float own = flip(this.me, u.y);
            if (u.side == this.me || u.house() || own < 235.0F) {
               continue;
            }

            float bad = u.hp * 0.4F + u.power / u.what.every * 9.0F + (own - 235.0F) * 1.5F;
            if (seen++ == k || k == 0 && bad > worst) {
               foe = u;
               worst = bad;
            }
         }

         if (foe == null) {
            return null;
         }

         float guard = 0.0F;
         for (Unit u : Rift.this.units) {
            double d = StrictMath.hypot(u.x - foe.x, u.y - foe.y);
            if (u.side == foe.side && !u.house() && d < 48.0) {
               crowd++;
               allHp += u.hp;
            } else if (u.side == this.me && !u.tower() && d < 120.0 && (!foe.flies() || u.what.is(AIR))) {
               guard += u.power / u.what.every * Math.min(4.0F, u.hp / 200.0F);
            }
         }

         if (foe.flies() && !c.is(AIR) || c.is(SIEGE)) {
            return null;
         }

         float dps = c.hit * c.count / c.every;
         float worth = 2.4F + allHp / 700.0F - guard / 260.0F;
         worth += c.splash > 0.0F ? (crowd - 1) * 0.8F : 0.0F;
         worth += crowd < 3 && foe.hp > 700.0F ? dps / 90.0F : 0.0F;
         worth += crowd >= 3 && c.count == 1 && c.splash == 0.0F ? -0.8F : 0.0F;
         worth += foe.what.is(SIEGE) && c.is(HOUSE) ? 1.4F : 0.0F;
         worth -= c.cost * 0.3F;
         worth -= Math.max(0.0F, CARDS[foe.card].cost < c.cost - 1 ? 0.9F : 0.0F);
         float own = flip(this.me, foe.y);
         float back = c.range > 30.0F ? 74.0F : 26.0F;
         float y = Math.max(BOTTOM + 14.0F, Math.min(H - 30.0F, own + back));
         float x = c.is(HOUSE) ? foe.x + (195.0F - foe.x) * 0.6F : foe.x + (195.0F - foe.x) * (c.range > 30.0F ? 0.3F : 0.06F);
         return new float[]{Math.max(20.0F, Math.min(W - 20.0F, x)), this.y(y), worth};
      }

      private float[] spell(int card, int k) {
         Card c = CARDS[card];
         int seen = 0;
         for (Unit m : Rift.this.units) {
            if (m.side == this.me || card == ROOTSNARE && m.house() || seen++ != k * 2 && seen - 1 != k) {
               continue;
            }

            float worth = 0.0F;
            float force = force(Rift.this.levels[this.me][card]);
            for (Unit u : Rift.this.units) {
               if (u.side != this.me && u.rise <= 0.4F && StrictMath.hypot(u.x - m.x, u.y - m.y) < c.splash * 0.9F && (card != ROOTSNARE || !u.flies())) {
                  float n = c.hit * force * (u.tower() ? 0.35F : 1.0F);
                  float gain = Math.min(n, u.hp) / u.most * CARDS[u.card].cost / CARDS[u.card].count;
                  if (u.tower()) {
                     gain = u.hp < n ? 9.0F : 0.7F;
                  }

                  worth += gain + (card == ROOTSNARE && !u.house() ? 0.35F * CARDS[u.card].cost / CARDS[u.card].count : 0.0F);
               }
            }

            return new float[]{m.x, m.y, 1.4F + (worth - c.cost * 0.85F) * 1.3F};
         }

         return null;
      }
   }

   /** Wie eng es gerade fuer diese Seite ist. */
   private float danger(int side) {
      float n = 0.0F;
      for (Unit u : this.units) {
         if (u.side != side && !u.house() && flip(side, u.y) > 250.0F) {
            n += (float)u.what.cost / u.what.count;
         }
      }

      return n;
   }
}
