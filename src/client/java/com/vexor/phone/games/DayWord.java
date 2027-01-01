package com.vexor.phone.games;

import java.time.LocalDate;

/**
 * Das Wort des Tages. Seine Buchstaben liegen der Reihe nach auf der Strecke; wer es an mehreren Tagen hintereinander schafft,
 * bekommt jeden Tag mehr. Die Woerter gibt es auf Englisch und auf Deutsch gleich geschrieben.
 */
final class DayWord {
   private static final String[] WORDS = {
      "VEXOR", "PLANET", "ORBIT", "METEOR", "AURORA", "SATURN", "TURBO", "TITAN", "PIXEL", "LASER",
      "RADAR", "TUNNEL", "SIGNAL", "EXPRESS", "PORTAL", "QUASAR", "PULSAR", "MAGNET", "ASTRO", "ROTOR"
   };
   /** Buchstaben von A bis Z aus fuenf mal sieben Feldern, eine Zahl je Zeile. */
   private static final int[][] SHAPES = {
      {14, 17, 17, 31, 17, 17, 17}, {30, 17, 17, 30, 17, 17, 30}, {14, 17, 16, 16, 16, 17, 14}, {30, 17, 17, 17, 17, 17, 30},
      {31, 16, 16, 30, 16, 16, 31}, {31, 16, 16, 30, 16, 16, 16}, {14, 17, 16, 23, 17, 17, 14}, {17, 17, 17, 31, 17, 17, 17},
      {14, 4, 4, 4, 4, 4, 14}, {7, 2, 2, 2, 2, 18, 12}, {17, 18, 20, 24, 20, 18, 17}, {16, 16, 16, 16, 16, 16, 31},
      {17, 27, 21, 21, 17, 17, 17}, {17, 25, 21, 19, 17, 17, 17}, {14, 17, 17, 17, 17, 17, 14}, {30, 17, 17, 30, 16, 16, 16},
      {14, 17, 17, 17, 21, 18, 13}, {30, 17, 17, 30, 20, 18, 17}, {15, 16, 16, 14, 1, 1, 30}, {31, 4, 4, 4, 4, 4, 4},
      {17, 17, 17, 17, 17, 17, 14}, {17, 17, 17, 17, 17, 10, 4}, {17, 17, 17, 21, 21, 27, 17}, {17, 17, 10, 4, 10, 17, 17},
      {17, 17, 10, 4, 4, 4, 4}, {31, 1, 2, 4, 8, 16, 31}
   };
   private static final String[][] ROWS = new String[26][];
   private final GameApp app;
   private long day;
   String word = "";
   int got;

   DayWord(GameApp app) {
      this.app = app;
   }

   void load() {
      this.day = LocalDate.now().toEpochDay();
      this.word = WORDS[(int)Math.floorMod(this.day * 7L + 3L, (long)WORDS.length)];
      long v = this.app.stored("word");
      this.got = v / 100L == this.day ? (int)Math.min(this.word.length(), v % 100L) : 0;
   }

   boolean stale() {
      return LocalDate.now().toEpochDay() != this.day;
   }

   String missing() {
      return this.word.substring(this.got);
   }

   boolean done() {
      return !this.word.isEmpty() && this.got >= this.word.length();
   }

   /** An so vielen Tagen hintereinander geschafft; gestern zaehlt noch, dann bleibt heute Zeit. */
   int row() {
      long v = this.app.stored("row");
      return v / 1000L >= this.day - 1L ? (int)(v % 1000L) : 0;
   }

   int reward() {
      return Math.min(500, 100 * Math.max(1, this.done() ? this.row() : this.row() + 1));
   }

   /** Ein Buchstabe mehr. @return Belohnung in Splittern, wenn das Wort damit voll ist, sonst 0 */
   int found() {
      if (this.done()) {
         return 0;
      }

      int reward = this.reward();
      int row = this.row();
      this.got++;
      this.app.store("word", this.day * 100L + this.got);
      if (!this.done()) {
         return 0;
      }

      this.app.store("row", this.day * 1000L + Math.min(999, row + 1));
      GameApp.earn(reward);
      return reward;
   }

   /** Zeilen aus '#' und '.', fuer {@link Stage#voxels}. */
   static String[] shape(char letter) {
      int at = letter - 'A';
      if (at < 0 || at >= SHAPES.length) {
         at = 0;
      }

      if (ROWS[at] == null) {
         String[] rows = new String[7];

         for (int j = 0; j < 7; j++) {
            StringBuilder b = new StringBuilder(5);

            for (int i = 4; i >= 0; i--) {
               b.append((SHAPES[at][j] >> i & 1) != 0 ? '#' : '.');
            }

            rows[j] = b.toString();
         }

         ROWS[at] = rows;
      }

      return ROWS[at];
   }
}
