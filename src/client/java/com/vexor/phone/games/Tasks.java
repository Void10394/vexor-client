package com.vexor.phone.games;

import com.vexor.phone.gfx.Icon;
import com.vexor.phone.ui.Tx;

/**
 * Immer drei Aufgaben auf einmal. Sind alle geschafft, kommt am Ende des Laufs die naechste Stufe, und von da an zaehlt jeder
 * Punkt einmal mehr.
 *
 * Gespeichert wird je Aufgabe Stufe mal {@link #STEP} plus Fortschritt. So gewinnt beim Abgleich zweier PCs immer der Stand, der
 * weiter ist, ohne dass es dafuer eine eigene Regel braucht.
 */
final class Tasks {
   static final int COUNT = 3;
   /** Hoechster Grundwert, den die Stufen bringen. */
   static final int MOST = 30;
   private static final int JUMPS = 0;
   private static final int SLIDES = 1;
   private static final int SHARDS = 2;
   private static final int LANES = 3;
   private static final int ROOF = 4;
   private static final int CLEAN = 5;
   private static final int FAR = 6;
   private static final int POWERS = 7;
   private static final int SPRINGS = 8;
   private static final int LETTERS = 9;
   private static final int POINTS = 10;
   private static final int RICH = 11;
   private static final int KINDS = 12;
   private static final long STEP = 1_000_000L;
   /** Je Stufe drei Paare aus Art und Ziel; danach wiederholen sich die letzten sechs mit groesseren Zielen. */
   private static final int[][] LEVELS = {
      {JUMPS, 10, SHARDS, 30, FAR, 300},
      {SLIDES, 10, LANES, 30, CLEAN, 250},
      {ROOF, 40, POWERS, 2, POINTS, 1500},
      {JUMPS, 40, LETTERS, 2, RICH, 60},
      {SPRINGS, 5, SLIDES, 30, FAR, 900},
      {SHARDS, 250, CLEAN, 600, POWERS, 5},
      {ROOF, 150, LANES, 120, POINTS, 8000},
      {JUMPS, 80, LETTERS, 4, RICH, 120},
      {SPRINGS, 12, SLIDES, 60, FAR, 1500}
   };
   private final GameApp app;
   private final long[] before = new long[COUNT];
   /** Was von den Zaehlern des Laufs schon zur vorigen Stufe gehoerte. */
   private final long[] used = new long[KINDS];
   int level = 1;

   Tasks(GameApp app) {
      this.app = app;
   }

   /** Vor einem Lauf und auf der Startseite: der gespeicherte Stand. */
   void load() {
      this.level = (int)Math.max(1L, Math.min(9999L, this.app.stored("level")));
      java.util.Arrays.fill(this.used, 0L);

      for (int i = 0; i < COUNT; i++) {
         long v = this.app.stored("task" + i);
         this.before[i] = v / STEP == this.level ? v % STEP : 0L;
      }
   }

   int factor() {
      return Math.min(MOST, this.level);
   }

   private int[] row() {
      return LEVELS[this.level <= LEVELS.length ? this.level - 1 : 3 + (this.level - LEVELS.length - 1) % 6];
   }

   private int kind(int i) {
      return this.row()[i * 2];
   }

   long goal(int i) {
      long goal = this.row()[i * 2 + 1];
      if (this.level > LEVELS.length) {
         float more = 1.0F + 0.5F * (1 + (this.level - LEVELS.length - 1) / 6);
         // Was in einem einzigen Lauf zu schaffen ist, waechst nur bis zu einer Grenze.
         goal = Math.min((long)(goal * more), switch (this.kind(i)) {
            case FAR -> 5000L;
            case CLEAN -> 2500L;
            case RICH -> 400L;
            case POINTS -> 400000L;
            case LETTERS -> 12L;
            default -> 900000L;
         });
         long step = goal >= 10000L ? 1000L : goal >= 1000L ? 100L : goal >= 100L ? 10L : 1L;
         goal = goal / step * step;
      }

      return goal;
   }

   /** Zaehlt nur, was in einem Lauf zusammenkommt. */
   private static boolean single(int kind) {
      return kind == CLEAN || kind == FAR || kind == POINTS || kind == RICH;
   }

   private static long count(Run r, int kind) {
      return switch (kind) {
         case JUMPS -> r.jumps;
         case SLIDES -> r.slides;
         case SHARDS, RICH -> r.gathered;
         case LANES -> r.turns;
         case ROOF -> (long)r.roof;
         case CLEAN -> (long)r.longest;
         case FAR -> (long)r.z;
         case POWERS -> r.picked;
         case SPRINGS -> r.springs;
         case LETTERS -> r.letters;
         default -> (long)r.score;
      };
   }

   /** @param run der laufende Lauf, oder null auf der Startseite */
   long progress(Run run, int i) {
      int kind = this.kind(i);
      long now = run == null || single(kind) && this.used[kind] > 0L ? 0L : count(run, kind);
      long has = single(kind) ? Math.max(this.before[i], now) : this.before[i] + Math.max(0L, now - this.used[kind]);
      return Math.min(this.goal(i), has);
   }

   boolean done(Run run, int i) {
      return this.progress(run, i) >= this.goal(i);
   }

   /** Braucht eine offene Aufgabe Buchstaben? Dann liegen welche auf der Strecke, auch wenn das Wort von heute schon voll ist. */
   boolean letters() {
      for (int i = 0; i < COUNT; i++) {
         if (this.kind(i) == LETTERS && !this.done(null, i)) {
            return true;
         }
      }

      return false;
   }

   boolean all(Run run) {
      for (int i = 0; i < COUNT; i++) {
         if (!this.done(run, i)) {
            return false;
         }
      }

      return true;
   }

   /** Schreibt den Fortschritt fest; der Lauf darf danach weitergehen. */
   void keep(Run run) {
      for (int i = 0; i < COUNT; i++) {
         long v = this.level * STEP + this.progress(run, i);
         if (v != this.app.stored("task" + i)) {
            this.app.store("task" + i, v);
         }
      }
   }

   /** Ende eines Laufs. @return Belohnung in Splittern, wenn die Stufe geschafft ist, sonst 0 */
   int finish(Run run) {
      this.keep(run);
      if (!this.all(run)) {
         return 0;
      }

      int reward = this.reward();
      if (run != null) {
         // Wer danach weiterlaeuft, faengt fuer die neuen Aufgaben bei null an.
         for (int k = 0; k < KINDS; k++) {
            this.used[k] = count(run, k);
         }
      }

      this.level++;
      java.util.Arrays.fill(this.before, 0L);
      this.app.store("level", (long)this.level);

      for (int i = 0; i < COUNT; i++) {
         this.app.store("task" + i, this.level * STEP);
      }

      GameApp.earn(reward);
      return reward;
   }

   int reward() {
      return Math.min(1000, 100 + 50 * this.level);
   }

   /** Was es kostet, eine Aufgabe zu ueberspringen. */
   int price() {
      return Math.min(800, 150 + 50 * this.level);
   }

   void skip(int i) {
      this.before[i] = this.goal(i);
      this.keep(null);
   }

   Icon icon(int i) {
      return switch (this.kind(i)) {
         case JUMPS, SPRINGS -> Icon.UP;
         case SLIDES -> Icon.DOWN;
         case SHARDS, RICH -> Icon.CRYSTAL;
         case LANES -> Icon.MOVE;
         case ROOF -> Icon.PEAK;
         case CLEAN -> Icon.CHECK;
         case FAR -> Icon.FLAG;
         case POWERS -> Icon.BOLT;
         case LETTERS -> Icon.TEXT;
         default -> Icon.TROPHY;
      };
   }

   String text(int i) {
      String n = Tx.number(this.goal(i));
      return switch (this.kind(i)) {
         case JUMPS -> Tx.t("Jump " + n + " times", "Spring " + n + "-mal");
         case SLIDES -> Tx.t("Slide " + n + " times", "Rutsch " + n + "-mal");
         case SHARDS -> Tx.t("Collect " + n + " shards", "Sammle " + n + " Splitter");
         case LANES -> Tx.t("Change lanes " + n + " times", "Wechsle " + n + "-mal die Spur");
         case ROOF -> Tx.t("Run " + n + " m on train roofs", "Lauf " + n + " m auf Zugdächern");
         case CLEAN -> Tx.t("Run " + n + " m without a bump", "Lauf " + n + " m ohne Rempler");
         case FAR -> Tx.t("Run " + n + " m in one go", "Lauf " + n + " m am Stück");
         case POWERS -> Tx.t("Pick up " + n + " powers", "Hol dir " + n + " Kräfte");
         case SPRINGS -> Tx.t("Jump " + n + " times with springs", "Spring " + n + "-mal mit Federn");
         case LETTERS -> Tx.t("Find " + n + " letters", "Finde " + n + " Buchstaben");
         case POINTS -> Tx.t("Score " + n + " in one run", n + " Punkte in einem Lauf");
         default -> Tx.t("Get " + n + " shards in one run", n + " Splitter in einem Lauf");
      };
   }
}
