package com.vexor.phone.maps;

/** Ein fertiger Weg als glatte Linie: alle 25 cm ein Punkt, der genau auf dem Boden liegt. Aendert sich nie, darf also mehrere Bilder lang gelesen werden. */
public final class Way {
   static final double STEP = 0.25;
   public final int count;
   public final double[] x;
   public final double[] y;
   public final double[] z;
   /** Endet er am Ziel? Sonst dort, wo die Welt noch nicht geladen ist. */
   public final boolean whole;

   Way(double[][] cells, Ground ground, boolean whole) {
      this.whole = whole;
      int n = cells.length;
      double[] ax = new double[n];
      double[] az = new double[n];
      for (int i = 0; i < n; i++) {
         ax[i] = cells[i][0];
         az[i] = cells[i][2];
      }

      // Aus den Treppen der Wegsuche werden weiche Kurven.
      for (int round = 0; round < 3; round++) {
         double[] bx = ax.clone();
         double[] bz = az.clone();
         for (int i = 1; i < n - 1; i++) {
            int r = Math.min(2, Math.min(i, n - 1 - i));
            double sx = 0.0;
            double sz = 0.0;
            for (int k = -r; k <= r; k++) {
               sx += bx[i + k];
               sz += bz[i + k];
            }

            ax[i] = sx / (2 * r + 1);
            az[i] = sz / (2 * r + 1);
         }
      }

      double length = 0.0;
      for (int i = 1; i < n; i++) {
         length += Math.hypot(ax[i] - ax[i - 1], az[i] - az[i - 1]);
      }

      int most = (int)(length / STEP) + 2;
      double[] ox = new double[most];
      double[] oy = new double[most];
      double[] oz = new double[most];
      int c = 0;
      double carry = 0.0;
      for (int i = 0; i < n - 1; i++) {
         double dx = ax[i + 1] - ax[i];
         double dz = az[i + 1] - az[i];
         double len = Math.hypot(dx, dz);
         for (; carry < len && c < most; carry += STEP) {
            double t = carry / len;
            double px = ax[i] + dx * t;
            double pz = az[i] + dz * t;
            int cell = t < 0.5 ? i : i + 1;
            double y = this.floor(ground, px, pz, cells, cell);
            if (Double.isNaN(y)) {
               // Die Kurve wuerde durch einen Block gehen: hier bleibt es bei der Mitte des Feldes.
               px = cells[cell][0];
               pz = cells[cell][2];
               y = cells[cell][1];
            }

            ox[c] = px;
            oy[c] = y;
            oz[c++] = pz;
         }

         carry -= len;
      }

      this.count = c;
      this.x = ox;
      this.y = oy;
      this.z = oz;
   }

   private double floor(Ground ground, double px, double pz, double[][] cells, int cell) {
      int bx = (int)Math.floor(px);
      int bz = (int)Math.floor(pz);
      for (int k = 0; k <= 3; k++) {
         for (int s = -1; s <= 1; s += 2) {
            int i = cell + k * s;
            if (i >= 0 && i < cells.length && (int)Math.floor(cells[i][0]) == bx && (int)Math.floor(cells[i][2]) == bz) {
               return cells[i][1];
            }
         }
      }

      double y = ground.stand(bx, bz, cells[cell][1]);
      return Math.abs(y - cells[cell][1]) <= 1.05 ? y : Ground.NONE;
   }

   /** Punkt, der diesem Ort am naechsten ist, gesucht in einem Stueck der Linie. */
   int nearest(double px, double pz, int from, int to) {
      int best = Math.max(0, Math.min(this.count - 1, from));
      double least = Double.MAX_VALUE;
      for (int i = Math.max(0, from); i < Math.min(this.count, to); i++) {
         double d = (this.x[i] - px) * (this.x[i] - px) + (this.z[i] - pz) * (this.z[i] - pz);
         if (d < least) {
            least = d;
            best = i;
         }
      }

      return best;
   }

   double away(int i, double px, double pz) {
      return Math.hypot(this.x[i] - px, this.z[i] - pz);
   }
}
