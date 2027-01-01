package com.vexor.phone.audio;

import com.vexor.phone.Data;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;

/** Das Mikrofon des PCs. Offen nur, solange es gebraucht wird; Windows zeigt dann selbst sein Mikrofon-Zeichen. */
public final class Mic implements AutoCloseable {
   /** Zum Ausprobieren ohne echtes Mikrofon: diese WAV-Datei (16 Bit, mono) spricht stattdessen, immer wieder von vorn. */
   private static final String TAPE = System.getProperty("vexor.phone.mic", "");
   public final int rate;
   private long device;
   private short[] tape;
   private final long begun = System.nanoTime();
   private long taken;

   private Mic(int rate, long device) {
      this.rate = rate;
      this.device = device;
   }

   /** Tut so, als waere die Datei ein Mikrofon; null, wenn sie nicht zu lesen ist. */
   private static Mic tape(int rate) {
      try {
         ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(Path.of(TAPE))).order(ByteOrder.LITTLE_ENDIAN);
         for (int at = 12; at + 8 <= b.limit(); at += 8 + b.getInt(at + 4)) {
            if (b.getInt(at) == 0x61746164) { // "data"
               short[] pcm = new short[Math.min(b.getInt(at + 4), b.limit() - at - 8) / 2];
               b.position(at + 8);
               b.asShortBuffer().get(pcm);
               Mic m = new Mic(rate, 0L);
               m.tape = pcm;
               return pcm.length == 0 ? null : m;
            }
         }
      } catch (Exception e) {
         Data.LOG.warn("[Vexor] Handy: Testmikrofon {} geht nicht: {}", TAPE, e.toString());
      }

      return null;
   }

   /** Namen aller Mikrofone; braucht einen Moment, deshalb nie auf dem Spielfaden. */
   public static List<String> names() {
      try {
         List<String> l = ALUtil.getStringList(0L, ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
         return l == null ? List.of() : List.copyOf(l);
      } catch (Throwable e) {
         return List.of();
      }
   }

   /** @return null, wenn keines da ist oder Windows den Zugriff verbietet */
   public static Mic open(int rate) {
      return open("", rate);
   }

   /** @param name aus {@link #names()}; leer oder nicht mehr angesteckt = das Mikrofon, das in Windows eingestellt ist */
   public static Mic open(String name, int rate) {
      if (!TAPE.isEmpty()) {
         return tape(rate);
      }

      long d = 0L;

      try {
         if (!name.isEmpty()) {
            d = ALC11.alcCaptureOpenDevice(name, rate, AL10.AL_FORMAT_MONO16, rate / 2);
         }

         if (d == 0L) {
            d = ALC11.alcCaptureOpenDevice((CharSequence)null, rate, AL10.AL_FORMAT_MONO16, rate / 2);
         }
      } catch (Throwable e) {
         return null;
      }

      if (d == 0L) {
         return null;
      }

      ALC11.alcCaptureStart(d);
      return new Mic(rate, d);
   }

   /** Alles, was seit dem letzten Mal dazugekommen ist, hoechstens {@code most} Werte. */
   public synchronized short[] read(int most) {
      if (this.tape != null) {
         int n = (int)Math.min(most, (System.nanoTime() - this.begun) * this.rate / 1_000_000_000L - this.taken);
         short[] out = new short[Math.max(0, n)];
         for (int i = 0; i < out.length; i++) {
            out[i] = this.tape[(int)(this.taken++ % this.tape.length)];
         }

         return out;
      }

      if (this.device == 0L) {
         return new short[0];
      }

      int n = Math.min(most, ALC10.alcGetInteger(this.device, ALC11.ALC_CAPTURE_SAMPLES));
      short[] out = new short[Math.max(0, n)];
      if (n > 0) {
         ALC11.alcCaptureSamples(this.device, out, n);
      }

      return out;
   }

   @Override
   public synchronized void close() {
      this.tape = null;
      if (this.device != 0L) {
         ALC11.alcCaptureStop(this.device);
         ALC11.alcCaptureCloseDevice(this.device);
         this.device = 0L;
      }
   }
}
