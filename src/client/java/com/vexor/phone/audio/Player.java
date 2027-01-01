package com.vexor.phone.audio;

import java.util.Arrays;

/** Spielt eine Sprachnachricht ab. Es klingt immer nur eine; beginnt die naechste, haelt die vorige an. Gehoert dem Spielfaden. */
public final class Player {
   private static final int PART = Voice.RATE / 10;
   private static Player now;
   public final Memo memo;
   private Speaker.Stream stream;
   /** Abtastwert, ab dem der laufende Strom spielt; ohne Strom die Stelle, an der es weitergeht. */
   private int at;
   private long begun;
   private boolean silent;

   public Player(Memo memo) {
      this.memo = memo;
   }

   /** Haelt an, was gerade klingt. */
   public static void silence() {
      if (now != null) {
         now.pause();
      }
   }

   public void play() {
      if (this.stream != null) {
         return;
      }

      silence();
      now = this;
      if (this.at >= this.memo.pcm.length - PART) {
         this.at = 0;
      }

      this.begun = System.nanoTime();
      this.stream = Speaker.stream(Voice.RATE, false, 0.03F);
      for (int i = this.at; i < this.memo.pcm.length; i += PART) {
         short[] part = Arrays.copyOfRange(this.memo.pcm, i, Math.min(this.memo.pcm.length, i + PART));
         if (i == this.at && i > 0) {
            // Mitten im Wort begonnen: ein paar Millisekunden einblenden, damit es nicht knackt.
            for (int k = 0; k < 80 && k < part.length; k++) {
               part[k] = (short)(part[k] * k / 80);
            }
         }

         this.stream.write(part);
      }
   }

   public void pause() {
      if (this.stream != null) {
         this.at = this.sample();
         this.close();
      }
   }

   private void close() {
      this.stream.close();
      this.stream = null;
      if (now == this) {
         now = null;
      }
   }

   /** Springt an eine Stelle, 0 bis 1; spielt weiter, wenn es gerade spielte. */
   public void seek(float part) {
      boolean on = this.stream != null;
      if (on) {
         this.close();
      }

      this.at = Math.max(0, Math.min(this.memo.pcm.length, Math.round(this.memo.pcm.length * part)));
      if (on) {
         this.play();
      }
   }

   private int sample() {
      return this.stream == null ? this.at : Math.min(this.memo.pcm.length, this.at + (int)(this.stream.position() * Voice.RATE));
   }

   /** Muss gerufen werden, solange etwas zu sehen ist: am Ende springt es an den Anfang zurueck. */
   public boolean playing() {
      if (this.stream != null && this.stream.ahead() <= 0.0F) {
         this.close();
         this.at = 0;
      } else if (this.stream != null && !Speaker.works() && System.nanoTime() - this.begun > 500_000_000L) {
         // Kein Ausgabegeraet: nicht so tun, als liefe es.
         this.pause();
         this.silent = true;
      }

      return this.stream != null;
   }

   /** Hat es eben aufgehoert, weil es kein Ausgabegeraet gibt? Sagt es nur einmal. */
   public boolean silent() {
      boolean was = this.silent;
      this.silent = false;
      return was;
   }

   public float seconds() {
      return this.sample() / (float)Voice.RATE;
   }

   /** Wie weit es ist, 0 bis 1. */
   public float part() {
      return this.memo.pcm.length == 0 ? 0.0F : this.sample() / (float)this.memo.pcm.length;
   }
}
