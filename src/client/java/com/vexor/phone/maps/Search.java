package com.vexor.phone.maps;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.Arrays;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;

/**
 * Sucht einen Fussweg ueber die Oberflaeche. Arbeitet in kleinen Haeppchen auf dem Spielfaden, damit kein Bild laenger dauert.
 *
 * Hoehlen und Raeume unter der Erde benutzt sie nie: der Weg soll nichts verraten, was man nicht selbst sieht. Nur wer in einem Haus
 * steht, darf von dort hinaus. In einer Welt mit Decke (Nether) gilt das in der naeheren Umgebung.
 */
final class Search {
   private static final int MOST = 40000;
   private static final int PATIENCE = 12000;
   private static final int REACH = 144;
   private static final int[] DX = {1, -1, 0, 0, 1, 1, -1, -1};
   private static final int[] DZ = {0, 0, 1, -1, 1, -1, 1, -1};
   final ClientLevel level;
   final int goalX;
   final int goalZ;
   private final Ground ground;
   private final int startX;
   private final int startZ;
   private final double startY;
   /** So weit vom Start darf der Weg unter einem Dach verlaufen. */
   private final int roofed;
   private final Long2IntOpenHashMap index = new Long2IntOpenHashMap(4096);
   private int[] x = new int[2048];
   private int[] z = new int[2048];
   private double[] y = new double[2048];
   private float[] g = new float[2048];
   private float[] f = new float[2048];
   private int[] from = new int[2048];
   private boolean[] shut = new boolean[2048];
   private int count;
   private int[] heap = new int[2048];
   private int heaped;
   private int expanded;
   private int best = -1;
   private float bestH = Float.MAX_VALUE;
   private int bestAt;
   private int end = -1;
   /** Fuehrt der gefundene Weg bis ans Ziel, oder nur bis dorthin, wo die Karte noch nicht geladen ist? */
   private boolean whole;
   private boolean done;
   /** Der Start liegt so tief unter der Erde, dass es keinen Weg an der Oberflaeche gibt. */
   final boolean buried;

   Search(ClientLevel level, double px, double py, double pz, int goalX, int goalZ) {
      this.level = level;
      this.ground = new Ground(level);
      this.goalX = goalX;
      this.goalZ = goalZ;
      this.startX = (int)Math.floor(px);
      this.startZ = (int)Math.floor(pz);
      this.index.defaultReturnValue(-1);
      boolean ceiling = level.dimensionType().hasCeiling();
      double stand = this.ground.stand(this.startX, this.startZ, py + 0.3);
      // Wer springt oder fliegt, beginnt auf dem Boden unter sich.
      double below = Double.isNaN(stand) ? this.ground.surface(this.startX, this.startZ) : stand;
      this.startY = Double.isNaN(below) ? py : below;
      int over = this.ground.top(this.startX, this.startZ) - (int)Math.floor(this.startY);
      this.buried = !ceiling && over > 14;
      this.roofed = ceiling ? 56 : over > 0 ? 24 : 0;
      if (this.buried || !this.ground.loaded(this.startX, this.startZ)) {
         this.done = true;
         return;
      }

      this.push(this.startX, this.startY, this.startZ, 0.0F, -1);
   }

   boolean done() {
      return this.done;
   }

   boolean whole() {
      return this.whole;
   }

   /** Rechnet hoechstens so viele Nanosekunden weiter. */
   void work(long nanos) {
      long until = System.nanoTime() + nanos;
      while (!this.done) {
         for (int i = 0; i < 16 && !this.done; i++) {
            this.step();
         }

         if (System.nanoTime() > until) {
            return;
         }
      }
   }

   private void step() {
      if (this.heaped == 0 || this.expanded > MOST || this.expanded - this.bestAt > PATIENCE) {
         this.finish(this.best, false);
         return;
      }

      int n = this.poll();
      if (this.shut[n]) {
         return;
      }

      this.shut[n] = true;
      this.expanded++;
      int nx = this.x[n];
      int nz = this.z[n];
      float h = far(nx - this.goalX, nz - this.goalZ);
      if (h < this.bestH - 0.01F) {
         this.bestH = h;
         this.best = n;
         this.bestAt = this.expanded;
      }

      if (h < 1.0F) {
         this.finish(n, true);
         return;
      }

      if (Math.max(Math.abs(nx - this.startX), Math.abs(nz - this.startZ)) >= REACH) {
         this.finish(n, false);
         return;
      }

      double ny = this.y[n];
      double[] side = new double[4];
      for (int d = 0; d < 8; d++) {
         int tx = nx + DX[d];
         int tz = nz + DZ[d];
         if (d < 4) {
            if (!this.ground.loaded(tx, tz)) {
               // Hier endet die geladene Welt: bis hierher zeigen, unterwegs geht es weiter.
               this.finish(n, false);
               return;
            }
         } else if (!level(side[DX[d] > 0 ? 0 : 1], ny) || !level(side[DZ[d] > 0 ? 2 : 3], ny)) {
            // Schraeg nur, wenn man nicht an einer Ecke haengen bleibt.
            continue;
         }

         double ty = this.ground.stand(tx, tz, ny);
         boolean water = this.ground.water;
         if (d < 4) {
            side[d] = ty;
         }

         if (Double.isNaN(ty) || d >= 4 && !level(ty, ny)) {
            continue;
         }

         if (ty < this.ground.top(tx, tz) && Math.max(Math.abs(tx - this.startX), Math.abs(tz - this.startZ)) > this.roofed) {
            continue;
         }

         double up = ty - ny;
         float cost = d < 4 ? 1.0F : 1.4142F;
         cost *= water ? 3.0F : 1.0F;
         cost += up > 0.6 ? 0.9F : up < -1.2 ? 2.0F : up < -0.6 ? 0.3F : 0.0F;
         this.push(tx, ty, tz, this.g[n] + cost, n);
      }
   }

   private static boolean level(double a, double b) {
      return !Double.isNaN(a) && Math.abs(a - b) <= 0.6;
   }

   private void finish(int node, boolean whole) {
      this.done = true;
      this.whole = whole || node >= 0 && this.bestH <= 2.9F && node == this.best;
      float straight = far(this.startX - this.goalX, this.startZ - this.goalZ);
      // Ein Weg, der einen nicht naeher bringt, hilft nicht.
      this.end = node >= 0 && (whole || far(this.x[node] - this.goalX, this.z[node] - this.goalZ) < straight - 3.0F) ? node : -1;
   }

   /** Der fertige Weg vom Spieler zum Ziel, je Punkt x, y, z; null = keiner gefunden. */
   double[][] path() {
      if (this.end < 0) {
         return null;
      }

      int n = 0;
      for (int i = this.end; i >= 0; i = this.from[i]) {
         n++;
      }

      double[][] out = new double[n][];
      for (int i = this.end; i >= 0; i = this.from[i]) {
         out[--n] = new double[]{this.x[i] + 0.5, this.y[i], this.z[i] + 0.5};
      }

      return out;
   }

   Ground ground() {
      return this.ground;
   }

   private static float far(int dx, int dz) {
      int a = Math.abs(dx);
      int b = Math.abs(dz);
      return Math.max(a, b) + 0.4142F * Math.min(a, b);
   }

   // ------------------------------------------------------------ Liste der offenen Stellen

   private void push(int px, double py, int pz, float cost, int parent) {
      long key = BlockPos.asLong(px, (int)Math.floor(py + 0.01), pz);
      int n = this.index.get(key);
      if (n >= 0) {
         if (this.shut[n] || cost >= this.g[n]) {
            return;
         }
      } else {
         n = this.count++;
         if (n == this.x.length) {
            int size = n * 2;
            this.x = Arrays.copyOf(this.x, size);
            this.z = Arrays.copyOf(this.z, size);
            this.y = Arrays.copyOf(this.y, size);
            this.g = Arrays.copyOf(this.g, size);
            this.f = Arrays.copyOf(this.f, size);
            this.from = Arrays.copyOf(this.from, size);
            this.shut = Arrays.copyOf(this.shut, size);
         }

         this.index.put(key, n);
      }

      this.x[n] = px;
      this.y[n] = py;
      this.z[n] = pz;
      this.g[n] = cost;
      this.f[n] = cost + far(px - this.goalX, pz - this.goalZ) * 1.05F;
      this.from[n] = parent;
      if (this.heaped == this.heap.length) {
         this.heap = Arrays.copyOf(this.heap, this.heaped * 2);
      }

      // Bessere Kosten legen denselben Punkt noch einmal hinein; der alte Eintrag wird beim Herausholen uebersprungen.
      int i = this.heaped++;
      while (i > 0) {
         int up = i - 1 >> 1;
         if (this.f[this.heap[up]] <= this.f[n]) {
            break;
         }

         this.heap[i] = this.heap[up];
         i = up;
      }

      this.heap[i] = n;
   }

   private int poll() {
      int top = this.heap[0];
      int n = this.heap[--this.heaped];
      int i = 0;
      while (true) {
         int a = i * 2 + 1;
         if (a >= this.heaped) {
            break;
         }

         if (a + 1 < this.heaped && this.f[this.heap[a + 1]] < this.f[this.heap[a]]) {
            a++;
         }

         if (this.f[this.heap[a]] >= this.f[n]) {
            break;
         }

         this.heap[i] = this.heap[a];
         i = a;
      }

      this.heap[i] = n;
      return top;
   }
}
