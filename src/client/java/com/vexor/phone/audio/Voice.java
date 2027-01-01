package com.vexor.phone.audio;

import java.util.Arrays;

/**
 * Macht aus dem Mikrofon verstaendliche Sprache: Brummen weg, Pausen weg, leise und laute Stimmen gleich laut. Danach wird der Ton
 * auf ein Viertel gepackt (IMA ADPCM). Jedes Paket laesst sich fuer sich auspacken.
 *
 * Ein Objekt gehoert zu einem Mikrofon und einem Faden.
 */
public final class Voice {
   public static final int RATE = 16_000;
   /** Werte je Paket: 60 Millisekunden. */
   public static final int FRAME = 960;
   public static final int PACKED = 3 + FRAME / 2;
   private static final int[] STEPS = {
      7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190,
      209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499,
      2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350, 22385,
      24623, 27086, 29794, 32767
   };
   private static final int[] MOVES = {-1, -1, -1, -1, 2, 4, 6, 8};
   private static final byte[][] SILENCE = {};
   /** Darunter ist es sicher keine Stimme, auch in einem voellig stillen Zimmer. */
   private static final float LEAST = 0.0035F;
   private static final int HOLD = 6;
   private static final float WANTED = 0.14F;
   private static final int PART = FRAME / 3;
   private static final long SLOT = 20_000_000L;
   private final float[] now = new float[FRAME];
   private final float[] before = new float[FRAME];
   private boolean kept;
   private final HighPass low = new HighPass();
   /** Grundrauschen des Zimmers. */
   private float floor = 0.004F;
   private final Echo echo = new Echo();
   private float loud = 0.1F;
   private int spoken;
   private float gain = 1.0F;
   /** Verstaerkung am Ende des letzten Pakets. */
   private float edge;
   private int open;
   private int predicted;
   private int index;
   private volatile float level;

   /** Wie laut man gerade spricht, 0 = still. */
   public float level() {
      return this.level;
   }

   public void reset() {
      this.open = 0;
      this.kept = false;
      this.level = 0.0F;
   }

   /** Merkt sich, was ab wann aus dem Lautsprecher kommt. Darf von einem anderen Faden kommen. */
   public void played(short[] pcm, float volume, long at) {
      this.echo.played(pcm, volume, at);
   }

   /**
    * @param pcm genau {@link #FRAME} Werte
    * @param at Zeitpunkt des letzten Werts, auf derselben Uhr wie bei {@link #played}
    * @return fertige Pakete; keines, solange niemand spricht, und zwei, wenn gerade jemand anfaengt (damit kein Wortanfang fehlt)
    */
   public byte[][] speak(short[] pcm, long at) {
      float most = 0.0F;
      float least = Float.MAX_VALUE;
      float quiet = Math.max(LEAST, this.floor * 3.2F);
      float over = 0.0F;
      boolean guarded = false;

      for (int p = 0; p < 3; p++) {
         double sum = 0.0;

         for (int i = p * PART; i < (p + 1) * PART; i++) {
            float y = this.low.next(pcm[i] / 32768.0F);
            this.now[i] = y;
            sum += y * y;
         }

         float rms = (float)Math.sqrt(sum / PART);
         most = Math.max(most, rms);
         least = Math.min(least, rms);
         float back = this.echo.expect(rms, at - (2 - p) * SLOT);
         if (back > quiet) {
            // Der andere spricht: ein kurzer Ausreisser kann noch Echo sein, zwei Drittel eines Pakets sind es nicht mehr.
            guarded = true;
            over += rms > back * 2.0F ? 1.0F : rms > back ? 0.5F : 0.0F;
         } else if (rms > quiet) {
            over += 1.0F;
         }
      }

      this.floor = least < this.floor ? this.floor * 0.6F + least * 0.4F : Math.min(0.05F, this.floor * 1.008F + 1.0E-6F);
      boolean speaking = over >= 1.0F;
      if (speaking) {
         this.open = HOLD;
      } else if (this.open > 0) {
         this.open = Math.max(0, this.open - (guarded && this.open > 2 ? 2 : 1));
      }
      boolean send = this.open > 0;
      this.level = send ? Math.min(1.0F, most * this.gain * 4.0F) : 0.0F;
      if (speaking) {
         // In den ersten Sekunden lernt es schnell, wie laut diese Stimme ueberhaupt ist.
         this.loud += (most - this.loud) * (most > this.loud ? 0.25F : this.spoken < 40 ? 0.16F : 0.04F);
         this.spoken++;
      }

      if (!send) {
         System.arraycopy(this.now, 0, this.before, 0, FRAME);
         this.kept = true;
         return SILENCE;
      }

      float want = Math.max(0.6F, Math.min(9.0F, WANTED / Math.max(0.004F, this.loud)));
      this.gain = this.kept ? want : this.gain + (want - this.gain) * 0.25F;
      // Das letzte Paket vor einer Pause klingt aus.
      float to = this.open == 1 ? 0.0F : this.gain;
      byte[][] out = this.kept
         ? new byte[][]{this.finish(this.before, 0.0F, this.gain), this.finish(this.now, this.gain, to)}
         : new byte[][]{this.finish(this.now, this.edge, to)};
      this.edge = to;
      this.kept = false;
      return out;
   }

   /** Gleitet von einer Lautstaerke zur anderen, damit nichts knackt, und faengt Spitzen weich ab. */
   private byte[] finish(float[] from, float first, float last) {
      short[] pcm = new short[FRAME];

      for (int i = 0; i < FRAME; i++) {
         pcm[i] = soft(from[i] * (first + (last - first) * i / FRAME));
      }

      return this.pack(pcm);
   }

   /** Faengt Spitzen weich ab. Hoechstens 0,95: das Packen schiesst manchmal etwas ueber das Ziel hinaus. */
   static short soft(float v) {
      float a = Math.abs(v);
      if (a > 0.7F) {
         v = Math.signum(v) * (0.7F + 0.25F * (float)Math.tanh((a - 0.7F) / 0.25F));
      }

      return (short)Math.round(v * 32767.0F);
   }

   /** Hochpass bei 90 Hz (Butterworth, 16 kHz): nimmt Brummen und Tritte weg, laesst jede Stimme durch. */
   static final class HighPass {
      private float x1;
      private float x2;
      private float y1;
      private float y2;

      float next(float x) {
         float y = 0.975318F * x - 1.950637F * this.x1 + 0.975318F * this.x2 + 1.950028F * this.y1 - 0.951246F * this.y2;
         this.x2 = this.x1;
         this.x1 = x;
         this.y2 = this.y1;
         this.y1 = Math.abs(y) < 1.0E-12F ? 0.0F : y;
         return y;
      }
   }

   public static float loudness(short[] pcm) {
      double sum = 0.0;
      for (short s : pcm) {
         sum += (double)s * s;
      }

      return pcm.length == 0 ? 0.0F : (float)Math.sqrt(sum / pcm.length) / 32768.0F;
   }

   // ------------------------------------------------------------ Packen

   byte[] pack(short[] pcm) {
      byte[] out = new byte[3 + (pcm.length + 1) / 2];
      out[0] = (byte)this.predicted;
      out[1] = (byte)(this.predicted >> 8);
      out[2] = (byte)this.index;
      int at = this.predicted;
      int ix = this.index;

      for (int i = 0; i < pcm.length; i++) {
         int step = STEPS[ix];
         int diff = pcm[i] - at;
         int code = 0;
         if (diff < 0) {
            code = 8;
            diff = -diff;
         }

         int move = step >> 3;
         if (diff >= step) {
            code |= 4;
            diff -= step;
            move += step;
         }

         if (diff >= step >> 1) {
            code |= 2;
            diff -= step >> 1;
            move += step >> 1;
         }

         if (diff >= step >> 2) {
            code |= 1;
            move += step >> 2;
         }

         at = limit((code & 8) != 0 ? at - move : at + move);
         ix = Math.max(0, Math.min(STEPS.length - 1, ix + MOVES[code & 7]));
         out[3 + (i >> 1)] |= (byte)((i & 1) == 0 ? code : code << 4);
      }

      this.predicted = at;
      this.index = ix;
      return out;
   }

   /** Packt aus, was von der anderen Seite kam; Unsinn ergibt Rauschen, aber nie einen Fehler. */
   public static short[] unpack(byte[] data, int from, int length) {
      if (length < 4 || from < 0 || from + length > data.length) {
         return new short[0];
      }

      int at = (short)(data[from] & 255 | data[from + 1] << 8);
      int ix = Math.max(0, Math.min(STEPS.length - 1, data[from + 2] & 255));
      short[] out = new short[(length - 3) * 2];

      for (int i = 0; i < out.length; i++) {
         int code = data[from + 3 + (i >> 1)] >> ((i & 1) == 0 ? 0 : 4) & 15;
         int step = STEPS[ix];
         int move = step >> 3;
         if ((code & 4) != 0) {
            move += step;
         }

         if ((code & 2) != 0) {
            move += step >> 1;
         }

         if ((code & 1) != 0) {
            move += step >> 2;
         }

         at = limit((code & 8) != 0 ? at - move : at + move);
         ix = Math.max(0, Math.min(STEPS.length - 1, ix + MOVES[code & 7]));
         out[i] = (short)at;
      }

      return out;
   }

   private static int limit(int v) {
      return Math.max(-32768, Math.min(32767, v));
   }

   static int[] steps() {
      return Arrays.copyOf(STEPS, STEPS.length);
   }

   // ------------------------------------------------------------ Echo

   /**
    * Wer ohne Kopfhoerer spielt, dessen Mikrofon hoert den anderen aus den Lautsprechern mit. Hier steht, wann der andere wie laut zu
    * hoeren war. Weil das Echo immer gleich spaet und gleich stark zurueckkommt, laesst es sich am Muster der Lautstaerke erkennen.
    *
    * Mit Kopfhoerern gibt es kein solches Muster, dann haelt dieser Schutz nichts zurueck.
    */
   static final class Echo {
      /** Von etwas zu frueh (die Uhr des Lautsprechers ist nur ungefaehr) bis gut eine halbe Sekunde spaeter. */
      private static final int EARLY = 3;
      private static final int LAGS = 33;
      private static final int TAIL = 6;
      private static final float FADE = 0.9993F;
      private final float[] level = new float[256];
      private final long[] slots = new long[256];
      private final double[] f = new double[LAGS];
      private final double[] ff = new double[LAGS];
      private final double[] fm = new double[LAGS];
      private double n;
      private double m;
      private double mm;
      private int lag;
      private double match;
      /** So viel leiser als aus dem Lautsprecher kommt der andere zurueck, in Dezibel. */
      private float back = -16.0F;

      synchronized void played(short[] pcm, float volume, long at) {
         for (int k = 0; (k + 1) * PART <= pcm.length; k++) {
            double sum = 0.0;
            for (int i = k * PART; i < (k + 1) * PART; i++) {
               sum += (double)pcm[i] * pcm[i];
            }

            long s = Math.floorDiv(at + k * SLOT + SLOT / 2L, SLOT);
            int i = (int)(s & 255L);
            float loud = (float)Math.sqrt(sum / PART) / 32768.0F * volume;
            this.level[i] = this.slots[i] == s ? Math.max(this.level[i], loud) : loud;
            this.slots[i] = s;
         }
      }

      private float at(long s) {
         int i = (int)(s & 255L);
         return this.slots[i] == s ? this.level[i] : 0.0F;
      }

      /** @return bis zu dieser Lautstaerke kann das, was das Mikrofon hoert, blosses Echo sein; 0 = der andere war still */
      synchronized float expect(float mic, long at) {
         long now = Math.floorDiv(at - SLOT / 2L, SLOT) + EARLY;
         float most = 0.0F;

         for (int l = 0; l < LAGS + TAIL; l++) {
            most = Math.max(most, this.at(now - l));
         }

         if (most < 0.012F) {
            return 0.0F;
         }

         double lm = Math.log(Math.max(mic, 1.0E-4F));
         this.n = this.n * FADE + 1.0;
         this.m = this.m * FADE + lm;
         this.mm = this.mm * FADE + lm * lm;
         double varM = this.mm / this.n - this.m / this.n * (this.m / this.n);
         this.match = 0.0;

         for (int l = 0; l < LAGS; l++) {
            double lf = Math.log(Math.max(this.at(now - l), 1.0E-3F));
            this.f[l] = this.f[l] * FADE + lf;
            this.ff[l] = this.ff[l] * FADE + lf * lf;
            this.fm[l] = this.fm[l] * FADE + lf * lm;
            double varF = this.ff[l] / this.n - this.f[l] / this.n * (this.f[l] / this.n);
            double r = (this.fm[l] / this.n - this.f[l] / this.n * (this.m / this.n)) / Math.sqrt(Math.max(1.0E-9, varF * varM));
            if (r > this.match) {
               this.match = r;
               this.lag = l;
            }
         }

         if (this.n < 90.0) {
            // Noch kennt man das Zimmer nicht: lieber einmal zu vorsichtig.
            return most * 0.33F;
         }

         float smear = 0.0F;
         float decay = 1.0F;
         for (int d = -1; d < TAIL; d++) {
            smear = Math.max(smear, this.at(now - this.lag - d) * decay);
            decay = d < 0 ? 1.0F : decay * 0.62F;
         }

         if (smear > 0.02F) {
            // Das Mikrofon hoert Echo plus alles andere. Die leiseren Augenblicke verraten, wie stark das Echo allein ist.
            float ratio = 20.0F * (float)Math.log10(Math.max(mic, 1.0E-5F) / smear);
            this.back = Math.max(-46.0F, Math.min(6.0F, this.back + (ratio > this.back ? 0.2F : -0.3F)));
         }

         return this.match < 0.3 ? 0.0F : smear * (float)Math.pow(10.0, this.back / 20.0F) * 2.5F;
      }

      @Override
      public synchronized String toString() {
         return String.format(java.util.Locale.ROOT, "%d ms, %.1f dB, Muster %.2f nach %.0f", (this.lag - EARLY) * 20, this.back, this.match, this.n);
      }
   }

   String echo() {
      return this.echo.toString();
   }
}
