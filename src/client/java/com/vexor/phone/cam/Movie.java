package com.vexor.phone.cam;

import com.vexor.phone.Data;
import com.vexor.phone.audio.Speaker;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.win.Com;
import com.vexor.phone.win.Mf;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayDeque;
import org.lwjgl.system.MemoryUtil;

/**
 * Spielt ein Video ab. Ein eigener Faden entpackt Bild und Ton ein Stueck voraus; gezeigt wird immer das Bild, das zum gerade
 * hoerbaren Ton gehoert.
 */
public final class Movie implements AutoCloseable {
   private static final int AHEAD = 6;
   private static final Canvas LAB = new Canvas("movie");

   private record Frame(double time, long address, int stride, int rows) {
   }

   private final Path file;
   private final ArrayDeque<Frame> frames = new ArrayDeque<>();
   private final ArrayDeque<Long> spare = new ArrayDeque<>();
   private int spareBytes;
   private volatile int width;
   private volatile int height;
   private volatile double length;
   private volatile boolean ready;
   private volatile boolean failed;
   private volatile boolean closed;
   private volatile boolean playing = true;
   private volatile boolean ended;
   private volatile double seek = -1.0;
   private volatile double base;
   private volatile Speaker.Stream tone;
   private volatile float gain = 1.0F;
   /** Uhr fuer Videos ohne Ton. */
   private double wall;
   private long wallAt;
   private Tex bytes;
   private Tex picture;

   private Movie(Path file) {
      this.file = file;
      Thread t = new Thread(this::run, "Vexor-Phone-Video");
      t.setDaemon(true);
      t.start();
   }

   public static boolean possible() {
      return Com.WINDOWS;
   }

   public static Movie open(Path file) {
      return new Movie(file);
   }

   public boolean ready() {
      return this.ready;
   }

   public boolean failed() {
      return this.failed;
   }

   public boolean ended() {
      return this.ended;
   }

   public boolean playing() {
      return this.playing && !this.ended;
   }

   public float aspect() {
      return this.height == 0 ? 9.0F / 16.0F : this.width / (float)this.height;
   }

   public double length() {
      return this.length;
   }

   public synchronized void play(boolean on) {
      if (on && this.ended) {
         this.seek(0.0);
      }

      this.settle();
      this.playing = on;
      Speaker.Stream t = this.tone;
      if (t != null) {
         t.pause(!on);
      }
   }

   public synchronized void seek(double seconds) {
      this.seek = Math.max(0.0, Math.min(Math.max(0.0, this.length - 0.05), seconds));
      this.ended = false;
   }

   public void volume(float v) {
      this.gain = v;
      Speaker.Stream t = this.tone;
      if (t != null) {
         t.volume(v);
      }
   }

   /** Stelle im Video, in Sekunden. */
   public synchronized double position() {
      double want = this.seek;
      if (want >= 0.0) {
         return want;
      }

      Speaker.Stream t = this.tone;
      if (t != null) {
         return this.base + t.position();
      }

      this.settle();
      return this.wall;
   }

   private void settle() {
      long now = System.nanoTime();
      if (this.playing && this.ready && !this.ended && this.wallAt != 0L) {
         this.wall += (now - this.wallAt) / 1.0E9;
      }

      this.wallAt = now;
   }

   /** Vom Spielfaden: das Bild zur jetzigen Stelle, oder null, solange noch keines da ist. */
   public Tex picture() {
      if (!this.ready || this.closed) {
         return this.picture;
      }

      double now = this.position() + 0.004;
      Frame due = null;
      synchronized (this.frames) {
         // Das erste Bild nach einem Sprung kommt immer, auch wenn angehalten ist.
         while (!this.frames.isEmpty() && (this.frames.peek().time <= now || this.picture == null && due == null)) {
            if (due != null) {
               this.spare.add(due.address);
            }

            due = this.frames.poll();
         }
      }

      if (due != null) {
         int rows = due.rows * 3 / 2;
         if (this.bytes == null || this.bytes.width != due.stride || this.bytes.height != rows) {
            if (this.bytes != null) {
               this.bytes.close();
            }

            this.bytes = Tex.bytes("film bytes", due.stride, rows);
         }

         if (this.picture == null || this.picture.width != this.width || this.picture.height != this.height) {
            if (this.picture != null) {
               this.picture.close();
            }

            this.picture = Tex.target("film picture", this.width, this.height, false);
         }

         this.bytes.write(MemoryUtil.memByteBuffer(due.address, due.stride * rows), 0, 0, due.stride, rows);
         LAB.begin(this.picture.view(), this.width, this.height, 1.0F);
         LAB.unpack(this.bytes, this.width, this.height, due.rows);
         LAB.end(null);
         synchronized (this.frames) {
            this.spare.add(due.address);
         }
      }

      return this.picture;
   }

   /** Vom Spielfaden. Der Faden des Videos raeumt seinen Teil selbst auf. */
   @Override
   public void close() {
      this.closed = true;
      if (this.bytes != null) {
         this.bytes.close();
         this.bytes = null;
      }

      if (this.picture != null) {
         this.picture.close();
         this.picture = null;
      }
   }

   // ------------------------------------------------------------ Eigener Faden

   private void run() {
      Mf.Reader in = null;

      try {
         Mf.enter();

         try {
            in = new Mf.Reader(this.file, true);
            this.width = in.width;
            this.height = in.height;
            this.length = in.length / 1.0E7;
            if (in.sound) {
               Speaker.Stream t = Speaker.stream(in.samples, in.channels == 2, 0.08F);
               t.volume(this.gain);
               t.pause(!this.playing);
               this.tone = t;
            }

            synchronized (this) {
               this.wallAt = System.nanoTime();
            }

            this.ready = true;
            this.pump(in);
         } finally {
            if (in != null) {
               in.close();
            }

            Mf.leave();
         }
      } catch (Throwable e) {
         if (!this.closed) {
            Data.LOG.warn("[Vexor] Video {} laesst sich nicht abspielen: {}", this.file.getFileName(), e.toString());
         }

         this.failed = true;
      } finally {
         Speaker.Stream t = this.tone;
         if (t != null) {
            t.close();
         }

         synchronized (this.frames) {
            this.frames.forEach(f -> MemoryUtil.nmemFree(f.address));
            this.frames.clear();
            this.spare.forEach(MemoryUtil::nmemFree);
            this.spare.clear();
         }
      }
   }

   private void pump(Mf.Reader in) throws InterruptedException {
      boolean noPicture = false;
      boolean noTone = !in.sound;
      boolean firstTone = true;
      double from = 0.0;

      while (!this.closed) {
         double to = this.seek;
         if (to >= 0.0) {
            in.seek(Math.round(to * 1.0E7));
            from = to;
            synchronized (this.frames) {
               this.frames.forEach(f -> this.spare.add(f.address));
               this.frames.clear();
            }

            synchronized (this) {
               if (this.tone != null) {
                  this.tone.clear();
               }

               this.base = to;
               this.wall = to;
               this.wallAt = System.nanoTime();
               if (this.seek == to) {
                  this.seek = -1.0;
               }
            }

            noPicture = false;
            noTone = !in.sound;
            firstTone = true;
         }

         boolean worked = false;
         int waiting;
         synchronized (this.frames) {
            waiting = this.frames.size();
         }

         if (!noPicture && waiting < AHEAD) {
            worked = true;
            Mf.Piece p = in.picture();

            try {
               if (p.data == null) {
                  noPicture = true;
               } else {
                  this.keep(in, p, from);
               }
            } finally {
               p.close();
            }
         }

         Speaker.Stream t = this.tone;
         if (!noTone && t != null && t.ahead() < 0.5F) {
            worked = true;
            Mf.Piece p = in.tones();

            try {
               if (p.data == null) {
                  noTone = true;
               } else {
                  double at = p.time / 1.0E7;
                  double end = at + p.bytes / 2.0 / in.channels / in.samples;
                  // Nach einem Sprung kommt der Ton ab dem naechsten ganzen Stueck, nicht frueher.
                  if (end > from) {
                     if (firstTone) {
                        firstTone = false;
                        this.base = at;
                     }

                     t.write(p.data.getShortArray(0L, p.bytes / 2));
                  }
               }
            } finally {
               p.close();
            }
         }

         if (noPicture && waiting == 0 && this.seek < 0.0 && (t == null || noTone && t.ahead() < 0.03F)) {
            this.ended = true;
         }

         if (!worked) {
            Thread.sleep(4L);
         }
      }
   }

   private void keep(Mf.Reader in, Mf.Piece p, double from) {
      double at = p.time / 1.0E7;
      if (at < from - 0.02) {
         return;
      }

      int stride = in.stride;
      int rows = p.bytes / stride * 2 / 3;
      int need = stride * rows * 3 / 2;
      long to = 0L;
      synchronized (this.frames) {
         if (need != this.spareBytes) {
            this.spare.forEach(MemoryUtil::nmemFree);
            this.spare.clear();
            this.spareBytes = need;
         }

         Long kept = this.spare.poll();
         to = kept == null ? 0L : kept;
      }

      if (to == 0L) {
         to = MemoryUtil.nmemAllocChecked(need);
      }

      MemoryUtil.memCopy(com.sun.jna.Pointer.nativeValue(p.data), to, need);
      synchronized (this.frames) {
         this.frames.add(new Frame(at, to, stride, rows));
      }
   }

   // ------------------------------------------------------------ Vorschaubild

   /** Das erste Bild des Videos als kleines JPEG, oder null. Laeuft im Hintergrund. */
   static byte[] poster(Path file) {
      if (!possible()) {
         return null;
      }

      Mf.Reader in = null;

      try {
         Mf.enter();

         try {
            in = new Mf.Reader(file, false);
            Mf.Piece p = in.picture();

            try {
               return p.data == null ? null : Pictures.jpeg(small(in, p), 0.86F);
            } finally {
               p.close();
            }
         } finally {
            if (in != null) {
               in.close();
            }

            Mf.leave();
         }
      } catch (Throwable e) {
         Data.LOG.info("[Vexor] Fotos: keine Vorschau fuer {}: {}", file.getFileName(), e.toString());
         return null;
      }
   }

   private static BufferedImage small(Mf.Reader in, Mf.Piece p) {
      int step = Math.max(1, Math.max(in.width, in.height) / 800);
      int w = in.width / step;
      int h = in.height / step;
      int rows = p.bytes / in.stride * 2 / 3;
      byte[] all = p.data.getByteArray(0L, in.stride * rows * 3 / 2);
      BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);

      for (int y = 0; y < h; y++) {
         int sy = y * step;
         int color = in.stride * (rows + sy / 2);

         for (int x = 0; x < w; x++) {
            int sx = x * step;
            float l = ((all[sy * in.stride + sx] & 255) - 16) * 1.1644F;
            float cb = (all[color + (sx & ~1)] & 255) - 128;
            float cr = (all[color + (sx | 1)] & 255) - 128;
            out.setRGB(x, y, limit(l + 1.7927F * cr) << 16 | limit(l - 0.2132F * cb - 0.5329F * cr) << 8 | limit(l + 2.1124F * cb));
         }
      }

      return out;
   }

   private static int limit(float v) {
      return Math.max(0, Math.min(255, Math.round(v)));
   }
}
