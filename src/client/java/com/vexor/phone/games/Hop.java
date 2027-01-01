package com.vexor.phone.games;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Die Regeln von SKYHOP ohne jedes Bild: Flug nach +x, y ist oben, eine Einheit ist ein Block. */
final class Hop {
   static final int FLAPPED = 1;
   static final int PASSED = 2;
   static final int SHARD = 4;
   static final int HIT = 8;
   static final int FELL = 16;
   static final int CROSSED = 32;
   /** Nach so vielen Toren beginnt die naechste Welt. */
   static final int WORLD = 10;
   static final float WIDE = 0.8F;
   static final float TOP = 11.0F;
   private static final float GRAVITY = 21.0F;
   private static final float FLAP = 6.9F;
   private static final float BODY_X = 0.34F;
   private static final float BODY_Y = 0.36F;

   static final class Gate {
      double x;
      float middle;
      float gap;
      /** Hub und Tempo, mit dem das Tor auf und ab gleitet; 0 = steht still. */
      float swing;
      float pace;
      float phase;
      int number;
      int look;
      boolean shard;
      boolean passed;

      float at(float time) {
         return this.middle + (this.swing == 0.0F ? 0.0F : (float)Math.sin(time * this.pace + this.phase) * this.swing);
      }
   }

   final List<Gate> gates = new ArrayList<>();
   private final Random random;
   double x;
   float y = 5.4F;
   float vy;
   float time;
   /** Seit dem letzten Fluegelschlag. */
   float flapFor = 9.0F;
   int score;
   int gathered;
   int events;
   boolean started;
   boolean over;
   float overFor;
   private int made;
   private double next = 9.5;
   private float last = 5.4F;

   Hop(long seed) {
      this.random = new Random(seed);
      this.more();
   }

   static float hard(int gate) {
      return Math.min(1.0F, gate / 45.0F);
   }

   float speed() {
      return 3.5F + 1.15F * hard(this.score);
   }

   int world() {
      return this.score / WORLD;
   }

   void flap() {
      if (!this.over) {
         this.started = true;
         this.vy = FLAP;
         this.flapFor = 0.0F;
         this.events |= FLAPPED;
      }
   }

   void step(float dt) {
      this.time += dt;
      this.flapFor += dt;
      if (!this.started) {
         // Vor dem ersten Schlag schwebt er auf der Stelle.
         this.y = 5.4F + (float)Math.sin(this.time * 2.6F) * 0.22F;
         this.x += 2.2F * dt;
         this.next += 2.2F * dt;
         for (Gate g : this.gates) {
            g.x += 2.2F * dt;
         }

         return;
      }

      int parts = Math.max(1, (int)Math.ceil(dt * 120.0F));
      float h = dt / parts;

      for (int i = 0; i < parts; i++) {
         this.part(h);
      }
   }

   private void part(float h) {
      this.vy = Math.max(-13.0F, this.vy - GRAVITY * h);
      this.y += this.vy * h;
      if (this.over) {
         this.overFor += h;
         this.x += Math.max(0.0F, 1.0F - this.overFor * 1.6F) * -1.6F * h;
         return;
      }

      this.x += this.speed() * h;
      if (this.y > TOP - BODY_Y) {
         this.y = TOP - BODY_Y;
         this.vy = Math.min(this.vy, 0.0F);
      }

      if (this.y < -0.9F) {
         this.end(FELL);
         return;
      }

      for (Gate g : this.gates) {
         if (!g.passed && this.x > g.x + WIDE * 0.5F) {
            g.passed = true;
            int before = this.world();
            this.score++;
            this.events |= PASSED;
            if (this.world() != before) {
               this.events |= CROSSED;
            }
         }

         float middle = g.at(this.time);
         if (g.shard && Math.abs(this.x - g.x) < 0.7 && Math.abs(this.y - middle) < 0.95F) {
            g.shard = false;
            this.gathered++;
            this.events |= SHARD;
         }

         if (Math.abs(this.x - g.x) < WIDE + BODY_X && (this.y - BODY_Y < middle - g.gap * 0.5F || this.y + BODY_Y > middle + g.gap * 0.5F)) {
            this.end(HIT);
            return;
         }
      }

      this.more();
      this.gates.removeIf(g -> g.x < this.x - 9.0);
   }

   private void end(int why) {
      this.over = true;
      this.events |= why;
      if (why == HIT) {
         this.vy = 5.2F;
      }
   }

   private void more() {
      while (this.next < this.x + 26.0) {
         float d = hard(this.made);
         Gate g = new Gate();
         g.x = this.next;
         g.number = this.made + 1;
         g.look = this.random.nextInt() & 0x7FFFFFFF;
         g.gap = 3.65F - 0.8F * d;
         // Nie weiter weg als ein ruhiger Flug schafft
         float reach = 3.1F + 0.7F * d;
         float low = 1.5F + g.gap * 0.5F;
         float high = TOP - 1.6F - g.gap * 0.5F;
         g.middle = Math.max(low, Math.min(high, this.last + (this.random.nextFloat() * 2.0F - 1.0F) * reach));
         if (this.made >= 12 && this.random.nextFloat() < 0.2F + 0.35F * d) {
            g.swing = 0.45F + 0.5F * d;
            g.pace = 1.1F + this.random.nextFloat() * 0.6F;
            g.phase = this.random.nextFloat() * 6.28F;
            g.middle = Math.max(low + g.swing, Math.min(high - g.swing, g.middle));
            g.gap += 0.25F;
         }

         g.shard = this.random.nextFloat() < 0.6F;
         this.last = g.middle;
         this.gates.add(g);
         this.made++;
         this.next += 5.3F + 0.5F * d;
      }
   }
}
