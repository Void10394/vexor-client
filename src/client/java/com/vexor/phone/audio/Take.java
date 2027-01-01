package com.vexor.phone.audio;

import com.vexor.phone.Data;
import java.util.Arrays;

/**
 * Eine laufende Aufnahme vom Mikrofon. Sie hat einen eigenen Faden, wirft alles weg, was vor dem Start zu hoeren war, und hoert
 * nach einer Minute von selbst auf. Danach ist das Mikrofon sofort wieder zu.
 */
public final class Take {
   private static final int MOST = Memo.MOST * Voice.RATE;
   /** Ein Balken der Anzeige steht fuer 60 Millisekunden. */
   private static final int BAR = Voice.FRAME;
   private final String mic;
   private final long from;
   private final short[] raw = new short[MOST];
   private final float[] bars = new float[MOST / BAR];
   private volatile int length;
   private volatile float level;
   private volatile boolean stop;
   private volatile boolean cancelled;
   private volatile boolean none;
   private volatile boolean done;
   private volatile Memo memo;

   private Take(String mic, long from) {
      this.mic = mic;
      this.from = from;
   }

   /** Oeffnet das Mikrofon sofort und behaelt den Ton erst nach {@code after} Sekunden. */
   public static Take start(String mic, float after) {
      Take t = new Take(mic, System.nanoTime() + (long)(after * 1.0E9));
      Thread run = new Thread(t::run, "Vexor-Phone-Aufnahme");
      run.setDaemon(true);
      run.start();
      return t;
   }

   private void run() {
      try (Mic m = Mic.open(this.mic, Voice.RATE)) {
         this.none = m == null;
         while (m != null && !this.stop && this.length < MOST) {
            this.add(m.read(MOST - this.length));
            Thread.sleep(10L);
         }
      } catch (InterruptedException e) {
         this.cancelled = true;
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Handy: Aufnahme gestoert", e);
      }

      this.level = 0.0F;
      if (!this.none && !this.cancelled) {
         this.memo = Memo.clean(Arrays.copyOf(this.raw, this.length));
      }

      this.done = true;
   }

   private void add(short[] in) {
      if (in.length == 0 || System.nanoTime() < this.from) {
         return;
      }

      int at = this.length;
      System.arraycopy(in, 0, this.raw, at, in.length);
      this.level = Math.max(this.level * 0.8F, Math.min(1.0F, Voice.loudness(in) * 5.0F));
      for (int b = at / BAR; b <= (at + in.length - 1) / BAR; b++) {
         int end = Math.min(at + in.length, (b + 1) * BAR);
         this.bars[b] = Math.min(1.0F, Voice.loudness(Arrays.copyOfRange(this.raw, b * BAR, end)) * 5.0F);
      }

      this.length = at + in.length;
   }

   public void stop() {
      this.stop = true;
   }

   public void cancel() {
      this.cancelled = true;
      this.stop = true;
   }

   /** Es gibt kein Mikrofon, oder Windows gibt es nicht frei. */
   public boolean none() {
      return this.none;
   }

   /** Mikrofon zu und Nachricht fertig. */
   public boolean done() {
      return this.done;
   }

   /** Nach {@link #done}: die Nachricht oder null, wenn niemand zu hoeren war. */
   public Memo memo() {
      return this.memo;
   }

   public float seconds() {
      return this.length / (float)Voice.RATE;
   }

   public float level() {
      return this.level;
   }

   /** Zahl der angefangenen Balken. */
   public int bars() {
      return (this.length + BAR - 1) / BAR;
   }

   public float bar(int i) {
      return i < 0 || i >= this.bars.length ? 0.0F : this.bars[i];
   }
}
