package com.vexor.phone.audio;

import java.util.Random;

/** Rechnet Klaenge aus Schwingungen und Rauschen. Alles, was das Handy hoeren laesst, entsteht hier. */
final class Synth {
   static final int RATE = 44100;
   final float[] out;
   private final Random random = new Random(7L);

   Synth(float seconds) {
      this.out = new float[Math.round(seconds * RATE)];
   }

   static float note(int midi) {
      return 440.0F * (float)Math.pow(2.0, (midi - 69) / 12.0);
   }

   /** Glas: Grundton mit unreinen Obertoenen, die schneller verklingen. */
   Synth bell(float at, float hz, float gain, float decay) {
      float[] ratio = {1.0F, 2.0F, 3.01F, 4.17F, 5.43F};
      float[] level = {1.0F, 0.42F, 0.24F, 0.13F, 0.07F};

      for (int p = 0; p < ratio.length; p++) {
         this.tone(at, decay * 4.0F / (1.0F + p * 0.8F), hz * ratio[p], hz * ratio[p], gain * level[p], 0.002F, decay / (1.0F + p * 0.9F), 0);
      }

      return this;
   }

   /**
    * Ein Ton mit Gleiten von a nach b.
    *
    * @param decay Zeit bis auf ein Drittel, 0 = gleich laut bis zum Ende
    * @param shape 0 Sinus, 1 Dreieck, 2 weicher Saegezahn, 3 weiches Rechteck
    */
   Synth tone(float at, float seconds, float a, float b, float gain, float attack, float decay, int shape) {
      int from = Math.round(at * RATE);
      int n = Math.round(seconds * RATE);
      double phase = 0.0;

      for (int i = 0; i < n; i++) {
         float t = i / (float)RATE;
         float k = i / (float)n;
         double hz = a * Math.pow(b / a, k);
         phase += hz / RATE;
         float s = wave(shape, phase, hz);
         float env = Math.min(1.0F, t / Math.max(1.0E-4F, attack));
         env *= decay > 0.0F ? (float)Math.exp(-t / decay) : 1.0F;
         env *= Math.min(1.0F, (n - i) / (0.004F * RATE));
         this.add(from + i, s * env * gain);
      }

      return this;
   }

   private static float wave(int shape, double phase, double hz) {
      double w = phase * Math.PI * 2.0;
      if (shape == 0) {
         return (float)Math.sin(w);
      }

      // Aus Teiltoenen zusammengesetzt, damit hohe Toene nicht kratzen.
      double sum = 0.0;
      int most = (int)Math.min(shape == 1 ? 7 : 14, RATE * 0.45 / hz);

      for (int h = 1; h <= most; h++) {
         switch (shape) {
            case 1 -> {
               if ((h & 1) == 1) {
                  sum += Math.sin(w * h) / (h * h) * ((h / 2 & 1) == 0 ? 0.81 : -0.81);
               }
            }
            case 2 -> sum += Math.sin(w * h) / h * 0.55 * Math.exp(-h * 0.10);
            default -> {
               if ((h & 1) == 1) {
                  sum += Math.sin(w * h) / h * 0.95 * Math.exp(-h * 0.08);
               }
            }
         }
      }

      return (float)sum;
   }

   /** Rauschen durch ein bewegtes Bandfilter: Wischen, Klicken, Aufprall. */
   Synth noise(float at, float seconds, float hzFrom, float hzTo, float sharp, float gain, float attack, float decay) {
      int from = Math.round(at * RATE);
      int n = Math.round(seconds * RATE);
      float low = 0.0F;
      float band = 0.0F;

      for (int i = 0; i < n; i++) {
         float t = i / (float)RATE;
         float hz = (float)(hzFrom * Math.pow(hzTo / hzFrom, i / (float)n));
         float f = 2.0F * (float)Math.sin(Math.PI * Math.min(0.24F, hz / RATE));
         float x = this.random.nextFloat() * 2.0F - 1.0F;
         low += f * band;
         float high = x - low - sharp * band;
         band += f * high;
         float env = Math.min(1.0F, t / Math.max(1.0E-4F, attack)) * (float)Math.exp(-t / decay) * Math.min(1.0F, (n - i) / (0.004F * RATE));
         this.add(from + i, band * env * gain);
      }

      return this;
   }

   /** Tiefer Schlag mit fallender Tonhoehe. */
   Synth kick(float at, float gain) {
      return this.tone(at, 0.32F, 150.0F, 42.0F, gain, 0.001F, 0.11F, 0).noise(at, 0.012F, 2500.0F, 1200.0F, 0.9F, gain * 0.35F, 0.0005F, 0.006F);
   }

   private void add(int i, float v) {
      if (i >= 0 && i < this.out.length) {
         this.out[i] += v;
      }
   }

   /** Nachhall aus vier Kammfiltern; laeuft am Ende in den Anfang ueber, wenn der Klang endlos laufen soll. */
   Synth room(float amount, float seconds, boolean loop) {
      int[] delay = {1557, 1617, 1491, 1422};
      float[] wet = new float[this.out.length];

      for (int d : delay) {
         float back = (float)Math.pow(0.001, d / (float)RATE / seconds);
         float[] line = new float[d];
         int at = 0;
         float dull = 0.0F;
         int passes = loop ? 2 : 1;

         for (int pass = 0; pass < passes; pass++) {
            for (int i = 0; i < this.out.length; i++) {
               float y = line[at];
               dull += (y - dull) * 0.55F;
               line[at] = this.out[i] + dull * back;
               at = (at + 1) % d;
               if (pass == passes - 1) {
                  wet[i] += y * 0.25F;
               }
            }
         }
      }

      for (int i = 0; i < wet.length; i++) {
         this.out[i] += wet[i] * amount;
      }

      return this;
   }

   short[] pcm(float gain) {
      short[] s = new short[this.out.length];

      for (int i = 0; i < s.length; i++) {
         s[i] = (short)Math.round(Math.tanh(this.out[i] * gain) * 32000.0);
      }

      return s;
   }

   /** Alle Klaenge gleich laut, gemessen an ihrer lautesten Zwanzigstelsekunde; {@code gain} setzt sie danach zueinander ins Verhaeltnis. */
   Speaker.Clip clip(float gain) {
      int n = RATE / 20;
      double sum = 0.0;
      double most = 1.0E-9;

      for (int i = 0; i < this.out.length; i++) {
         sum += (double)this.out[i] * this.out[i];
         if (i >= n) {
            sum -= (double)this.out[i - n] * this.out[i - n];
         }

         most = Math.max(most, sum / n);
      }

      return new Speaker.Clip(this.pcm((float)(0.2 / Math.sqrt(most)) * gain), RATE, false);
   }
}
