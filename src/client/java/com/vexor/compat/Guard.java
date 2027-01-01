package com.vexor.compat;

import java.util.concurrent.ConcurrentHashMap;

/** Zaehlt abgefangene Fehler. Mit config\fpsextra-debug.txt erscheint jeder neue Fehler samt Stapel im Log. */
public final class Guard {
   private static final ConcurrentHashMap<String, Integer> SEEN = new ConcurrentHashMap<>();

   private Guard() {
   }

   public static void report(Throwable error, String where) {
      String key = where + "|" + error.getClass().getName() + "|" + error.getMessage();
      int count = SEEN.merge(key, 1, Integer::sum);
      if (Q.DEBUG) {
         if (count == 1) {
            Q.p("[Vexor 26.3] Fehler in " + where + " (wird uebersprungen, Spiel laeuft weiter):");
            error.printStackTrace();
         } else if (count == 100 || count == 1000 || count == 10000) {
            Q.p("[Vexor 26.3] Fehler in " + where + " tritt weiter auf (" + count + "x): " + error);
         }
      }
   }
}
