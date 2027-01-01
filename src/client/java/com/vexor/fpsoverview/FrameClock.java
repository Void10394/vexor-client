package com.vexor.fpsoverview;

/** Misst die Zeit zwischen zwei Bildern. Laeuft in jedem Bild, auch wenn die Oberflaeche nicht neu aufgebaut wird. */
public final class FrameClock {
   static final int SAMPLES = 180;
   static final float[] MS = new float[SAMPLES];
   private static final long MAX_GAP_NANOS = 1_000_000_000L;
   /** Naechste Schreibstelle, also der aelteste Wert. */
   static int head;
   /** Zaehlt die gezeichneten Bilder. */
   public static int frame;
   private static long last;

   private FrameClock() {
   }

   public static void tick(long now) {
      frame++;
      if (last != 0L && now - last < MAX_GAP_NANOS) {
         MS[head] = (now - last) / 1000000.0F;
         head = (head + 1) % SAMPLES;
      }

      last = now;
   }
}
