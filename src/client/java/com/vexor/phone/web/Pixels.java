package com.vexor.phone.web;

import com.sun.jna.Pointer;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Das letzte Bild einer Seite im Speicher. Der Browser-Faden legt nur die Zeilen neu ab, die sich geaendert haben, und
 * das Spiel holt sich genau diese Zeilen ab, ohne je zu warten.
 */
public final class Pixels {
   private static final ValueLayout.OfInt INT = ValueLayout.JAVA_INT_UNALIGNED;
   public final int width;
   public final int height;
   private final ByteBuffer rgba;
   private final MemorySegment out;
   private final MemorySegment last;
   private final ReentrantLock lock = new ReentrantLock();
   private int top;
   private int bottom;
   private boolean any;
   /** So viele Bilder sind bisher angekommen. */
   public volatile int count;

   /** Nimmt die geaenderten Zeilen entgegen: erste Zeile oben, der Speicher beginnt bei der ersten genannten Zeile. */
   public interface Upload {
      void rows(ByteBuffer rgba, int top, int rows);
   }

   Pixels(int width, int height) {
      this.width = width;
      this.height = height;
      this.rgba = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder());
      this.out = MemorySegment.ofBuffer(this.rgba);
      this.last = MemorySegment.ofArray(new int[width * height]);
      this.top = height;
   }

   /** Legt ein neues Bild ab. Liefert false, wenn sich nichts geaendert hat. */
   boolean take(Pointer bgra, int pitch) {
      MemorySegment in = MemorySegment.ofBuffer(bgra.getByteBuffer(0L, (long)pitch * this.height));
      long row = this.width * 4L;
      this.lock.lock();

      try {
         int first = -1;
         int end = 0;

         for (int y = 0; y < this.height; y++) {
            long from = (long)y * pitch;
            long to = y * row;
            if (this.any && MemorySegment.mismatch(in, from, from + row, this.last, to, to + row) < 0L) {
               continue;
            }

            MemorySegment.copy(in, from, this.last, to, row);
            turn(in, from, this.out, to, this.width);
            if (first < 0) {
               first = y;
            }

            end = y + 1;
         }

         this.any = true;
         if (first < 0) {
            return false;
         }

         this.top = Math.min(this.top, first);
         this.bottom = Math.max(this.bottom, end);
         this.count++;
         return true;
      } finally {
         this.lock.unlock();
      }
   }

   /** Tauscht Blau und Rot, denn die Grafikkarte des Spiels erwartet Rot zuerst. */
   private static void turn(MemorySegment in, long from, MemorySegment out, long to, int width) {
      for (int x = 0; x < width; x++) {
         int p = in.get(INT, from + x * 4L);
         out.set(INT, to + x * 4L, p & 0xFF00FF00 | p >>> 16 & 0xFF | (p & 0xFF) << 16);
      }
   }

   /** Vom Spielfaden: gibt hoechstens so viele geaenderte Zeilen weiter. Liefert false, wenn gerade nichts da ist. */
   public boolean fetch(Upload upload, int most) {
      if (this.bottom <= this.top || !this.lock.tryLock()) {
         return false;
      }

      try {
         int from = this.top;
         int rows = Math.min(most, this.bottom - from);
         if (rows <= 0) {
            return false;
         }

         upload.rows(this.rgba.slice(from * this.width * 4, rows * this.width * 4).order(ByteOrder.nativeOrder()), from, rows);
         this.top = from + rows;
         if (this.top >= this.bottom) {
            this.top = this.height;
            this.bottom = 0;
         }

         return true;
      } finally {
         this.lock.unlock();
      }
   }

   public boolean ready() {
      return this.any;
   }

   /** Farbe am oberen oder unteren Rand, damit das Handy daran anschliessen kann; 0, wenn der Rand bunt ist. */
   public int edge(boolean low) {
      int row = (low ? this.height - 2 : 1) * this.width * 4;
      int first = 0;

      for (int i = 0; i < 9; i++) {
         int p = this.rgba.getInt(row + (this.width - 1) * i / 8 * 4);
         if (i == 0) {
            first = p;
         } else if (Math.abs((p & 255) - (first & 255)) + Math.abs((p >> 8 & 255) - (first >> 8 & 255)) + Math.abs((p >> 16 & 255) - (first >> 16 & 255)) > 24) {
            return 0;
         }
      }

      return 0xFF000000 | (first & 255) << 16 | first & 0xFF00 | first >> 16 & 255;
   }
}
