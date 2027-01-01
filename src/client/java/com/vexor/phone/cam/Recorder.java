package com.vexor.phone.cam;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.sun.jna.Pointer;
import com.vexor.phone.Data;
import com.vexor.phone.audio.Mic;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.win.Com;
import com.vexor.phone.win.GameSound;
import com.vexor.phone.win.Mf;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.lwjgl.system.MemoryUtil;

/**
 * Nimmt Videos auf: 60 Bilder je Sekunde vom Objektiv, Ton vom Spiel und auf Wunsch vom Mikrofon.
 *
 * Der Spielfaden verpackt nur das Bild auf der Grafikkarte und holt es ein paar Bilder spaeter ab, ohne zu warten. Kodieren und
 * Schreiben erledigt ein eigener Faden mit dem Encoder der Grafikkarte.
 */
public final class Recorder {
   public static final int RATE = 60;
   private static final long UNUSED = 2_000_000_000L;
   private static Film film;
   private static long armedAt;
   private static int count;
   private static volatile String trouble = "";

   private Recorder() {
   }

   public static boolean possible() {
      return Com.WINDOWS;
   }

   /** Laeuft eine Aufnahme? */
   public static boolean running() {
      return film != null && film.ready && !film.stopping;
   }

   /** Laeuft, startet oder speichert gerade. */
   public static boolean busy() {
      return film != null && film.going;
   }

   public static boolean saving() {
      return film != null && film.going && film.stopping;
   }

   public static float seconds() {
      return film == null || film.start == 0L ? 0.0F : (film.lastSlot + 1) / (float)RATE;
   }

   public static String trouble() {
      String t = trouble;
      trouble = "";
      return t;
   }

   /** Haelt den Encoder bereit, solange jemand danach fragt. Ihn zu oeffnen dauert rund eine Sekunde, die sonst am Anfang des Videos fehlt. */
   public static void arm(int width, int height) {
      if (!possible() || busy()) {
         return;
      }

      armedAt = System.nanoTime();
      if (film != null && (film.width != width || film.height != height)) {
         film.drop();
         film = null;
      }

      if (film == null) {
         film = new Film(width, height);
      }
   }

   public static void start(int width, int height, boolean mic) {
      arm(width, height);
      if (film != null && !film.going) {
         if (film.finished) {
            // Schon das Bereitlegen ging schief; beim naechsten Mal wird es neu versucht.
            trouble = film.why;
            film = null;
         } else {
            film.go(mic);
         }
      }
   }

   public static void stop() {
      if (busy()) {
         film.stopping = true;
      }
   }

   /** Das Spiel geht zu: eine laufende Aufnahme wird noch fertig geschrieben. Das dauert meistens unter einer Sekunde. */
   public static void finish() {
      Film f = film;
      if (f == null || !f.going) {
         return;
      }

      f.last = true;
      f.stopping = true;

      try {
         if (f.done.await(5L, TimeUnit.SECONDS)) {
            Data.LOG.info("[Vexor] Kamera: Aufnahme vor dem Beenden gespeichert");
         } else {
            Data.LOG.warn("[Vexor] Kamera: die Aufnahme wurde vor dem Beenden nicht fertig");
         }
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }
   }

   static boolean due(long now) {
      return film != null && film.due(now);
   }

   static void frame(Tex picture, long now) {
      film.frame(picture, now);
   }

   /** Einmal je Bild: raeumt eine fertige Aufnahme weg, und einen Encoder, den niemand mehr braucht. */
   public static void follow() {
      if (film == null) {
         return;
      }

      if (film.going) {
         if (film.finished && film.waiting.get() == 0) {
            film.free();
            film = null;
         }
      } else if (System.nanoTime() - armedAt > UNUSED) {
         film.drop();
         film = null;
      }
   }

   private record Picture(long address, long slot) {
   }

   private static final class Film implements Runnable {
      private static final long PATIENCE = 1_500_000_000L;
      /** Angefangene Videos sind versteckt; die Galerie zeigt sie nicht. */
      private static final String TEMP = ".VP_film-";
      private static final int RING = 6;
      private static final int POOL = 14;
      private final int width;
      private final int height;
      private final int bytes;
      private final Path temp = Shots.DIR.resolve(TEMP + ProcessHandle.current().pid() + "-" + ++count + ".mp4");
      private final CountDownLatch begin = new CountDownLatch(1);
      private final CountDownLatch done = new CountDownLatch(1);
      private Path file;
      private boolean voice;
      private Tex packed;
      private final Canvas press = new Canvas("film");
      private final GpuBuffer[] ring = new GpuBuffer[RING];
      private final boolean[] used = new boolean[RING];
      private final AtomicInteger waiting = new AtomicInteger();
      private final LinkedBlockingQueue<Picture> full = new LinkedBlockingQueue<>();
      private final ArrayBlockingQueue<Long> empty = new ArrayBlockingQueue<>(POOL);
      private final long[] pool = new long[POOL];
      private volatile boolean going;
      private volatile boolean dropped;
      private volatile boolean ready;
      private volatile boolean stopping;
      /** Es kommt kein Bild des Spiels mehr: auf Bilder, die noch auf der Grafikkarte liegen, wartet niemand. */
      private volatile boolean last;
      private volatile boolean finished;
      private volatile String why = "";
      private volatile long start;
      private volatile long lastSlot = -1L;
      private int lost;

      Film(int width, int height) {
         this.width = width;
         this.height = height;
         this.bytes = width * height * 3 / 2;
         Thread t = new Thread(this, "Vexor-Phone-Film");
         t.setDaemon(true);
         t.start();
      }

      // ---------------------------------------------------------- Spielfaden

      /** Ab jetzt wird aufgenommen, sobald der Encoder bereit ist; meistens ist er das schon. */
      void go(boolean voice) {
         this.voice = voice;
         this.file = Shots.next(".mp4");
         this.packed = Tex.target("film", this.width / 4, this.height * 3 / 2, false);

         for (int i = 0; i < RING; i++) {
            this.ring[i] = RenderSystem.getDevice()
               .createBuffer(() -> "Vexor Phone film", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, this.bytes);
         }

         for (int i = 0; i < POOL; i++) {
            this.pool[i] = MemoryUtil.nmemAllocChecked(this.bytes);
            this.empty.add(this.pool[i]);
         }

         this.going = true;
         this.begin.countDown();
      }

      /** Doch keine Aufnahme. */
      void drop() {
         this.dropped = true;
         this.begin.countDown();
      }

      private long slot(long now) {
         return (now - this.start) * RATE / 1_000_000_000L;
      }

      boolean due(long now) {
         return this.ready && !this.stopping && (this.start == 0L || this.slot(now) > this.lastSlot);
      }

      void frame(Tex picture, long now) {
         if (picture.width != this.width || picture.height != this.height) {
            return;
         }

         int free = -1;

         for (int i = 0; i < RING; i++) {
            if (!this.used[i]) {
               free = i;
               break;
            }
         }

         if (free < 0) {
            this.lost++;
            return;
         }

         if (this.start == 0L) {
            this.start = now;
         }

         long slot = this.slot(now);
         this.lastSlot = slot;
         this.press.begin(this.packed.view(), this.packed.width, this.packed.height, 1.0F);
         this.press.pack(picture);
         this.press.end(null);
         int at = free;
         GpuBuffer copy = this.ring[at];
         this.used[at] = true;
         this.waiting.incrementAndGet();
         RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(this.packed.texture(), copy, 0L, () -> {
            Long to = this.empty.poll();
            if (to != null) {
               try (var view = copy.map(true, false)) {
                  MemoryUtil.memCopy(MemoryUtil.memAddress(view.data()), to, this.bytes);
               }

               this.full.add(new Picture(to, slot));
            } else {
               this.lost++;
            }

            this.used[at] = false;
            this.waiting.decrementAndGet();
         }, 0);
      }

      void free() {
         this.packed.close();
         this.press.close();

         for (GpuBuffer b : this.ring) {
            b.close();
         }

         for (long p : this.pool) {
            MemoryUtil.nmemFree(p);
         }

         if (this.lost > 0) {
            Data.LOG.info("[Vexor] Kamera: {} Bilder ausgelassen, der PC kam nicht nach", this.lost);
         }
      }

      // ---------------------------------------------------------- Eigener Faden

      @Override
      public void run() {
         GameSound game = null;
         Mic mic = null;
         Mf.Writer out = null;
         boolean good = false;

         try {
            Files.createDirectories(Shots.DIR);
            sweep();
            Mf.enter();

            try {
               out = this.writer();
               this.begin.await();
               if (!this.dropped) {
                  game = GameSound.open();
                  mic = this.voice ? Mic.open(GameSound.RATE) : null;
                  Mixer mixer = out.sound() ? new Mixer(out, game, mic) : null;
                  this.ready = true;
                  good = this.record(out, mixer);
               }
            } finally {
               if (game != null) {
                  game.close();
               }

               if (mic != null) {
                  mic.close();
               }

               if (out != null) {
                  out.close();
               }

               Mf.leave();
            }

            if (good) {
               Files.move(this.temp, this.file, StandardCopyOption.ATOMIC_MOVE);
            }
         } catch (Throwable e) {
            Data.LOG.warn("[Vexor] Kamera: Aufnahme fehlgeschlagen", e);
            this.why = e.getMessage() == null ? e.toString() : e.getMessage();
            if (this.going) {
               trouble = this.why;
            }
         }

         if (!good) {
            try {
               Files.deleteIfExists(this.temp);
            } catch (IOException ignored) {
               // Bleibt versteckt liegen und wird spaeter weggeraeumt.
            }
         }

         if (this.going) {
            Shots.refresh();
         }

         this.stopping = true;
         this.finished = true;
         this.done.countDown();
      }

      /** Raeumt angefangene Videos weg, die ein abgestuerztes Spiel liegen liess. */
      private static void sweep() {
         long old = System.currentTimeMillis() - 86_400_000L;

         try (DirectoryStream<Path> all = Files.newDirectoryStream(Shots.DIR, TEMP + "*.mp4")) {
            for (Path p : all) {
               String owner = p.getFileName().toString().substring(TEMP.length()).replaceFirst("-.*", "");
               boolean alone = owner.matches("\\d{1,9}") && ProcessHandle.of(Long.parseLong(owner)).isEmpty();
               if (alone || Files.getLastModifiedTime(p).toMillis() < old) {
                  Files.deleteIfExists(p);
               }
            }
         } catch (IOException ignored) {
            // Nicht wichtig genug, um eine Aufnahme zu verhindern.
         }
      }

      /** Am liebsten mit Ton und mit dem Encoder der Grafikkarte; was dieser PC nicht kann, faellt weg. */
      private Mf.Writer writer() {
         int rate = Math.round(this.width * this.height * 60.0F * 0.165F);
         Com.ComError first = null;

         for (int i = 0; i < 4; i++) {
            boolean sound = i < 2;
            boolean hardware = i % 2 == 0;

            try {
               Mf.Writer w = new Mf.Writer(this.temp, this.width, this.height, RATE, rate, sound, hardware);
               if (first != null) {
                  Data.LOG.info("[Vexor] Kamera: {}; es geht mit Ton={}, Grafikkarte={}", first.getMessage(), sound, hardware);
               }

               return w;
            } catch (Com.ComError e) {
               first = first == null ? e : first;
            }
         }

         throw first;
      }

      private static long time(long slot) {
         return slot * 10_000_000L / RATE;
      }

      private boolean record(Mf.Writer out, Mixer mixer) throws InterruptedException {
         long duration = 10_000_000L / RATE;
         long last = -1L;
         long kept = 0L;
         long idle = System.nanoTime();

         while (true) {
            Picture p = this.full.poll(8L, TimeUnit.MILLISECONDS);
            if (p != null) {
               idle = System.nanoTime();
               // Hat das Spiel ein Bild ausgelassen, steht das vorige etwas laenger: so bleibt das Tempo gleichmaessig.
               for (long s = last + 1L; s < p.slot && kept != 0L; s++) {
                  out.picture(new Pointer(kept), this.bytes, time(s), duration);
               }

               out.picture(new Pointer(p.address), this.bytes, time(p.slot), duration);
               last = p.slot;
               if (kept != 0L) {
                  this.empty.add(kept);
               }

               kept = p.address;
            }

            if (mixer != null && this.start != 0L) {
               mixer.pump(this.start / 100L, Math.max(0L, time(last + 1L) - 2_000_000L));
            }

            if (this.stopping && this.full.isEmpty() && (this.last || this.waiting.get() == 0 || System.nanoTime() - idle > PATIENCE)) {
               break;
            }
         }

         if (last < 0L) {
            return false;
         }

         if (mixer != null) {
            mixer.pump(this.start / 100L, time(last + 1L));
         }

         out.finish();
         return true;
      }
   }

   /** Haelt den Ton luekenlos: jedes Paket an seine Stelle, dazwischen Stille, das Mikrofon obendrauf. */
   private static final class Mixer {
      private static final int BLOCK = 960;
      private final Mf.Writer out;
      private final GameSound game;
      private final Mic mic;
      /** Schon geschriebene Zeitpunkte seit Beginn. */
      private long written;
      private short[] pending = new short[0];
      private long pendingAt;
      private final short[] voice = new short[GameSound.RATE];
      private int voiceHave;

      Mixer(Mf.Writer out, GameSound game, Mic mic) {
         this.out = out;
         this.game = game;
         this.mic = mic;
      }

      /** Schreibt den Ton bis zur Stelle {@code until} (100 ns seit Beginn). */
      void pump(long start, long until) {
         this.listen();
         long goal = until * GameSound.RATE / 10_000_000L;

         while (this.written + BLOCK <= goal) {
            short[] block = new short[BLOCK * 2];
            this.fill(block, start);
            this.speak(block);
            this.out.sound(block, this.written * 10_000_000L / GameSound.RATE, BLOCK * 10_000_000L / GameSound.RATE);
            this.written += BLOCK;
         }
      }

      private void fill(short[] block, long start) {
         if (this.game == null) {
            return;
         }

         long from = this.written;
         long to = from + BLOCK;

         while (true) {
            if (this.pending.length == 0) {
               GameSound.Packet p = this.game.packets.poll();
               if (p == null) {
                  return;
               }

               long at = (p.time() - start) * GameSound.RATE / 10_000_000L;
               long end = this.pendingAt;
               // Kleine Zeitspruenge sind nur Rundung: Pakete schliessen dann nahtlos aneinander an.
               this.pendingAt = Math.abs(at - end) < 480L ? end : at;
               this.pending = p.pcm();
            }

            int have = this.pending.length / 2;
            long end = this.pendingAt + have;
            if (this.pendingAt >= to) {
               return;
            }

            if (end > from) {
               int skip = (int)Math.max(0L, from - this.pendingAt);
               int put = (int)Math.max(0L, this.pendingAt - from);
               int n = Math.min(have - skip, BLOCK - put);
               System.arraycopy(this.pending, skip * 2, block, put * 2, n * 2);
               if (skip + n < have) {
                  short[] rest = new short[(have - skip - n) * 2];
                  System.arraycopy(this.pending, (skip + n) * 2, rest, 0, rest.length);
                  this.pending = rest;
                  this.pendingAt += skip + n;
                  return;
               }
            }

            this.pending = new short[0];
            this.pendingAt = end;
         }
      }

      private void listen() {
         if (this.mic != null) {
            short[] fresh = this.mic.read(this.voice.length);
            if (this.voiceHave + fresh.length > this.voice.length) {
               this.voiceHave = 0;
            }

            System.arraycopy(fresh, 0, this.voice, this.voiceHave, Math.min(fresh.length, this.voice.length - this.voiceHave));
            this.voiceHave = Math.min(this.voice.length, this.voiceHave + fresh.length);
         }
      }

      private void speak(short[] block) {
         int n = Math.min(BLOCK, this.voiceHave);

         for (int i = 0; i < n; i++) {
            block[i * 2] = limit(block[i * 2] + this.voice[i]);
            block[i * 2 + 1] = limit(block[i * 2 + 1] + this.voice[i]);
         }

         if (n > 0) {
            System.arraycopy(this.voice, n, this.voice, 0, this.voiceHave - n);
            this.voiceHave -= n;
            // Nie weit hinterher: sonst kaeme die Stimme spaeter als das Bild.
            if (this.voiceHave > GameSound.RATE / 2) {
               System.arraycopy(this.voice, this.voiceHave - 9600, this.voice, 0, 9600);
               this.voiceHave = 9600;
            }
         }
      }

      private static short limit(int v) {
         return (short)Math.max(-32768, Math.min(32767, v));
      }
   }
}
