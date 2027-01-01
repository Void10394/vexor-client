package com.vexor.phone.games;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Schachregeln und ein Gegner, ohne Bild und ohne Minecraft. Felder 0..63, 0 = a8, 63 = h1. Figuren 1 Bauer, 2 Springer, 3 Laeufer,
 * 4 Turm, 5 Dame, 6 Koenig; Schwarz ist negativ. Ein Zug ist von | nach << 6 | Umwandlung << 12.
 */
final class Chess {
   static final int PAWN = 1;
   static final int KNIGHT = 2;
   static final int BISHOP = 3;
   static final int ROOK = 4;
   static final int QUEEN = 5;
   static final int KING = 6;
   private static final long[][] KEYS = new long[13][64];
   private static final long[] EXTRA = new long[16 + 8 + 1];

   static {
      Random r = new Random(20261231L);
      for (long[] k : KEYS) {
         for (int i = 0; i < 64; i++) {
            k[i] = r.nextLong();
         }
      }

      for (int i = 0; i < EXTRA.length; i++) {
         EXTRA[i] = r.nextLong();
      }
   }

   private record Undo(int move, int taken, int castle, int ep, int half, long key) {
   }

   final int[] at = new int[64];
   boolean white = true;
   /** 1 K, 2 Q, 4 k, 8 q */
   int castle = 15;
   int ep = -1;
   int half;
   long key;
   private final int[] king = {60, 4};
   private final ArrayList<Undo> past = new ArrayList<>();

   Chess() {
      int[] back = {ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK};
      for (int i = 0; i < 8; i++) {
         this.at[i] = -back[i];
         this.at[8 + i] = -PAWN;
         this.at[48 + i] = PAWN;
         this.at[56 + i] = back[i];
      }

      this.rehash();
   }

   /** Stellung aus FEN. */
   Chess(String fen) {
      String[] f = fen.trim().split("\\s+");
      int s = 0;
      for (char c : f[0].toCharArray()) {
         if (c == '/') {
            continue;
         }

         if (Character.isDigit(c)) {
            s += c - '0';
         } else {
            int p = "pnbrqk".indexOf(Character.toLowerCase(c)) + 1;
            this.at[s] = Character.isUpperCase(c) ? p : -p;
            if (p == KING) {
               this.king[Character.isUpperCase(c) ? 0 : 1] = s;
            }

            s++;
         }
      }

      this.white = f.length < 2 || f[1].equals("w");
      String rights = f.length < 3 ? "-" : f[2];
      this.castle = (rights.contains("K") ? 1 : 0) | (rights.contains("Q") ? 2 : 0) | (rights.contains("k") ? 4 : 0) | (rights.contains("q") ? 8 : 0);
      this.ep = f.length < 4 || f[3].equals("-") ? -1 : square(f[3], 0);
      this.half = f.length < 5 ? 0 : Integer.parseInt(f[4]);
      this.rehash();
   }

   Chess(Chess o) {
      System.arraycopy(o.at, 0, this.at, 0, 64);
      this.white = o.white;
      this.castle = o.castle;
      this.ep = o.ep;
      this.half = o.half;
      this.key = o.key;
      this.king[0] = o.king[0];
      this.king[1] = o.king[1];
      this.past.addAll(o.past);
   }

   private void rehash() {
      this.key = 0L;
      for (int i = 0; i < 64; i++) {
         if (this.at[i] != 0) {
            this.key ^= KEYS[this.at[i] + 6][i];
         }
      }

      this.key ^= this.extra();
   }

   private long extra() {
      return EXTRA[this.castle] ^ (this.ep >= 0 ? EXTRA[16 + this.ep % 8] : 0L) ^ (this.white ? 0L : EXTRA[24]);
   }

   // ------------------------------------------------------------ Schreibweise

   static int square(String s, int i) {
      return s.charAt(i) - 'a' + (8 - (s.charAt(i + 1) - '0')) * 8;
   }

   static String name(int square) {
      return "" + (char)('a' + square % 8) + (8 - square / 8);
   }

   static String uci(int move) {
      int promo = move >> 12;
      return name(move & 63) + name(move >> 6 & 63) + (promo == 0 ? "" : "" + " pnbrqk".charAt(promo));
   }

   /** Zug in Kurzschrift wie e2e4 oder e7e8q; 0, wenn er hier nicht erlaubt ist. */
   int parse(String s) {
      if (s.length() < 4) {
         return 0;
      }

      int from = square(s, 0);
      int to = square(s, 2);
      if (from < 0 || from > 63 || to < 0 || to > 63) {
         return 0;
      }

      // Manche schreiben die Rochade als Koenig schlaegt eigenen Turm.
      if (Math.abs(this.at[from]) == KING && this.at[to] == (this.at[from] > 0 ? ROOK : -ROOK)) {
         to = from + (to > from ? 2 : -2);
      }

      int promo = s.length() > 4 ? " pnbrqk".indexOf(s.charAt(4)) : 0;
      int m = from | to << 6 | promo << 12;
      return this.legal().contains(m) ? m : 0;
   }

   /** Uebliche Schreibweise zum Lesen, vor dem Ziehen aufrufen. */
   String said(int move) {
      int from = move & 63;
      int to = move >> 6 & 63;
      int p = Math.abs(this.at[from]);
      boolean takes = this.at[to] != 0 || p == PAWN && to == this.ep;
      String s;
      if (p == KING && Math.abs(from - to) == 2) {
         s = to > from ? "O-O" : "O-O-O";
      } else if (p == PAWN) {
         s = (takes ? (char)('a' + from % 8) + "x" : "") + name(to) + (move >> 12 == 0 ? "" : "=" + " PNBRQK".charAt(move >> 12));
      } else {
         String which = "";
         for (int m : this.legal()) {
            int f = m & 63;
            if (f != from && (m >> 6 & 63) == to && this.at[f] == this.at[from]) {
               which = f % 8 != from % 8 ? "" + (char)('a' + from % 8) : "" + (8 - from / 8);
            }
         }

         s = " PNBRQK".charAt(p) + which + (takes ? "x" : "") + name(to);
      }

      this.make(move);
      boolean check = this.check();
      if (check) {
         s += this.legal().isEmpty() ? "#" : "+";
      }

      this.unmake();
      return s;
   }

   // ------------------------------------------------------------ Ziehen

   private void set(int s, int p) {
      if (this.at[s] != 0) {
         this.key ^= KEYS[this.at[s] + 6][s];
      }

      this.at[s] = p;
      if (p != 0) {
         this.key ^= KEYS[p + 6][s];
      }
   }

   void make(int move) {
      int from = move & 63;
      int to = move >> 6 & 63;
      int promo = move >> 12;
      int p = this.at[from];
      int side = p > 0 ? 1 : -1;
      int taken = this.at[to];
      this.past.add(new Undo(move, taken, this.castle, this.ep, this.half, this.key));
      this.key ^= this.extra();
      this.half = Math.abs(p) == PAWN || taken != 0 ? 0 : this.half + 1;
      this.set(from, 0);
      this.set(to, promo == 0 ? p : promo * side);
      if (Math.abs(p) == PAWN && to == this.ep) {
         this.set(to + 8 * side, 0);
      }

      this.ep = Math.abs(p) == PAWN && Math.abs(from - to) == 16 ? (from + to) / 2 : -1;
      if (Math.abs(p) == KING) {
         this.king[p > 0 ? 0 : 1] = to;
         if (to - from == 2) {
            this.set(to + 1, 0);
            this.set(to - 1, ROOK * side);
         } else if (from - to == 2) {
            this.set(to - 2, 0);
            this.set(to + 1, ROOK * side);
         }
      }

      this.castle &= rights(from) & rights(to);
      this.white = !this.white;
      this.key ^= this.extra();
   }

   private static int rights(int s) {
      return switch (s) {
         case 63 -> ~1;
         case 56 -> ~2;
         case 60 -> ~3;
         case 7 -> ~4;
         case 0 -> ~8;
         case 4 -> ~12;
         default -> ~0;
      };
   }

   void unmake() {
      Undo u = this.past.remove(this.past.size() - 1);
      int from = u.move & 63;
      int to = u.move >> 6 & 63;
      int p = this.at[to];
      int side = p > 0 ? 1 : -1;
      if (u.move >> 12 != 0) {
         p = PAWN * side;
      }

      this.at[from] = p;
      this.at[to] = u.taken;
      if (Math.abs(p) == PAWN && to == u.ep) {
         this.at[to + 8 * side] = -PAWN * side;
      }

      if (Math.abs(p) == KING) {
         this.king[p > 0 ? 0 : 1] = from;
         if (to - from == 2) {
            this.at[to + 1] = ROOK * side;
            this.at[to - 1] = 0;
         } else if (from - to == 2) {
            this.at[to - 2] = ROOK * side;
            this.at[to + 1] = 0;
         }
      }

      this.castle = u.castle;
      this.ep = u.ep;
      this.half = u.half;
      this.key = u.key;
      this.white = !this.white;
   }

   int played() {
      return this.past.size();
   }

   private void pass() {
      this.past.add(new Undo(0, 0, this.castle, this.ep, this.half, this.key));
      this.key ^= this.extra();
      this.ep = -1;
      this.white = !this.white;
      this.key ^= this.extra();
   }

   private void unpass() {
      Undo u = this.past.remove(this.past.size() - 1);
      this.ep = u.ep;
      this.key = u.key;
      this.white = !this.white;
   }

   // ------------------------------------------------------------ Zuege

   private static final int[][] JUMPS = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
   private static final int[][] WAYS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

   boolean attacked(int s, boolean byWhite) {
      int side = byWhite ? 1 : -1;
      int x = s % 8;
      int y = s / 8;
      int py = y + side;
      if (py >= 0 && py < 8 && (x > 0 && this.at[py * 8 + x - 1] == PAWN * side || x < 7 && this.at[py * 8 + x + 1] == PAWN * side)) {
         return true;
      }

      for (int[] j : JUMPS) {
         int a = x + j[0];
         int b = y + j[1];
         if (a >= 0 && a < 8 && b >= 0 && b < 8 && this.at[b * 8 + a] == KNIGHT * side) {
            return true;
         }
      }

      for (int w = 0; w < 8; w++) {
         int a = x + WAYS[w][0];
         int b = y + WAYS[w][1];
         for (int n = 1; a >= 0 && a < 8 && b >= 0 && b < 8; n++) {
            int p = this.at[b * 8 + a] * side;
            if (p != 0) {
               if (p == QUEEN || p == (w < 4 ? ROOK : BISHOP) || p == KING && n == 1) {
                  return true;
               }

               break;
            }

            a += WAYS[w][0];
            b += WAYS[w][1];
         }
      }

      return false;
   }

   boolean check() {
      return this.attacked(this.king[this.white ? 0 : 1], !this.white);
   }

   int king(boolean white) {
      return this.king[white ? 0 : 1];
   }

   /** Schreibt alle Zuege nach out, ohne zu pruefen, ob der eigene Koenig danach im Schach steht. */
   private int moves(int[] out, boolean loud) {
      int n = 0;
      int side = this.white ? 1 : -1;
      for (int s = 0; s < 64; s++) {
         int p = this.at[s] * side;
         if (p <= 0) {
            continue;
         }

         int x = s % 8;
         int y = s / 8;
         if (p == PAWN) {
            int to = s - 8 * side;
            boolean last = to < 8 || to >= 56;
            if (this.at[to] == 0 && (!loud || last)) {
               n = pawn(out, n, s, to, last);
               if (!loud && (this.white ? y == 6 : y == 1) && this.at[to - 8 * side] == 0) {
                  out[n++] = s | to - 8 * side << 6;
               }
            }

            for (int d = -1; d <= 1; d += 2) {
               if (x + d >= 0 && x + d < 8 && (this.at[to + d] * side < 0 || to + d == this.ep)) {
                  n = pawn(out, n, s, to + d, last);
               }
            }
         } else if (p == KNIGHT) {
            for (int[] j : JUMPS) {
               int a = x + j[0];
               int b = y + j[1];
               if (a >= 0 && a < 8 && b >= 0 && b < 8) {
                  int t = this.at[b * 8 + a] * side;
                  if (t < 0 || t == 0 && !loud) {
                     out[n++] = s | b * 8 + a << 6;
                  }
               }
            }
         } else {
            int from = p == BISHOP ? 4 : 0;
            int until = p == ROOK ? 4 : 8;
            for (int w = from; w < until; w++) {
               int a = x + WAYS[w][0];
               int b = y + WAYS[w][1];
               while (a >= 0 && a < 8 && b >= 0 && b < 8) {
                  int t = this.at[b * 8 + a] * side;
                  if (t > 0) {
                     break;
                  }

                  if (t < 0 || !loud) {
                     out[n++] = s | b * 8 + a << 6;
                  }

                  if (t < 0 || p == KING) {
                     break;
                  }

                  a += WAYS[w][0];
                  b += WAYS[w][1];
               }
            }

            if (p == KING && !loud && s == (this.white ? 60 : 4)) {
               int rights = this.white ? this.castle : this.castle >> 2;
               if ((rights & 1) != 0 && this.at[s + 1] == 0 && this.at[s + 2] == 0 && this.at[s + 3] == ROOK * side
                  && !this.attacked(s, !this.white) && !this.attacked(s + 1, !this.white)) {
                  out[n++] = s | s + 2 << 6;
               }

               if ((rights & 2) != 0 && this.at[s - 1] == 0 && this.at[s - 2] == 0 && this.at[s - 3] == 0 && this.at[s - 4] == ROOK * side
                  && !this.attacked(s, !this.white) && !this.attacked(s - 1, !this.white)) {
                  out[n++] = s | s - 2 << 6;
               }
            }
         }
      }

      return n;
   }

   private static int pawn(int[] out, int n, int from, int to, boolean last) {
      if (last) {
         for (int p = QUEEN; p >= KNIGHT; p--) {
            out[n++] = from | to << 6 | p << 12;
         }
      } else {
         out[n++] = from | to << 6;
      }

      return n;
   }

   List<Integer> legal() {
      int[] all = new int[256];
      int n = this.moves(all, false);
      List<Integer> out = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         this.make(all[i]);
         if (!this.attacked(this.king[this.white ? 1 : 0], this.white)) {
            out.add(all[i]);
         }

         this.unmake();
      }

      return out;
   }

   long perft(int depth) {
      if (depth == 0) {
         return 1L;
      }

      long sum = 0L;
      for (int m : this.legal()) {
         this.make(m);
         sum += this.perft(depth - 1);
         this.unmake();
      }

      return sum;
   }

   private boolean repeated(int times) {
      int n = 0;
      for (int i = this.past.size() - 2; i >= Math.max(0, this.past.size() - this.half); i -= 2) {
         if (this.past.get(i).key == this.key && ++n >= times) {
            return true;
         }
      }

      return false;
   }

   private boolean bare() {
      int small = 0;
      for (int p : this.at) {
         int a = Math.abs(p);
         if (a == PAWN || a == ROOK || a == QUEEN) {
            return false;
         }

         if (a == KNIGHT || a == BISHOP) {
            small++;
         }
      }

      return small < 2;
   }

   static final int GOING = 0;
   static final int MATE = 1;
   static final int STALE = 2;
   static final int THREE = 3;
   static final int FIFTY = 4;
   static final int BARE = 5;

   int state() {
      if (this.legal().isEmpty()) {
         return this.check() ? MATE : STALE;
      }

      return this.half >= 100 ? FIFTY : this.bare() ? BARE : this.repeated(2) ? THREE : GOING;
   }

   // ------------------------------------------------------------ Der Gegner

   private static final int[] WORTH = {0, 100, 320, 330, 500, 930, 0};
   /** Wo sich eine Figur wohlfuehlt, aus Sicht von Weiss; selbst aus einfachen Regeln gerechnet. */
   private static final int[][] SPOT = new int[7][64];

   static {
      for (int s = 0; s < 64; s++) {
         int x = s % 8;
         int y = 7 - s / 8;
         double mid = 3.5 - Math.max(Math.abs(x - 3.5), Math.abs(y - 3.5));
         double ring = 7.0 - Math.abs(x - 3.5) - Math.abs(y - 3.5);
         SPOT[PAWN][s] = (int)(y * y * 1.7 - 4.0 + (x > 1 && x < 6 ? (y == 3 ? 20 : y == 2 ? 8 : y == 1 ? -14 : 8) : y == 1 ? 6 : 0));
         SPOT[KNIGHT][s] = (int)(ring * 9.0 - 38.0);
         SPOT[BISHOP][s] = (int)(ring * 4.5 - 16.0 + (y == 1 && (x == 1 || x == 6) ? 14 : 0) - (y == 0 ? 8 : 0));
         SPOT[ROOK][s] = (y == 6 ? 22 : 0) + (y == 0 && (x == 3 || x == 4) ? 9 : 0);
         SPOT[QUEEN][s] = (int)(mid * 4.0 - 4.0);
         SPOT[KING][s] = y == 0 ? x == 6 || x == 2 || x == 1 ? 34 : x == 4 || x == 3 || x == 5 ? -4 : 18 : -22 * y;
      }
   }

   private static final class Late extends RuntimeException {
      Late() {
         super(null, null, false, false);
      }
   }

   private long until;
   private long looked;
   private volatile boolean stop;
   private long[] hashKey;
   private long[] hashInfo;
   private int[][] killers;
   private int[][] history;

   private int value() {
      int sum = 0;
      int heavy = 0;
      int bishops = 0;
      int[] files = new int[16];
      for (int s = 0; s < 64; s++) {
         int p = this.at[s];
         if (p == 0) {
            continue;
         }

         int a = Math.abs(p);
         int spot = a == KING ? 0 : SPOT[a][p > 0 ? s : s ^ 56];
         sum += p > 0 ? WORTH[a] + spot : -WORTH[a] - spot;
         if (a > PAWN && a < KING) {
            heavy += WORTH[a];
         }

         if (a == BISHOP) {
            bishops += p > 0 ? 1 : 16;
         }

         if (a == PAWN) {
            files[(p > 0 ? 0 : 8) + s % 8]++;
         }
      }

      for (int x = 0; x < 8; x++) {
         for (int side = 0; side < 2; side++) {
            int f = files[side * 8 + x];
            int malus = f > 1 ? (f - 1) * 14 : 0;
            if (f > 0 && (x == 0 || files[side * 8 + x - 1] == 0) && (x == 7 || files[side * 8 + x + 1] == 0)) {
               malus += 12;
            }

            sum -= side == 0 ? malus : -malus;
         }
      }

      sum += (bishops & 15) >= 2 ? 28 : 0;
      sum -= bishops >> 4 >= 2 ? 28 : 0;
      // Der Koenig: am Anfang in Sicherheit, spaeter in die Mitte
      float early = Math.min(1.0F, heavy / 4200.0F);
      for (int side = 0; side < 2; side++) {
         int k = this.king[side];
         int s = side == 0 ? k : k ^ 56;
         double mid = 14.0 - 4.0 * Math.max(Math.abs(k % 8 - 3.5), Math.abs(k / 8 - 3.5));
         int v = (int)(SPOT[KING][s] * early + mid * 3.0 * (1.0F - early));
         sum += side == 0 ? v : -v;
      }

      return this.white ? sum + 8 : -sum + 8;
   }

   private int rank(int m, int best, int ply) {
      if (m == best) {
         return 1_000_000;
      }

      int t = Math.abs(this.at[m >> 6 & 63]);
      if (t != 0 || m >> 12 != 0) {
         return 100_000 + WORTH[t] * 10 - WORTH[Math.abs(this.at[m & 63])] + (m >> 12) * 1000;
      }

      if (ply < 64 && (this.killers[ply][0] == m || this.killers[ply][1] == m)) {
         return 90_000;
      }

      return Math.min(80_000, this.history[m & 63][m >> 6 & 63]);
   }

   private static void pick(int[] m, int[] r, int from, int n) {
      int best = from;
      for (int i = from + 1; i < n; i++) {
         if (r[i] > r[best]) {
            best = i;
         }
      }

      int a = m[from];
      m[from] = m[best];
      m[best] = a;
      a = r[from];
      r[from] = r[best];
      r[best] = a;
   }

   private int calm(int alpha, int beta, int ply) {
      this.tick();
      int stand = this.value();
      if (stand >= beta || ply > 40) {
         return stand;
      }

      alpha = Math.max(alpha, stand);
      int[] m = new int[128];
      int n = this.moves(m, true);
      int[] r = new int[n];
      for (int i = 0; i < n; i++) {
         r[i] = this.rank(m[i], 0, 63);
      }

      for (int i = 0; i < n; i++) {
         pick(m, r, i, n);
         this.make(m[i]);
         if (this.attacked(this.king[this.white ? 1 : 0], this.white)) {
            this.unmake();
            continue;
         }

         int v = -this.calm(-beta, -alpha, ply + 1);
         this.unmake();
         if (v >= beta) {
            return v;
         }

         alpha = Math.max(alpha, v);
      }

      return alpha;
   }

   private void tick() {
      if ((++this.looked & 1023L) == 0L && (this.stop || System.nanoTime() > this.until)) {
         throw new Late();
      }
   }

   private int search(int depth, int alpha, int beta, int ply, boolean mayPass) {
      if (this.half >= 100 || this.repeated(1) || this.bare()) {
         return 0;
      }

      boolean check = this.check();
      if (check) {
         depth++;
      }

      if (depth <= 0) {
         return this.calm(alpha, beta, ply);
      }

      this.tick();
      int slot = (int)(this.key & this.hashKey.length - 1);
      int best = 0;
      if (this.hashKey[slot] == this.key) {
         long info = this.hashInfo[slot];
         best = (int)(info & 0xFFFF);
         int v = (int)(info >> 32);
         int d = (int)(info >> 16 & 63);
         int kind = (int)(info >> 24 & 3);
         if (d >= depth && Math.abs(v) < 20_000 && (kind == 0 || kind == 1 && v >= beta || kind == 2 && v <= alpha)) {
            return v;
         }
      }

      if (mayPass && !check && depth >= 3 && this.value() >= beta && this.pieces()) {
         this.pass();
         int v = -this.search(depth - 3, -beta, -beta + 1, ply + 1, false);
         this.unpass();
         if (v >= beta) {
            return beta;
         }
      }

      int[] m = new int[256];
      int n = this.moves(m, false);
      int[] r = new int[n];
      for (int i = 0; i < n; i++) {
         r[i] = this.rank(m[i], best, ply);
      }

      int old = alpha;
      int top = -30_000;
      int tried = 0;
      for (int i = 0; i < n; i++) {
         pick(m, r, i, n);
         boolean quiet = this.at[m[i] >> 6 & 63] == 0 && m[i] >> 12 == 0;
         this.make(m[i]);
         if (this.attacked(this.king[this.white ? 1 : 0], this.white)) {
            this.unmake();
            continue;
         }

         int v;
         if (tried == 0) {
            v = -this.search(depth - 1, -beta, -alpha, ply + 1, true);
         } else {
            int less = quiet && !check && tried > 3 && depth >= 3 ? 1 + tried / 12 : 0;
            v = -this.search(depth - 1 - less, -alpha - 1, -alpha, ply + 1, true);
            if (v > alpha && (less > 0 || v < beta)) {
               v = -this.search(depth - 1, -beta, -alpha, ply + 1, true);
            }
         }

         tried++;
         this.unmake();
         if (v > top) {
            top = v;
            best = m[i];
         }

         if (v > alpha) {
            alpha = v;
            if (v >= beta) {
               if (quiet) {
                  if (ply < 64 && this.killers[ply][0] != m[i]) {
                     this.killers[ply][1] = this.killers[ply][0];
                     this.killers[ply][0] = m[i];
                  }

                  this.history[m[i] & 63][m[i] >> 6 & 63] += depth * depth;
               }

               break;
            }
         }
      }

      if (tried == 0) {
         return check ? -25_000 + ply : 0;
      }

      this.hashKey[slot] = this.key;
      this.hashInfo[slot] = (long)top << 32 | (long)(top >= beta ? 1 : top <= old ? 2 : 0) << 24 | (long)Math.min(63, depth) << 16 | best & 0xFFFF;
      return top;
   }

   private boolean pieces() {
      int side = this.white ? 1 : -1;
      for (int p : this.at) {
         if (p * side > PAWN && p * side < KING) {
            return true;
         }
      }

      return false;
   }

   void halt() {
      this.stop = true;
   }

   /**
    * Sucht einen Zug.
    *
    * @param level 1 bis 8: wie weit es vorausdenkt und wie oft es danebengreift
    */
   int think(int level, Random random) {
      this.stop = false;
      this.hashKey = new long[1 << 17];
      this.hashInfo = new long[1 << 17];
      this.killers = new int[64][2];
      this.history = new int[64][64];
      this.looked = 0L;
      List<Integer> all = this.legal();
      if (all.size() < 2) {
         return all.isEmpty() ? 0 : all.get(0);
      }

      int most = new int[]{1, 1, 2, 3, 4, 5, 7, 24}[level - 1];
      int blur = new int[]{260, 130, 75, 45, 25, 12, 6, 3}[level - 1];
      long start = System.nanoTime();
      this.until = start + (level < 8 ? 900_000_000L : 1_600_000_000L);
      int depthBefore = this.past.size();
      int[] score = new int[all.size()];
      Integer[] order = new Integer[all.size()];
      for (int i = 0; i < order.length; i++) {
         order[i] = i;
      }

      // Kleine Vorliebe je Zug, damit nicht jedes Spiel gleich verlaeuft.
      int[] taste = new int[all.size()];
      for (int i = 0; i < taste.length; i++) {
         taste[i] = (int)Math.round(random.nextGaussian() * blur);
      }

      int choice = all.get(random.nextInt(all.size()));
      try {
         for (int depth = 1; depth <= most; depth++) {
            int[] now = new int[all.size()];
            int top = -30_000;
            int lead = 0;
            for (int o : order) {
               this.make(all.get(o));
               int margin = 3 * blur + 40;
               now[o] = -this.search(depth - 1, -30_000, Math.min(30_000, -(top - margin)), 1, true);
               this.unmake();
               if (now[o] + taste[o] > top) {
                  top = now[o] + taste[o];
                  lead = o;
               }
            }

            System.arraycopy(now, 0, score, 0, now.length);
            choice = all.get(lead);
            Arrays.sort(order, (a, b) -> Integer.compare(now[b], now[a]));
            if (Math.abs(top) > 24_000) {
               break;
            }
         }
      } catch (Late e) {
         while (this.past.size() > depthBefore) {
            if (this.past.get(this.past.size() - 1).move == 0) {
               this.unpass();
            } else {
               this.unmake();
            }
         }
      }

      this.hashKey = null;
      this.hashInfo = null;
      return choice;
   }
}
