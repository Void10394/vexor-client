package com.vexor.compat;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.vexor.fpsoverview.FrameClock;

/**
 * Umrisse (ESP, Glow ESP) ohne doppelte Rechnung.
 *
 * Das Spiel berechnet jede Figur mit Umriss zweimal komplett: einmal fuer das Bild, einmal fuer den Umriss, obwohl beide
 * dieselben Punkte haben. Hier merkt sich die erste Berechnung, wo ihre Eckpunkte im Zwischenspeicher liegen, und der Umriss
 * kopiert sie von dort. Beide Auftraege teilen sich im Spiel dasselbe Lage-Objekt (PoseStack.Pose), daran haengt der Verweis.
 * Findet sich keiner, zum Beispiel weil ein anderer Mod die Figur anders zeichnet, laeuft alles wie im Original.
 */
public final class OutlineCopies {
   /** Nur zum Testen: beides berechnen und vergleichen statt kopieren. */
   public static final boolean CHECK = Boolean.getBoolean("vexor.outlinecheck");
   public static int copied;
   public static int computed;
   public static int wrong;
   private static int lastOutline = Integer.MIN_VALUE;

   private OutlineCopies() {
   }

   /** Ein Umriss wird gebraucht; ab dem naechsten Bild merken sich die Figuren ihre Eckpunkte. */
   public static void outlineSeen() {
      lastOutline = FrameClock.frame;
   }

   /** Lohnt es sich gerade, Eckpunkte zu merken? Ohne Umrisse kostet das Ganze damit nur diesen Vergleich. */
   public static boolean active() {
      return FrameClock.frame - lastOutline <= 2;
   }

   /** Nur zum Testen: der Umriss wurde normal berechnet, waere die Kopie gleich gewesen? */
   public static void compare(Range range, Buffer buffer, int count, String what) {
      if (range != null && buffer.vexor$same(range, count)) {
         copied++;
      } else if (++wrong <= 20) {
         System.out.println("[Umriss-Test] anders: " + what + ", gemerkt " + (range == null ? "nichts" : range.count()) + ", berechnet " + count);
      }
   }

   /** Von MixinPoseOutline an jede Lage gehaengt. */
   public interface Source {
      Range vexor$range();

      void vexor$range(Range range);
   }

   /** Von MixinBufferBuilderOutline an jeden BufferBuilder gehaengt. */
   public interface Buffer {
      int ENTITY_BYTES = 36;

      int vexor$count();

      /** Die letzten Eckpunkte; null, wenn das Format nicht passt oder der Puffer schon abgeschlossen ist. */
      Range vexor$last(int count, Object shape, Object state);

      /** Schreibt die Eckpunkte in einer Farbe als Umriss; false, wenn es nicht geht. */
      boolean vexor$copy(Range from, int argb);

      /**
       * Haengt Eckpunkte im Format ENTITY an und liefert die Adresse, an die sie geschrieben werden muessen, je
       * {@link #ENTITY_BYTES} Byte: Position (0), Farbe ABGR (12), Textur (16), Overlay (24), Licht (28), Normale (32).
       * 0, wenn es nicht geht; dann bleibt addVertex.
       */
      long vexor$entity(int count);

      /** Nur zum Testen: stimmen die letzten Eckpunkte in Position und Textur mit den gemerkten ueberein? */
      boolean vexor$same(Range from, int count);
   }

   /** Wo die Eckpunkte liegen: Abstand vom Anfang, denn der Speicher kann beim Wachsen umziehen. */
   public record Range(ByteBufferBuilder bytes, int generation, long start, int count, int stride, Object shape, Object state) {
   }
}