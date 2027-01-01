package com.vexor.phone.audio;

import java.util.Arrays;

/**
 * Eine fertige Sprachnachricht: hoechstens eine Minute lang, sauber geschnitten und immer etwa gleich laut, egal wie leise das
 * Mikrofon war. Verschickt wird sie auf ein Viertel gepackt; der Aufbau steht auch im Server (mail.js).
 */
public final class Memo {
   /** Laenger als so viele Sekunden wird keine Nachricht. */
   public static final int MOST = 60;
   public static final int BARS = 56;
   private static final byte[] MARK = {'V', 'X', 'V', '1'};
   private static final int LEAST_PACKETS = 9;
   private static final int MOST_PACKETS = MOST * Voice.RATE / Voice.FRAME;
   /** Schritt, in dem nach Sprache gesucht wird: 20 Millisekunden. */
   private static final int PART = Voice.RATE / 50;
   private static final float WANTED = 0.14F;
   /** Leiser ist es keine Stimme, auch nicht vor einem fast stummen Mikrofon. */
   private static final float LEAST = 0.0012F;
   final short[] pcm;
   /** So laut ist es in jedem der {@link #BARS} Abschnitte, 0 bis 1; daraus werden die Balken auf dem Bildschirm. */
   public final float[] shape;

   private Memo(short[] pcm) {
      this.pcm = pcm;
      this.shape = shape(pcm);
   }

   public float seconds() {
      return this.pcm.length / (float)Voice.RATE;
   }

   private static float[] shape(short[] pcm) {
      float[] out = new float[BARS];
      float most = 0.02F;
      for (int i = 0; i < BARS; i++) {
         int from = (int)((long)pcm.length * i / BARS);
         int to = (int)((long)pcm.length * (i + 1) / BARS);
         out[i] = Voice.loudness(Arrays.copyOfRange(pcm, from, to));
         most = Math.max(most, out[i]);
      }

      for (int i = 0; i < BARS; i++) {
         out[i] = (float)Math.sqrt(out[i] / most);
      }

      return out;
   }

   // ------------------------------------------------------------ Verschicken

   /** VXV1, danach Pakete zu 60 Millisekunden. */
   public byte[] pack() {
      int n = this.pcm.length / Voice.FRAME;
      byte[] out = new byte[MARK.length + n * Voice.PACKED];
      System.arraycopy(MARK, 0, out, 0, MARK.length);
      Voice v = new Voice();
      for (int i = 0; i < n; i++) {
         byte[] p = v.pack(Arrays.copyOfRange(this.pcm, i * Voice.FRAME, (i + 1) * Voice.FRAME));
         System.arraycopy(p, 0, out, MARK.length + i * Voice.PACKED, p.length);
      }

      return out;
   }

   /** @return null, wenn das keine Sprachnachricht ist */
   public static Memo open(byte[] data) {
      int n = (data.length - MARK.length) / Voice.PACKED;
      if (n < LEAST_PACKETS || n > MOST_PACKETS || data.length != MARK.length + n * Voice.PACKED || !Arrays.equals(MARK, Arrays.copyOf(data, MARK.length))) {
         return null;
      }

      short[] pcm = new short[n * Voice.FRAME];
      for (int i = 0; i < n; i++) {
         System.arraycopy(Voice.unpack(data, MARK.length + i * Voice.PACKED, Voice.PACKED), 0, pcm, i * Voice.FRAME, Voice.FRAME);
      }

      return new Memo(pcm);
   }

   // ------------------------------------------------------------ Aus dem Mikrofon

   /** Macht aus dem rohen Ton eine Nachricht. @return null, wenn darin niemand zu hoeren ist */
   public static Memo clean(short[] raw) {
      int parts = Math.min(raw.length, MOST * Voice.RATE) / PART;
      float[] sound = new float[parts * PART];
      float[] loud = new float[parts];
      Voice.HighPass low = new Voice.HighPass();
      for (int p = 0; p < parts; p++) {
         double sum = 0.0;
         for (int i = p * PART; i < (p + 1) * PART; i++) {
            sound[i] = low.next(raw[i] / 32768.0F);
            sum += sound[i] * sound[i];
         }

         loud[p] = (float)Math.sqrt(sum / PART);
      }

      if (parts == 0) {
         return null;
      }

      // Wer spricht, macht staendig kleine Pausen: daran erkennt man das Rauschen des Zimmers.
      float[] sorted = loud.clone();
      Arrays.sort(sorted);
      float floor = sorted[parts / 10];
      float peak = sorted[(parts - 1) * 19 / 20];
      if (peak < LEAST || peak < floor * 2.5F) {
         return null;
      }

      float limit = Math.max(LEAST, Math.min(floor * 3.2F, (float)Math.sqrt(floor * peak)));
      int first = -1;
      int last = -1;
      int spoken = 0;
      for (int p = 0; p < parts; p++) {
         if (loud[p] > limit) {
            first = first < 0 ? p : first;
            last = p;
            sorted[spoken++] = loud[p];
         }
      }

      if (spoken < 8) {
         return null;
      }

      Arrays.sort(sorted, 0, spoken);
      // Leise Mikrofone werden kraeftig verstaerkt, aber nur so weit, dass ihr Rauschen nicht stoert.
      float gain = Math.min(WANTED / sorted[spoken * 4 / 5], Math.min(30.0F, 0.02F / Math.max(1.0E-5F, floor)));
      int from = Math.max(0, first - 10) * PART;
      int to = Math.min(parts, last + 16) * PART;
      return new Memo(finish(sound, quieter(loud, limit), gain, from, to));
   }

   /** Je Schritt ein Faktor: in Pausen wird das Rauschen leiser, mit weichen Uebergaengen. */
   private static float[] quieter(float[] loud, float limit) {
      int near = 8;
      float[] open = new float[loud.length];
      for (int p = 0; p < loud.length; p++) {
         if (loud[p] > limit) {
            Arrays.fill(open, Math.max(0, p - near), Math.min(loud.length, p + near + 1), 1.0F);
         }
      }

      float[] out = new float[loud.length];
      for (int p = 0; p < loud.length; p++) {
         float sum = 0.0F;
         for (int d = -3; d <= 3; d++) {
            sum += open[Math.max(0, Math.min(loud.length - 1, p + d))];
         }

         out[p] = 0.3F + 0.7F * sum / 7.0F;
      }

      return out;
   }

   private static short[] finish(float[] sound, float[] quiet, float gain, int from, int to) {
      int packets = Math.max(LEAST_PACKETS, Math.min(MOST_PACKETS, (to - from + Voice.FRAME - 1) / Voice.FRAME));
      short[] out = new short[packets * Voice.FRAME];
      int n = Math.min(out.length, to - from);
      int fade = Voice.RATE / 100;
      for (int i = 0; i < n; i++) {
         int at = from + i;
         int p = at / PART;
         float t = (at % PART) / (float)PART;
         float q = quiet[p] + (quiet[Math.min(quiet.length - 1, p + 1)] - quiet[p]) * t;
         float edge = Math.min(1.0F, Math.min(i, n - 1 - i) / (float)fade);
         out[i] = Voice.soft(sound[at] * gain * q * edge);
      }

      return out;
   }
}
