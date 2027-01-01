package com.vexor.phone.audio;

import com.sun.jna.Platform;
import com.vexor.phone.Data;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import net.vexor.client.util.spotify.MediaSession.PlaybackState;
import net.vexor.client.util.spotify.MediaSession.Snapshot;
import net.vexor.client.util.spotify.NowPlaying;
import net.vexor.client.util.spotify.PlayerSource;
import net.vexor.client.util.spotify.SpotifyWindow;
import net.vexor.client.util.spotify.SpotifyWindow.MediaKey;

/**
 * Was das Spotify-Programm auf diesem PC gerade spielt, und seine drei Tasten. Das System erzaehlt es jedem Programm, ein Konto
 * braucht es dafuer nicht. Gelesen wird auf einem eigenen Faden und nur, solange das Handy es zeigt; danach endet der Faden.
 */
public final class Desk {
   /**
    * @param at Stelle im Lied zum Zeitpunkt {@code sampled}, in Millisekunden
    * @param cover das Titelbild als Datei oder null
    * @param key aendert sich mit jedem anderen Titelbild
    */
   public record Track(String title, String artist, String album, long ms, long at, long sampled, double rate, boolean playing, byte[] cover, String key) {
   }

   public enum State {
      /** Es wurde noch nicht nachgesehen. */
      WAITING,
      /** Auf diesem System gibt es keinen Weg dorthin. */
      NEVER,
      CLOSED,
      /** Spotify ist offen, aber ohne Lied. */
      IDLE,
      TRACK
   }

   private enum Job {
      WAKE, PLAY, NEXT, PREVIOUS
   }

   /** Tests legen hier einen Ersatz hin, damit sie nie die Musik des Spielers anfassen; null = gar nicht lesen. */
   public static Supplier<PlayerSource> from = "none".equals(System.getProperty("vexor.phone.music")) ? null : PlayerSource::spotify;
   private static final boolean REAL = from != null;
   private static final long REST = 20_000L;
   private static final LinkedBlockingQueue<Job> JOBS = new LinkedBlockingQueue<>();
   private static volatile Track track;
   private static volatile State state = State.WAITING;
   private static volatile long wanted;
   private static volatile long close;
   private static Thread worker;

   private Desk() {
   }

   public static Track track() {
      return track;
   }

   public static State state() {
      return from == null ? State.NEVER : state;
   }

   /** Solange jemand hinsieht, in jedem Bild aufrufen. @param big true = der Player ist offen, dann wird oefter gelesen */
   public static void look(boolean big) {
      if (from == null) {
         return;
      }

      long now = System.nanoTime();
      boolean asleep = now - wanted > 0L;
      wanted = now + 2_500_000_000L;
      if (big) {
         close = now + 2_500_000_000L;
      }

      if (worker == null || asleep) {
         give(Job.WAKE);
      }
   }

   public static void toggle() {
      give(Job.PLAY);
   }

   public static void next() {
      give(Job.NEXT);
   }

   public static void previous() {
      give(Job.PREVIOUS);
   }

   private static synchronized void give(Job job) {
      if (from == null) {
         return;
      }

      JOBS.offer(job);
      if (worker == null) {
         worker = new Thread(Desk::run, "Vexor-Phone-Musik");
         worker.setDaemon(true);
         worker.setPriority(Thread.MIN_PRIORITY);
         worker.start();
      }
   }

   private static synchronized boolean finish() {
      if (!JOBS.isEmpty()) {
         return false;
      }

      worker = null;
      track = null;
      state = State.WAITING;
      return true;
   }

   private static void run() {
      Reader r = new Reader();

      try {
         while (true) {
            long now = System.nanoTime();
            boolean seen = now - wanted < 0L;
            if (seen) {
               r.read();
            }

            long wait = !seen ? REST : now - close < 0L && Platform.isWindows() ? 500L : 1_500L;
            Job job = JOBS.poll(wait, TimeUnit.MILLISECONDS);
            if (job == null) {
               if (!seen && finish()) {
                  break;
               }
            } else if (job != Job.WAKE) {
               r.press(job);
               // Spotify braucht einen Moment, bis das naechste Lied dasteht.
               Thread.sleep(250L);
            }
         }
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      } catch (Throwable e) {
         Data.LOG.warn("[Vexor] Handy: was Spotify spielt, laesst sich nicht lesen: {}", e.toString());
         synchronized (Desk.class) {
            from = null;
            worker = null;
            track = null;
         }
      } finally {
         r.close();
      }
   }

   /** Gehoert ganz dem Faden, der liest; die Schnittstelle von Windows verlangt das so. */
   private static final class Reader {
      private final PlayerSource source = from.get();
      private SpotifyWindow window;
      private NowPlaying titled;
      private int failed;
      private boolean session;

      void read() {
         Snapshot s = this.source.isUnsupported() ? null : this.source.poll();
         if (s != null) {
            this.failed = 0;
            this.session = true;
            this.take(s);
         } else if (this.session && this.source.lastError() != null && !this.source.isUnsupported() && ++this.failed <= 2) {
            // Ein Aussetzer: das letzte Bild bleibt stehen.
         } else {
            this.session = false;
            this.title();
         }
      }

      private void take(Snapshot s) {
         Track old = track;
         if (s.state() == PlaybackState.CLOSED) {
            track = null;
            state = State.CLOSED;
         } else if (s.title().isEmpty()) {
            track = null;
            state = State.IDLE;
         } else {
            boolean same = old != null && old.title.equals(s.title()) && old.artist.equals(s.artist());
            boolean playing = s.state() == PlaybackState.PLAYING || s.state() == PlaybackState.CHANGING && (!same || old.playing);
            byte[] cover = s.thumbnail();
            track = new Track(
               s.title(), s.artist(), s.album(), s.durationMs(), s.positionMs(), s.sampledAtMs(), s.rate(), playing, cover, cover == null ? "" : "desk-" + System.identityHashCode(cover) + "-" + s.thumbnailVersion()
            );
            state = State.TRACK;
         }
      }

      /** Ohne die Mediensteuerung bleibt der Titel des Fensters: dort steht Kuenstler - Lied. */
      private void title() {
         if (!REAL || !Platform.isWindows()) {
            track = null;
            state = this.source.isUnsupported() ? State.NEVER : State.CLOSED;
            return;
         }

         if (this.window == null) {
            this.window = new SpotifyWindow();
         }

         this.titled = NowPlaying.fromWindowTitle(this.window.readTitle(), this.titled);
         if (this.titled.hasTrack()) {
            track = new Track(this.titled.title(), this.titled.artist(), "", 0L, 0L, 0L, 1.0, this.titled.playing(), null, "");
            state = State.TRACK;
         } else {
            track = null;
            state = this.titled.active() ? State.IDLE : State.CLOSED;
         }
      }

      void press(Job job) {
         if (this.session) {
            boolean done = switch (job) {
               case PLAY -> this.source.togglePlayPause();
               case NEXT -> this.source.skipNext();
               default -> this.source.skipPrevious();
            };
            if (done || this.source.lastError() == null) {
               return;
            }
         }

         if (REAL && Platform.isWindows()) {
            SpotifyWindow.tap(job == Job.PLAY ? MediaKey.PLAY_PAUSE : job == Job.NEXT ? MediaKey.NEXT : MediaKey.PREVIOUS);
         }
      }

      void close() {
         try {
            this.source.close();
         } catch (Throwable ignored) {
            // Der Faden endet ohnehin.
         }
      }
   }
}
