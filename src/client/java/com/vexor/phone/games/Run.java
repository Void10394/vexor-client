package com.vexor.phone.games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Die Regeln von VOIDWAY ohne jedes Bild: Strecke, Hindernisse, Bewegung und Punkte. Vorwaerts ist +z, eine Einheit ist ein Block.
 *
 * Die Strecke entsteht Abschnitt fuer Abschnitt aus kleinen Mustern. Jedes Muster laesst mindestens einen Weg offen, der von
 * jeder Spur aus rechtzeitig zu erreichen ist.
 */
final class Run {
   static final float LANE = 1.7F;
   static final int HURDLE = 0;
   static final int GATE = 1;
   static final int TOWER = 2;
   static final int SLED = 3;
   static final int MAGNET = 0;
   static final int SHIELD = 1;
   static final int TWICE = 2;
   static final int WINGS = 3;
   static final int SPRING = 4;
   static final int POWERS = 5;
   /** Liegt wie eine Kraft auf dem Weg, ist aber der naechste Buchstabe des Tageswortes. */
   static final int LETTER = 9;
   static final int LEFT = 0;
   static final int RIGHT = 1;
   static final int JUMP = 2;
   static final int SLIDE = 3;
   /** Was seit dem letzten Abholen passiert ist, fuer Klang und Funken. */
   static final int JUMPED = 1;
   static final int LANDED = 2;
   static final int SLID = 4;
   static final int TURNED = 8;
   static final int SHARD = 16;
   static final int POWER = 32;
   static final int BUMPED = 64;
   static final int SAVED = 128;
   static final int CRASHED = 256;
   static final int FELL = 512;
   static final int CROSSED = 1024;
   static final int FADED = 2048;
   static final int FOUND = 4096;
   /** So lang ist eine Welt. */
   static final float WORLD = 650.0F;
   static final float RAMP = 3.6F;
   static final float HIGH = 2.05F;
   static final float SKY = 5.0F;
   private static final float HALF = 0.75F;
   private static final float BODY = 0.3F;
   private static final float DEEP = 0.24F;
   private static final float STEP = 0.42F;
   private static final float AIR = 0.62F;
   private static final float RISE = 1.6F;
   /** Mit Sprungfedern: hoch genug fuer das Dach eines Zuges, nie ueber einen Turm. */
   private static final float BOUNCE = 2.9F;
   private static final float SLIDING = 0.62F;
   /** Bewegte Schlitten legen auf einen Schritt des Laeufers so viel zurueck. */
   private static final float DRIFT = 0.4F;
   private static final float WAKE = 75.0F;

   static final class Thing {
      int kind;
      int lane;
      double z;
      float length;
      boolean ramp;
      boolean moving;
      boolean gone;
      /** Zufall fuer das Aussehen. */
      int look;
      private boolean near;

      /** Vorderkante, wenn der Laeufer bei {@code runner} ist. */
      double front(double runner) {
         return this.moving ? this.z - DRIFT * Math.max(0.0, runner - (this.z - WAKE)) : this.z;
      }

      float low() {
         return this.kind == GATE ? 1.02F : 0.0F;
      }

      float high() {
         return this.kind == HURDLE ? 0.85F : this.kind == SLED ? HIGH : this.kind == GATE ? 3.0F : 3.4F;
      }
   }

   static final class Hole {
      double from;
      double to;
      /** Bit je Spur. */
      int lanes;
   }

   static final class Shard {
      float x;
      float y;
      double z;
      boolean taken;
      /** 0 = liegt noch, 1 = beim Spieler. */
      float pull;
   }

   static final class Power {
      int kind;
      int lane;
      double z;
      boolean taken;
   }

   final List<Thing> things = new ArrayList<>();
   final List<Hole> holes = new ArrayList<>();
   final List<Shard> shards = new ArrayList<>();
   final List<Power> powers = new ArrayList<>();
   private final Random random;
   double z;
   float x;
   float y;
   float vy;
   int lane = 1;
   boolean ground = true;
   float slide;
   /** Laeuft nach einem Rempler ab; ein zweiter in dieser Zeit beendet den Lauf. */
   float stumble;
   /** Unverwundbar nach Schild oder Weiterlaufen. */
   float safe;
   final float[] left = new float[POWERS];
   final float[] full = new float[]{8.0F, 14.0F, 10.0F, 6.0F, 10.0F};
   /** Punkte je Meter in der ersten Welt; waechst mit den geschafften Aufgaben. */
   int base = 1;
   /** Was vom Wort des Tages noch fehlt. */
   String word = "";
   int letters;
   /** Zaehler fuer die Aufgaben. */
   int jumps;
   int slides;
   int turns;
   int picked;
   int springs;
   double roof;
   private double clean;
   double longest;
   boolean over;
   boolean fell;
   float overFor;
   double score;
   int gathered;
   int events;
   int lastPower;
   /** Staerke des Salto-Sprungs, nur Zierde. */
   boolean flip;
   float airTime;
   private float wantJump;
   private float wantSlide;
   private int homeLane = 1;
   private double made = 34.0;
   private double nextPower = 170.0;
   private double nextLetter = 120.0;
   private double wingsEnd;
   private int lastPattern = -1;
   private int openLane = 1;
   /** Nur fuer den Selbsttest: bewegt den Laeufer, laesst aber die Strecke in Ruhe. */
   boolean trial;

   Run(long seed) {
      this.random = new Random(seed);
      this.more();
   }

   static float lane(int lane) {
      return (lane - 1) * LANE;
   }

   float speed() {
      return speed(this.z);
   }

   static float speed(double z) {
      return 12.5F + 15.0F * (1.0F - (float)Math.exp(-Math.max(0.0, z) / 2700.0));
   }

   /** 0 am Anfang, 1 nach etwa vier Kilometern. */
   static float hard(double z) {
      return (float)Math.min(1.0, Math.max(0.0, z) / 4000.0);
   }

   int world() {
      return (int)(this.z / WORLD);
   }

   int times() {
      return Math.min(40, this.base + this.world()) * (this.left[TWICE] > 0.0F ? 2 : 1);
   }

   boolean flying() {
      return this.left[WINGS] > 0.0F;
   }

   // ------------------------------------------------------------ Steuerung

   void input(int what) {
      if (this.over) {
         return;
      }

      switch (what) {
         case LEFT, RIGHT -> {
            int to = this.lane + (what == LEFT ? -1 : 1);
            if (to >= 0 && to <= 2) {
               this.lane = to;
               this.events |= TURNED;
               this.turns += this.trial ? 0 : 1;
            }
         }
         case JUMP -> {
            this.wantJump = 0.14F;
            this.wantSlide = 0.0F;
         }
         default -> {
            this.wantSlide = 0.3F;
            this.wantJump = 0.0F;
         }
      }
   }

   // ------------------------------------------------------------ Takt

   void step(float dt) {
      if (this.over) {
         this.overFor += dt;
         if (this.fell) {
            this.vy -= 30.0F * dt;
            this.y += this.vy * dt;
            this.z += this.speed() * 0.5F * dt * Math.max(0.0F, 1.0F - this.overFor);
         }

         return;
      }

      int parts = Math.max(1, (int)Math.ceil(dt * 120.0F));

      for (int i = 0; i < parts && !this.over; i++) {
         this.part(dt / parts);
      }
   }

   private void part(float h) {
      int before = this.world();
      float v = this.speed();
      float ds = v * h;
      this.z += ds;
      this.score += ds * this.times();
      if (this.world() != before) {
         this.events |= CROSSED;
      }

      if (!this.trial) {
         this.roof += this.ground && this.y > HIGH - 0.1F ? ds : 0.0F;
         this.clean += ds;
         this.longest = Math.max(this.longest, this.clean);
      }

      this.stumble = Math.max(0.0F, this.stumble - h);
      this.safe = Math.max(0.0F, this.safe - h);
      this.wantJump = Math.max(0.0F, this.wantJump - h);
      this.wantSlide = Math.max(0.0F, this.wantSlide - h);

      for (int i = 0; i < POWERS; i++) {
         if (this.left[i] > 0.0F) {
            this.left[i] = Math.max(0.0F, this.left[i] - h);
            if (this.left[i] == 0.0F) {
               this.events |= FADED;
               if (i == WINGS) {
                  this.safe = Math.max(this.safe, 1.2F);
                  this.ground = false;
                  this.vy = 0.0F;
               }
            }
         }
      }

      this.sideways(h, v);
      if (this.flying()) {
         this.y += (SKY - this.y) * Math.min(1.0F, h * 5.0F);
         this.vy = 0.0F;
         this.ground = false;
         this.slide = 0.0F;
         this.wantJump = 0.0F;
         this.wantSlide = 0.0F;
      } else {
         this.height(h);
         this.hit();
      }

      if (!this.trial) {
         this.collect(h);
         this.more();
         this.forget();
      }
   }

   private void sideways(float h, float v) {
      float to = lane(this.lane);
      float pace = LANE / (0.165F - 0.035F * hard(this.z)) * h;
      this.x = Math.abs(to - this.x) <= pace ? to : this.x + Math.signum(to - this.x) * pace;
      if (this.x == to) {
         this.homeLane = this.lane;
      }
   }

   private void height(float h) {
      float air = AIR - 0.07F * hard(this.z);
      float g = 8.0F * RISE / (air * air);
      float floor = this.floor();
      if (this.ground) {
         if (floor < this.y - STEP) {
            this.ground = false;
            this.vy = 0.0F;
            this.airTime = 0.0F;
         } else {
            this.y = floor;
         }
      }

      this.slide = Math.max(0.0F, this.slide - h);
      if (this.ground && this.wantJump > 0.0F) {
         this.wantJump = 0.0F;
         this.slide = 0.0F;
         this.ground = false;
         boolean spring = this.left[SPRING] > 0.0F;
         this.vy = spring ? (float)Math.sqrt(2.0F * g * BOUNCE) : g * air * 0.5F;
         this.airTime = 0.0F;
         this.events |= JUMPED;
         if (!this.trial) {
            this.flip = spring || this.random.nextInt(4) == 0;
            this.jumps++;
            this.springs += spring ? 1 : 0;
         }
      } else if (this.ground && this.wantSlide > 0.0F) {
         this.wantSlide = 0.0F;
         this.slide = SLIDING - 0.06F * hard(this.z);
         this.events |= SLID;
         this.slides += this.trial ? 0 : 1;
      }

      if (!this.ground) {
         this.airTime += h;
         if (this.wantSlide > 0.0F) {
            // Nach unten in der Luft: sofort zurueck auf den Boden und dort weiterrutschen.
            this.vy = Math.min(this.vy, -17.0F);
            this.flip = false;
         }

         this.vy -= g * h;
         this.y += this.vy * h;
         if (this.vy <= 0.0F && this.y <= floor) {
            this.y = floor;
            this.vy = 0.0F;
            this.ground = true;
            this.flip = false;
            this.events |= LANDED;
         }

         if (this.y < -1.1F) {
            if (this.safe > 0.0F || this.left[SHIELD] > 0.0F) {
               this.rescue();
            } else {
               this.over = true;
               this.fell = true;
               this.events |= FELL;
            }
         }
      }
   }

   /** Hoehe des Bodens unter den Fuessen; weit unten, wo keiner ist. */
   private float floor() {
      float best = this.hole(this.z, Math.round(this.x / LANE) + 1) ? -100.0F : 0.0F;

      for (Thing t : this.things) {
         if (t.gone || t.kind == GATE || Math.abs(this.x - lane(t.lane)) > HALF + BODY - 0.12F) {
            continue;
         }

         double from = t.front(this.z);
         if (this.z > from + t.length + DEEP || this.z < from - (t.ramp ? RAMP : DEEP)) {
            continue;
         }

         float top = t.high();
         if (this.z < from && t.ramp) {
            top *= (float)(1.0 - (from - this.z) / RAMP);
         }

         if (top <= this.y + STEP && top > best) {
            best = top;
         }
      }

      return best;
   }

   /** Spuren ohne Boden, ein Bit je Spur. */
   int gap(double at) {
      int lanes = 0;

      for (Hole o : this.holes) {
         if (at > o.from && at < o.to) {
            lanes |= o.lanes;
         }
      }

      return lanes;
   }

   boolean hole(double at, int lane) {
      for (Hole o : this.holes) {
         if (at > o.from && at < o.to && (o.lanes >> lane & 1) != 0) {
            return true;
         }
      }

      return false;
   }

   private void hit() {
      if (this.over) {
         return;
      }

      float head = this.y + (this.slide > 0.0F ? 0.86F : 1.7F);

      for (Thing t : this.things) {
         if (t.gone) {
            continue;
         }

         double from = t.front(this.z);
         boolean along = this.z + DEEP > from - (t.ramp ? RAMP : 0.0F) && this.z - DEEP < from + t.length;
         if (!along) {
            t.near = false;
            continue;
         }

         float top = t.high();
         if (t.ramp && this.z < from) {
            // Die Rampe: von vorn laeuft man hinauf, nur ihre Flanke ist fest.
            top *= (float)(1.0 - (from - this.z) / RAMP);
         }

         boolean high = this.y < top - STEP && head > t.low();
         float over = HALF + BODY - Math.abs(this.x - lane(t.lane));
         if (!high || over <= 0.0F) {
            t.near = high;
            continue;
         }

         if (t.near || over < 0.36F) {
            this.bump(t);
         } else {
            this.crash(t);
         }

         return;
      }
   }

   /** Von der Seite gerempelt: zurueck auf die alte Spur. */
   private void bump(Thing t) {
      if (this.left[SHIELD] > 0.0F || this.safe > 0.0F) {
         this.save(t);
         return;
      }

      if (this.stumble > 0.0F) {
         this.crash(t);
         return;
      }

      this.stumble = 3.5F;
      this.clean = this.trial ? this.clean : 0.0;
      this.lane = this.homeLane == t.lane ? t.lane + (this.x > lane(t.lane) ? 1 : -1) : this.homeLane;
      this.lane = Math.max(0, Math.min(2, this.lane));
      float edge = lane(t.lane) + Math.signum(this.x - lane(t.lane)) * (HALF + BODY + 0.01F);
      this.x = edge;
      this.events |= BUMPED;
   }

   private void crash(Thing t) {
      if (this.left[SHIELD] > 0.0F || this.safe > 0.0F) {
         this.save(t);
         return;
      }

      this.over = true;
      this.events |= CRASHED;
   }

   private void save(Thing t) {
      t.gone = true;
      if (this.left[SHIELD] > 0.0F && this.safe <= 0.0F) {
         this.left[SHIELD] = 0.0F;
      }

      this.safe = Math.max(this.safe, 1.0F);
      this.clean = this.trial ? this.clean : 0.0;
      this.events |= SAVED;
   }

   /** Aus dem Loch zurueck nach oben, bis zum naechsten festen Boden. */
   private void rescue() {
      this.left[SHIELD] = 0.0F;
      this.safe = 1.6F;
      this.y = 0.6F;
      this.vy = 9.0F;
      this.events |= SAVED;

      for (Hole o : this.holes) {
         if (this.z > o.from - 1.0 && this.z < o.to) {
            o.to = o.from;
         }
      }
   }

   /** Weiterlaufen nach dem Ende: der Weg vor dem Spieler wird frei. */
   void revive() {
      for (Thing t : this.things) {
         double from = t.front(this.z);
         if (from < this.z + 26.0 && from + t.length > this.z - 3.0) {
            t.gone = true;
         }
      }

      for (Hole o : this.holes) {
         if (o.from < this.z + 14.0) {
            o.to = o.from;
         }
      }

      this.over = false;
      this.fell = false;
      this.overFor = 0.0F;
      this.y = 0.0F;
      this.vy = 0.0F;
      this.ground = true;
      this.slide = 0.0F;
      this.stumble = 0.0F;
      this.safe = 2.4F;
      java.util.Arrays.fill(this.left, 0.0F);
      this.x = lane(this.lane);
      this.homeLane = this.lane;
   }

   private void collect(float h) {
      float body = this.y + (this.slide > 0.0F ? 0.45F : 0.9F);
      boolean pulls = this.left[MAGNET] > 0.0F;

      for (Shard s : this.shards) {
         if (s.taken || s.z > this.z + 12.0) {
            continue;
         }

         if (pulls && s.pull == 0.0F && s.z > this.z - 1.0 && s.z < this.z + 9.0) {
            s.pull = 0.001F;
         }

         if (s.pull > 0.0F) {
            s.pull = Math.min(1.0F, s.pull + h * 4.2F);
            float k = s.pull * s.pull;
            s.x += (this.x - s.x) * k;
            s.y += (body - s.y) * k;
            s.z += (this.z + 0.4 - s.z) * k;
         }

         if (s.pull >= 1.0F || Math.abs(s.z - this.z) < 0.75 && Math.abs(s.x - this.x) < 0.8F && Math.abs(s.y - body) < 1.05F) {
            s.taken = true;
            this.gathered++;
            this.score += 5.0 * this.times();
            this.events |= SHARD;
         }
      }

      for (Power p : this.powers) {
         if (!p.taken && Math.abs(p.z - this.z) < 0.8 && Math.abs(lane(p.lane) - this.x) < 0.85F && this.y < 2.0F) {
            p.taken = true;
            if (p.kind == LETTER) {
               this.letters++;
               this.events |= FOUND;
               continue;
            }

            this.picked++;
            this.lastPower = p.kind;
            this.left[p.kind] = this.full[p.kind];
            this.events |= POWER;
            if (p.kind == WINGS) {
               this.skyLine();
            }
         }
      }
   }

   private void forget() {
      double gone = this.z - 12.0;
      this.things.removeIf(t -> t.front(this.z) + t.length < gone);
      this.holes.removeIf(o -> o.to < gone);
      this.shards.removeIf(s -> s.taken || s.z < gone);
      this.powers.removeIf(p -> p.z < gone);
   }

   // ------------------------------------------------------------ Strecke

   private float r(float from, float to) {
      return from + this.random.nextFloat() * (to - from);
   }

   private Thing put(int kind, int lane, double z, float length) {
      Thing t = new Thing();
      t.kind = kind;
      t.lane = lane;
      t.z = z;
      t.length = length;
      t.look = this.random.nextInt() & 0x7FFFFFFF;
      this.things.add(t);
      return t;
   }

   private void row(int kind, int lane, double z) {
      this.put(kind, lane, z, kind == HURDLE ? 0.7F : kind == GATE ? 0.55F : 1.2F);
   }

   /** Schlitten, der dem Laeufer entgegenkommt: beide treffen sich bei {@code meet}, vorbei ist er nach {@code pass}. */
   private void drift(int lane, double meet, float pass) {
      Thing t = this.put(SLED, lane, meet + DRIFT * WAKE / (1.0F + DRIFT), pass * (1.0F + DRIFT));
      t.moving = true;
   }

   private void hole(int lanes, double from, float length) {
      Hole o = new Hole();
      o.from = from;
      o.to = from + length;
      o.lanes = lanes;
      this.holes.add(o);
   }

   private void shard(float x, float y, double z) {
      Shard s = new Shard();
      s.x = x;
      s.y = y;
      s.z = z;
      this.shards.add(s);
   }

   private float gap() {
      return speed(this.made) * 0.125F;
   }

   private void line(int lane, double from, double to, float y) {
      for (double at = from; at <= to; at += this.gap()) {
         this.shard(lane(lane), y + 0.75F, at);
      }
   }

   /** Bogen genau auf dem Weg eines Sprungs ueber {@code middle}. */
   private void arc(int lane, double middle, float ground) {
      float v = speed(middle);
      float half = AIR * v * 0.5F;

      for (int i = -2; i <= 2; i++) {
         float t = i / 2.6F;
         this.shard(lane(lane), ground + 0.8F + RISE * (1.0F - t * t), middle + t * half);
      }
   }

   /** Weg in der Luft, solange die Fluegel tragen. */
   private void skyLine() {
      float v = this.speed();
      double from = this.z + v * 1.0;
      this.wingsEnd = this.z + v * this.full[WINGS];
      int lane = this.lane;
      int n = 0;

      for (double at = from; at < this.wingsEnd - v * 0.4; at += v * 0.12F) {
         if (++n % 9 == 0) {
            lane = lane == 1 ? this.random.nextBoolean() ? 0 : 2 : 1;
         }

         this.shard(lane(lane), SKY + 0.75F, at);
      }
   }

   private void more() {
      while (this.made < this.z + 118.0) {
         this.section();
      }
   }

   private void section() {
      float d = hard(this.made);
      float v = speed(this.made);
      float beat = v * (1.06F - 0.42F * d);
      // Um das Tor zur naechsten Welt bleibt der Weg frei.
      double into = this.made % WORLD;
      if (this.made > 100.0 && (into > WORLD - 26.0F || into < 9.0)) {
         double to = into < 9.0 ? this.made - into + 9.0 : this.made - into + WORLD + 9.0;
         this.line(1, this.made, to - 4.0, 0.0F);
         this.made = to;
         return;
      }

      boolean letter = this.letters < this.word.length() && this.made > this.nextLetter;
      if (letter || this.made > this.nextPower) {
         Power p = new Power();
         if (letter) {
            this.nextLetter = this.made + this.r(240.0F, 360.0F);
            p.kind = LETTER;
         } else {
            this.nextPower = this.made + this.r(210.0F, 330.0F);
            p.kind = this.random.nextInt(POWERS);
         }

         p.lane = this.random.nextInt(3);
         p.z = this.made + beat * 0.5F;
         this.powers.add(p);
         this.openLane = p.lane;
         this.made += beat;
         return;
      }

      int pattern;
      do {
         float roll = this.random.nextFloat() * 100.0F;
         if (this.made < 90.0) {
            pattern = 0;
         } else if (roll < 26.0F) {
            pattern = 0;
         } else if (roll < 42.0F) {
            pattern = 1;
         } else if (roll < 62.0F) {
            pattern = 2;
         } else if (roll < 74.0F) {
            pattern = this.made < 300.0 ? 6 : 3;
         } else if (roll < 86.0F) {
            pattern = this.made < 160.0 ? 0 : 4;
         } else if (roll < 95.0F) {
            pattern = this.made < 260.0 ? 1 : 5;
         } else {
            pattern = 6;
         }
      } while (pattern == this.lastPattern && pattern != 0);

      this.lastPattern = pattern;
      switch (pattern) {
         case 0 -> this.wall(d, beat);
         case 1 -> this.slalom(d, v, beat);
         case 2 -> this.sleds(v, beat);
         case 3 -> this.convoy(d, v, beat);
         case 4 -> this.gaps(d, v, beat);
         case 5 -> this.gauntlet(d, v, beat);
         default -> this.treat(v, beat);
      }
   }

   private int near(int lane) {
      return lane == 1 ? this.random.nextBoolean() ? 0 : 2 : 1;
   }

   /** Eine Reihe quer ueber den Weg, mindestens eine Spur ist zu schaffen. */
   private void wall(float d, float beat) {
      int open = this.random.nextFloat() < 0.4F ? this.openLane : this.near(this.openLane);
      double at = this.made;

      for (int l = 0; l < 3; l++) {
         float roll = this.random.nextFloat();
         if (l == open) {
            if (roll < 0.34F) {
               this.row(HURDLE, l, at);
               this.arc(l, at + 0.35, 0.0F);
            } else if (roll < 0.62F) {
               this.row(GATE, l, at);
               this.line(l, at - 3.0, at + 3.0, -0.35F);
            } else {
               this.line(l, at - 4.0, at + 4.0, 0.0F);
            }
         } else if (roll < 0.45F + 0.3F * d) {
            this.row(TOWER, l, at);
         } else if (roll < 0.75F) {
            this.row(this.random.nextBoolean() ? HURDLE : GATE, l, at);
         }
      }

      this.openLane = open;
      this.made += beat;
   }

   /** Mehrere Reihen, die offene Spur wandert. */
   private void slalom(float d, float v, float beat) {
      int rows = 3 + this.random.nextInt(2);
      float apart = Math.max(beat * 0.72F, v * 0.52F);

      for (int i = 0; i < rows; i++) {
         int open = this.near(this.openLane);

         for (int l = 0; l < 3; l++) {
            if (l != open) {
               this.row(TOWER, l, this.made);
            } else if (this.random.nextFloat() < 0.25F * d) {
               this.row(this.random.nextBoolean() ? HURDLE : GATE, l, this.made);
            } else {
               this.line(l, this.made - 1.4, this.made + 1.4, 0.0F);
            }
         }

         this.openLane = open;
         this.made += apart;
      }

      this.made += beat * 0.45F;
   }

   /** Schwebende Lastschlitten: ueber die Rampe hinauf und von einem zum naechsten springen. */
   private void sleds(float v, float beat) {
      int up = this.random.nextFloat() < 0.5F ? this.openLane : this.near(this.openLane);
      int side = this.near(up);
      int third = 3 - up - side;
      double at = this.made + RAMP * 0.6;
      float first = this.r(9.0F, 14.0F);
      Thing a = this.put(SLED, up, at, first);
      a.ramp = true;
      this.line(up, at + 1.0, at + first - v * 0.28, HIGH);
      double end = at + first;
      if (this.random.nextFloat() < 0.65F) {
         float jump = v * 0.3F;
         float second = this.r(8.0F, 13.0F);
         this.put(SLED, up, end + jump, second);
         this.arc(up, end + jump * 0.5, HIGH);
         this.line(up, end + jump + v * 0.26, end + jump + second - 0.6, HIGH);
         end += jump + second;
      }

      // Daneben: eine Spur dicht, die andere mit Hindernissen, die man auch vom Boden aus schafft.
      if (this.random.nextFloat() < 0.6F) {
         this.put(SLED, side, at + this.r(3.0F, 6.0F), this.r(8.0F, 12.0F));
      } else {
         this.row(TOWER, side, at + this.r(2.0F, 5.0F));
      }

      for (double z = at + this.r(1.0F, 3.0F); z < end; z += beat * 0.95F) {
         this.row(this.random.nextBoolean() ? HURDLE : GATE, third, z);
      }

      this.openLane = up;
      this.made = end + beat * 0.8F;
   }

   /** Schlitten, die entgegenkommen. */
   private void convoy(float d, float v, float beat) {
      int open = this.random.nextFloat() < 0.35F ? this.openLane : this.near(this.openLane);
      int one = this.near(open);
      int two = 3 - open - one;
      double meet = this.made + 2.0;
      float pass = this.r(7.0F, 11.0F);
      this.drift(one, meet, pass);
      if (this.random.nextFloat() < 0.35F + 0.4F * d) {
         this.drift(two, meet + this.r(0.0F, 4.0F), this.r(6.0F, 10.0F));
      } else {
         this.row(this.random.nextBoolean() ? HURDLE : GATE, two, meet + pass * 0.4F);
      }

      this.line(open, meet - 2.0, meet + pass, 0.0F);
      if (this.random.nextFloat() < 0.5F * d + 0.15F) {
         this.row(HURDLE, open, meet + pass + beat * 0.5F);
         this.arc(open, meet + pass + beat * 0.5F + 0.35, 0.0F);
      }

      this.openLane = open;
      // Bis die Schlitten vorbei sind, darf in ihrer Spur nichts stehen: sie kaemen sonst mitten hindurch.
      this.made = meet + pass * (1.0F + DRIFT) + DRIFT * WAKE / (1.0F + DRIFT) + beat * 0.3F;
   }

   /** Fehlende Platten: springen oder die Spur mit Boden nehmen. */
   private void gaps(float d, float v, float beat) {
      float length = v * (0.27F + 0.05F * d);
      if (this.random.nextFloat() < 0.5F) {
         this.hole(7, this.made, length);
         this.arc(this.openLane, this.made + length * 0.5F, 0.0F);
      } else {
         int keep = this.near(this.openLane);
         this.hole(7 & ~(1 << keep), this.made, length * 2.2F);
         this.line(keep, this.made, this.made + length * 2.0F, 0.0F);
         this.openLane = keep;
         this.made += length * 1.2F;
      }

      this.made += length + beat * 0.85F;
   }

   /** Springen und rutschen im Wechsel, auf allen Spuren. */
   private void gauntlet(float d, float v, float beat) {
      int rows = 2 + this.random.nextInt(2);
      boolean low = this.random.nextBoolean();
      float apart = Math.max(beat * 0.95F, v * 0.8F);

      for (int i = 0; i < rows; i++) {
         for (int l = 0; l < 3; l++) {
            this.row(low ? HURDLE : GATE, l, this.made);
         }

         if (low) {
            this.arc(this.openLane, this.made + 0.35, 0.0F);
         } else {
            this.line(this.openLane, this.made - 2.0, this.made + 2.0, -0.35F);
         }

         low = !low;
         this.made += apart;
      }

      this.made += beat * 0.3F;
   }

   /** Verschnaufen: nur Splitter in Schlangenlinie. */
   private void treat(float v, float beat) {
      int lane = this.openLane;

      for (int i = 0; i < 3; i++) {
         this.line(lane, this.made, this.made + v * 0.5F, 0.0F);
         lane = this.near(lane);
         this.made += v * 0.72F;
      }

      this.openLane = lane;
      this.made += beat * 0.2F;
   }

   // ------------------------------------------------------------ Nur fuer den Selbsttest

   /** Alles, was sich beim Laufen aendert, ausser der Strecke. */
   double[] mark() {
      return new double[]{
         this.z, this.x, this.y, this.vy, this.lane, this.ground ? 1 : 0, this.slide, this.stumble, this.safe, this.over ? 1 : 0, this.fell ? 1 : 0, this.score, this.wantJump,
         this.wantSlide, this.homeLane, this.airTime
      };
   }

   void reset(double[] m) {
      this.z = m[0];
      this.x = (float)m[1];
      this.y = (float)m[2];
      this.vy = (float)m[3];
      this.lane = (int)m[4];
      this.ground = m[5] != 0;
      this.slide = (float)m[6];
      this.stumble = (float)m[7];
      this.safe = (float)m[8];
      this.over = m[9] != 0;
      this.fell = m[10] != 0;
      this.score = m[11];
      this.wantJump = (float)m[12];
      this.wantSlide = (float)m[13];
      this.homeLane = (int)m[14];
      this.airTime = (float)m[15];

      for (Thing t : this.things) {
         t.near = false;
      }
   }
}
