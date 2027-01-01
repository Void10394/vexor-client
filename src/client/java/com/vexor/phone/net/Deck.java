package com.vexor.phone.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.audio.Desk;
import com.vexor.phone.audio.Desk.Track;
import com.vexor.phone.gfx.Pictures;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.net.Cloud.No;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Eine Stelle fuer alles, was gerade laeuft. Das Spotify-Programm auf diesem PC weiss es sofort und laesst sich ohne Konto und ohne
 * Premium steuern; das verbundene Konto kennt dazu andere Geraete, Zufall, Wiederholung, Lautstaerke und Gemerktes.
 *
 * Spotify zaehlt jede Anfrage. Deshalb wird das Konto nur gefragt, solange jemand hinsieht, und auch dann nur selten: beim
 * Oeffnen, nach jedem Befehl, am Ende eines Liedes und sonst alle 15 bis 60 Sekunden.
 */
public final class Deck {
   /**
    * @param at Stelle im Lied zum Zeitpunkt {@code sampled}
    * @param here spielt auf diesem PC und laesst sich ohne Umweg ueber das Netz steuern
    * @param ad gerade kommt Werbung
    */
   public record Now(Song song, boolean playing, long at, long sampled, double rate, boolean here, boolean ad) {
      public long position() {
         long moved = this.playing ? (long)(Math.max(0L, System.currentTimeMillis() - this.sampled) * this.rate) : 0L;
         return this.song.ms() > 0L ? Math.min(this.at + moved, this.song.ms()) : this.at + moved;
      }
   }

   /** Ein Geraet, auf dem Spotify offen ist. @param volume 0 bis 100, -1 = laesst sich nicht verstellen */
   public record Gear(String id, String name, String type, boolean active, boolean closed, int volume) {
      static Gear read(JsonElement e) {
         return e instanceof JsonObject o
            ? new Gear(
               Data.text(o, "id", ""),
               Data.text(o, "name", ""),
               Data.text(o, "type", ""),
               Data.flag(o, "is_active", false),
               Data.flag(o, "is_restricted", false),
               Data.flag(o, "supports_volume", true) ? (int)Data.number(o, "volume_percent", -1L) : -1
            )
            : null;
      }

      public boolean computer() {
         return this.type.equalsIgnoreCase("computer");
      }
   }

   /** Der Stand laut Konto. */
   private record Play(Song song, boolean playing, long at, long sampled, boolean ad, Gear gear, boolean shuffle, String repeat, Set<String> not) {
   }

   private static final long LOOKS = 3_000L;
   private static final Map<String, Boolean> LIKED = new LinkedHashMap<>();
   /** Wann frueestens noch einmal nach einem Lied gefragt wird. */
   private static final Map<String, Long> ASKED = new HashMap<>();
   private static Now now;
   private static Play play;
   private static Track track;
   private static int round;
   private static long seen;
   private static long big;
   /** Wann das Konto zuletzt geantwortet hat. */
   private static long told;
   private static boolean asking;
   private static long askAt;
   private static String chased = "";
   private static int chases;
   private static Boolean wish;
   private static long wishUntil;

   private Deck() {
   }

   // ------------------------------------------------------------ Hinsehen

   /** In jedem Bild, in dem zu sehen ist, was laeuft. @param open true = der grosse Player */
   public static void look(boolean open) {
      long t = System.currentTimeMillis();
      if (t - seen > 20_000L || open && t - big > LOOKS && t - told > 5_000L) {
         // Lange weggesehen, oder der Player geht gerade auf und die letzte Antwort ist nicht mehr frisch: gleich nachfragen.
         askAt = Math.min(askAt, t);
      }

      seen = t;
      if (open) {
         big = t;
      }

      Desk.look(open);
   }

   /** Zwanzigmal je Sekunde; tut nichts, solange niemand hinsieht. */
   public static void tick() {
      long t = System.currentTimeMillis();
      if (t - seen > LOOKS) {
         return;
      }

      if (round != Spotify.round()) {
         round = Spotify.round();
         play = null;
         asking = false;
         askAt = 0L;
         LIKED.clear();
         ASKED.clear();
      }

      track = Desk.track();
      if (Spotify.in() && !asking && t >= askAt) {
         ask();
      }

      merge(t);
   }

   /** Was laeuft; null = nichts bekannt. */
   public static Now now() {
      return now;
   }

   private static void merge(long t) {
      if (now != null && now.here && Desk.state() == Desk.State.WAITING) {
         // Der Faden, der liest, wacht gerade erst wieder auf.
         return;
      }

      Now next;
      if (track != null && (play == null || !play.playing || track.playing())) {
         boolean same = play != null && play.song != null && same(play.song.title(), track.title());
         Song s = same ? play.song : now != null && now.here && now.song.uri().isEmpty() && now.song.title().equals(track.title()) && now.song.artist().equals(track.artist()) && now.song.ms() == track.ms()
            ? now.song
            : Song.here(track.title(), track.artist(), track.album(), track.ms());
         next = new Now(s, track.playing(), track.at(), track.sampled(), track.rate(), true, false);
         if (!same && Spotify.in() && !asking) {
            chase(t, track.title());
         }
      } else if (play != null && (play.song != null || play.ad)) {
         next = new Now(play.song == null ? Song.here("", "", "", 0L) : play.song, play.playing, play.at, play.sampled, 1.0, false, play.ad);
      } else {
         next = null;
      }

      if (wish != null && next != null) {
         if (next.playing == wish || t > wishUntil) {
            wish = null;
         } else {
            // Der Knopf hat schon umgeschaltet; die Bestaetigung ist noch unterwegs.
            return;
         }
      }

      now = next;
   }

   /** Der PC spielt schon ein neues Lied, das Konto erzaehlt noch vom alten: hoechstens dreimal gleich nachfragen. */
   private static void chase(long t, String title) {
      if (!chased.equals(title)) {
         chased = title;
         chases = 0;
      }

      if (chases < 3 && askAt > t + 1_500L) {
         askAt = t + 1_500L + chases * 2_500L;
         chases++;
      }
   }

   private static boolean same(String a, String b) {
      return a.strip().equalsIgnoreCase(b.strip());
   }

   private static void ask() {
      asking = true;
      int mine = round;
      Spotify.get("/me/player?additional_types=track,episode", (ok, no) -> {
         if (mine != round) {
            return;
         }

         asking = false;
         long t = System.currentTimeMillis();
         told = t;
         if (no != null) {
            askAt = t + Math.max(10_000L, no.number() * 1000L);
            return;
         }

         play = ok instanceof JsonObject o ? read(o, t) : null;
         boolean open = t - big < LOOKS;
         long wait = open ? 30_000L : 60_000L;
         if (play != null && play.playing && track == null) {
            // Werbung dauert nur kurz, und Spotify sagt nicht, wie lange.
            wait = play.ad ? 6_000L : open ? 15_000L : 30_000L;
            if (play.song != null && play.song.ms() > 0L) {
               wait = Math.max(3_000L, Math.min(wait, play.song.ms() - play.at + 1_200L));
            }
         }

         askAt = t + wait;
      });
   }

   private static Play read(JsonObject o, long t) {
      Song s = Song.read(o.get("item"), null);
      Set<String> not = new HashSet<>();
      JsonObject no = Spotify.child(Spotify.child(o, "actions"), "disallows");
      if (no != null) {
         for (String key : no.keySet()) {
            if (Data.flag(no, key, false)) {
               not.add(key);
            }
         }
      }

      return new Play(
         s,
         Data.flag(o, "is_playing", false),
         Data.number(o, "progress_ms", 0L),
         t,
         Data.text(o, "currently_playing_type", "").equals("ad"),
         Gear.read(o.get("device")),
         Data.flag(o, "shuffle_state", false),
         Data.text(o, "repeat_state", "off"),
         not
      );
   }

   /** Nach einem Befehl: gleich noch einmal nachsehen. */
   private static void soon() {
      askAt = Math.min(askAt, System.currentTimeMillis() + 700L);
   }

   // ------------------------------------------------------------ Zustand fuer die Anzeige

   /** Erzaehlt das Konto von demselben Lied, das zu sehen ist? Nur dann gelten seine Knoepfe. */
   private static boolean known() {
      return Spotify.in() && play != null && now != null && (!now.here || play.song != null && now.song == play.song);
   }

   /** Verbietet Spotify das gerade? Namen wie in der Web API, zum Beispiel skipping_next. */
   public static boolean allowed(String what) {
      return !known() || !play.not.contains(what);
   }

   /** Lassen sich Zufall, Wiederholung und Lautstaerke zeigen? */
   public static boolean rich() {
      return known() && !now.ad && !Spotify.free();
   }

   public static boolean shuffle() {
      return play != null && play.shuffle;
   }

   /** off, context oder track */
   public static String repeat() {
      return play == null ? "off" : play.repeat;
   }

   /** Geraet, auf dem es laeuft; null = unbekannt. */
   public static Gear gear() {
      return known() ? play.gear : null;
   }

   /** Titelbild des laufenden Liedes; null, solange es laedt oder keins da ist. */
   public static Tex cover(int side) {
      if (now == null) {
         return null;
      }

      String url = side > 300 ? now.song.big() : now.song.small();
      if (!url.isEmpty()) {
         return Remote.cover(url, side);
      }

      byte[] file = track == null || !now.here ? null : track.cover();
      return file == null ? null : Pictures.get(track.key(), side, () -> file);
   }

   /** Woran man das Titelbild erkennt, und seine Datei; leer, solange es keine gibt. */
   public static String coverKey() {
      return now == null ? "" : !now.song.big().isEmpty() ? now.song.big() : now.here && track != null ? track.key() : "";
   }

   public static byte[] coverBytes() {
      return now != null && now.here && now.song.big().isEmpty() && track != null ? track.cover() : null;
   }

   // ------------------------------------------------------------ Steuern

   private static void order(String method, String path, JsonObject body, Consumer<No> failed) {
      Spotify.send(method, path, body, (ok, no) -> {
         if (no != null) {
            wish = null;
            failed.accept(no);
         }

         soon();
      });
   }

   /** @param failed hoert die Absage, falls Spotify nicht will */
   public static void toggle(Consumer<No> failed) {
      Now n = now;
      if (n == null) {
         return;
      }

      long t = System.currentTimeMillis();
      wish = !n.playing;
      wishUntil = t + 4_000L;
      now = new Now(n.song, !n.playing, n.position(), t, n.rate, n.here, n.ad);
      if (n.here) {
         Desk.toggle();
      } else if (n.playing || play != null && play.gear != null && play.gear.active) {
         order("PUT", n.playing ? "/me/player/pause" : "/me/player/play", null, failed);
      } else {
         start(null, false, no -> {
            wish = null;
            failed.accept(no);
         });
      }
   }

   public static void next(Consumer<No> failed) {
      if (now != null && now.here) {
         Desk.next();
      } else {
         order("POST", "/me/player/next", null, failed);
      }
   }

   public static void previous(Consumer<No> failed) {
      if (now != null && now.here) {
         Desk.previous();
      } else {
         order("POST", "/me/player/previous", null, failed);
      }
   }

   public static void shuffle(boolean on, Consumer<No> failed) {
      if (play != null) {
         play = new Play(play.song, play.playing, play.at, play.sampled, play.ad, play.gear, on, play.repeat, play.not);
      }

      order("PUT", "/me/player/shuffle?state=" + on, null, failed);
   }

   public static void repeat(String to, Consumer<No> failed) {
      if (play != null) {
         play = new Play(play.song, play.playing, play.at, play.sampled, play.ad, play.gear, play.shuffle, to, play.not);
      }

      order("PUT", "/me/player/repeat?state=" + to, null, failed);
   }

   /** @param percent 0 bis 100 */
   public static void volume(int percent, Consumer<No> failed) {
      if (play != null && play.gear != null) {
         Gear g = play.gear;
         play = new Play(play.song, play.playing, play.at, play.sampled, play.ad, new Gear(g.id, g.name, g.type, g.active, g.closed, percent), play.shuffle, play.repeat, play.not);
      }

      order("PUT", "/me/player/volume?volume_percent=" + percent, null, failed);
   }

   /** Springt in einem Podcast vor oder zurueck. */
   public static void jump(long by, Consumer<No> failed) {
      Now n = now;
      if (n != null) {
         long to = Math.max(0L, n.song.ms() > 0L ? Math.min(n.song.ms() - 1_000L, n.position() + by) : n.position() + by);
         order("PUT", "/me/player/seek?position_ms=" + to, null, failed);
      }
   }

   // ------------------------------------------------------------ Aussuchen

   /** Spielt ein Album oder eine Playlist. @param from ab diesem Lied, null = von vorn (oder zufaellig) */
   public static void play(Disc d, Song from, boolean mixed, Consumer<No> failed) {
      JsonObject body = Cloud.body("context_uri", d.uri(), "position_ms", 0);
      if (from != null) {
         body.add("offset", Cloud.body("uri", from.uri()));
      } else if (mixed && d.count() > 1) {
         body.add("offset", Cloud.body("position", ThreadLocalRandom.current().nextInt(d.count())));
      }

      start(body, mixed, failed);
   }

   /** Spielt ein Lied und danach die, die in der Liste folgen. */
   public static void play(List<Song> list, Song from, Consumer<No> failed) {
      JsonArray uris = new JsonArray();
      int at = Math.max(0, list.indexOf(from));
      for (int i = at; i < list.size() && uris.size() < 100; i++) {
         if (list.get(i).playable()) {
            uris.add(list.get(i).uri());
         }
      }

      start(Cloud.body("uris", uris, "position_ms", 0), false, failed);
   }

   /** @param body was gespielt werden soll; null = weiter, wo es aufgehoert hat */
   private static void start(JsonObject body, boolean mixed, Consumer<No> failed) {
      if (Spotify.free()) {
         failed.accept(new No("premium"));
      } else if (play != null && play.gear != null && play.gear.active) {
         start("", body, mixed, failed);
      } else {
         gears((list, no) -> {
            Gear best = null;
            for (Gear g : list) {
               if (!g.closed && (best == null || g.active && !best.active || g.computer() && !best.computer() && !best.active)) {
                  best = g;
               }
            }

            if (no != null || best == null) {
               failed.accept(no == null ? new No("device") : no);
            } else {
               start("?device_id=" + Spotify.encode(best.id), body, mixed, failed);
            }
         });
      }
   }

   private static void start(String where, JsonObject body, boolean mixed, Consumer<No> failed) {
      Spotify.send("PUT", "/me/player/play" + where, body, (ok, no) -> {
         if (no != null) {
            failed.accept(no);
         } else if (body != null && mixed != shuffle() && (mixed || body.has("context_uri") && !body.has("offset"))) {
            // „Abspielen" heisst der Reihe nach, „Zufall" gemischt; sonst bleibt es, wie der Spieler es hatte.
            shuffle(mixed, failed);
         }

         soon();
      });
   }

   /** Reiht ein Lied als naechstes ein. */
   public static void queue(Song s, Consumer<No> done) {
      Spotify.send("POST", "/me/player/queue?uri=" + Spotify.encode(s.uri()), null, (ok, no) -> done.accept(no));
   }

   public interface Gears {
      void on(List<Gear> list, No no);
   }

   /** Alle Geraete, auf denen Spotify offen ist. */
   public static void gears(Gears done) {
      Spotify.get("/me/player/devices", (ok, no) -> {
         List<Gear> all = new ArrayList<>();
         if (ok instanceof JsonObject o) {
            for (JsonElement e : Spotify.list(o, "devices")) {
               Gear g = Gear.read(e);
               if (g != null && !g.id.isEmpty()) {
                  all.add(g);
               }
            }
         }

         done.on(all, no);
      });
   }

   /** Holt die Musik auf ein anderes Geraet. */
   public static void move(Gear g, Consumer<No> failed) {
      JsonArray ids = new JsonArray();
      ids.add(g.id);
      order("PUT", "/me/player", Cloud.body("device_ids", ids), failed);
   }

   // ------------------------------------------------------------ Lieblingssongs

   /** Steht das Lied bei den Lieblingssongs? null, solange Spotify noch nicht geantwortet hat. */
   public static Boolean liked(Song s) {
      if (!Spotify.in() || s.uri().isEmpty() || s.local()) {
         return null;
      }

      Boolean b = LIKED.get(s.uri());
      long t = System.currentTimeMillis();
      if (b == null && t >= ASKED.getOrDefault(s.uri(), 0L)) {
         String uri = s.uri();
         ASKED.put(uri, t + 30_000L);
         Spotify.get("/me/library/contains?uris=" + Spotify.encode(uri), (ok, no) -> {
            if (ok instanceof JsonArray a && a.size() == 1) {
               mark(uri, a.get(0).getAsBoolean());
            }
         });
      }

      return b;
   }

   private static void mark(String uri, Boolean on) {
      LIKED.remove(uri);
      if (on != null) {
         LIKED.put(uri, on);
      }

      if (LIKED.size() > 300) {
         String first = LIKED.keySet().iterator().next();
         LIKED.remove(first);
         ASKED.remove(first);
      }
   }

   /** Merkt ein Lied bei Spotify oder nimmt es dort wieder heraus. Vexor selbst speichert davon nichts. */
   public static void like(Song s, boolean on, Consumer<No> done) {
      String uri = s.uri();
      Boolean was = LIKED.get(uri);
      mark(uri, on);
      Spotify.send(on ? "PUT" : "DELETE", "/me/library?uris=" + Spotify.encode(uri), null, (ok, no) -> {
         if (no != null) {
            mark(uri, was);
         }

         done.accept(no);
      });
   }
}
