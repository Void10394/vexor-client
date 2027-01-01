package com.vexor.phone.maps;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Tx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Die laufende Wegfuehrung: Ziel, Weg und ob man noch auf ihm ist. Bewegt den Spieler nie, sie zeigt nur. */
public final class Route {
   public enum State {
      /** Kein Ziel. */
      NONE,
      /** Der erste Weg wird gesucht. */
      SEARCHING,
      /** Der Weg liegt auf dem Boden. */
      GUIDING,
      /** Man ist tief unter der Erde. */
      BURIED,
      /** Zu Fuss geht es von hier nicht weiter. */
      STUCK,
      /** Das Ziel liegt in einer anderen Welt oder Dimension. */
      ELSEWHERE
   }

   private static final double ARRIVED = 3.0;
   /** So viel Rechenzeit bekommt die Suche je Takt. */
   private static final long SLICE = 2_500_000L;
   private static Spot target;
   private static State state = State.NONE;
   private static Search search;
   private static Way way;
   private static int at;
   private static long planned;

   private Route() {
   }

   public static Spot target() {
      return target;
   }

   public static State state() {
      return state;
   }

   /** Der Weg oder null. */
   public static Way way() {
      return state == State.GUIDING ? way : null;
   }

   /** Der Punkt des Weges, bei dem der Spieler gerade ist. */
   public static int at() {
      return at;
   }

   public static void start(Spot spot) {
      target = spot;
      way = null;
      search = null;
      planned = 0L;
      state = State.SEARCHING;
   }

   public static void stop() {
      target = null;
      way = null;
      search = null;
      state = State.NONE;
   }

   /** Meter bis zum Ziel: auf dem Weg entlang, danach Luftlinie. */
   public static double left(LocalPlayer p) {
      double straight = Math.hypot(target.x + 0.5 - p.getX(), target.z + 0.5 - p.getZ());
      Way w = way();
      if (w == null) {
         return straight;
      }

      int last = w.count - 1;
      return Math.max(straight, (last - at) * Way.STEP + Math.hypot(target.x + 0.5 - w.x[last], target.z + 0.5 - w.z[last]));
   }

   /** Wohin es als Naechstes geht, in Grad gegenueber der Blickrichtung; 0 = geradeaus, 90 = rechts. */
   public static float turn(LocalPlayer p, float yaw) {
      double gx = target.x + 0.5;
      double gz = target.z + 0.5;
      Way w = way();
      if (w != null) {
         int i = Math.min(w.count - 1, at + 20);
         if (w.away(i, p.getX(), p.getZ()) > 1.0) {
            gx = w.x[i];
            gz = w.z[i];
         }
      }

      double want = Math.toDegrees(Math.atan2(gz - p.getZ(), gx - p.getX())) - 90.0;
      double d = (want - yaw) % 360.0;
      return (float)(d > 180.0 ? d - 360.0 : d < -180.0 ? d + 360.0 : d);
   }

   /** Zwanzigmal je Sekunde. */
   public static void tick(Minecraft mc) {
      if (target == null) {
         return;
      }

      LocalPlayer p = mc.player;
      if (p == null || mc.level == null) {
         way = null;
         search = null;
         return;
      }

      if (!target.here()) {
         way = null;
         search = null;
         state = State.ELSEWHERE;
         return;
      }

      double px = p.getX();
      double pz = p.getZ();
      if (Math.hypot(target.x + 0.5 - px, target.z + 0.5 - pz) <= ARRIVED) {
         arrived();
         return;
      }

      if (search != null && search.level != mc.level) {
         search = null;
         way = null;
      }

      double off = 0.0;
      if (way != null) {
         at = way.nearest(px, pz, at - 24, at + 80);
         off = way.away(at, px, pz);
         if (off > 4.0) {
            at = way.nearest(px, pz, 0, way.count);
            off = way.away(at, px, pz);
         }
      }

      long now = System.currentTimeMillis();
      if (search != null) {
         search.work(SLICE);
         if (search.done()) {
            take(px, pz);
            planned = now;
         }

         return;
      }

      if (way == null) {
         if (now - planned > 1500L) {
            plan(mc, p);
         }

         return;
      }


      double rest = (way.count - at) * Way.STEP;
      long age = now - planned;
      boolean lost = off > 5.0 && age > 700L;
      boolean further = !way.whole && rest < 72.0 && age > 1500L;
      // Alle sechs Sekunden frisch: Bloecke koennen sich geaendert haben.
      if (lost || further || age > 6000L) {
         plan(mc, p);
      }
   }

   private static void plan(Minecraft mc, LocalPlayer p) {
      search = new Search(mc.level, p.getX(), p.getY(), p.getZ(), target.x, target.z);
      if (way == null && state != State.BURIED && state != State.STUCK) {
         state = State.SEARCHING;
      }
   }

   private static void take(double px, double pz) {
      double[][] cells = search.path();
      if (cells != null && cells.length > 1) {
         way = new Way(cells, search.ground(), search.whole());
         at = way.nearest(px, pz, 0, way.count);
         state = State.GUIDING;
      } else {
         way = null;
         state = search.buried ? State.BURIED : State.STUCK;
      }

      search = null;
   }

   private static void arrived() {
      String name = target.title();
      stop();
      Sounds.play(Sounds.RECORD_BEST);
      Phone.os.notify(new Note("maps", "maps-arrived", Tx.t("You have arrived", "Du bist da"), name, null, null));
   }
}
