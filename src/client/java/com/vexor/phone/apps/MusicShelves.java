package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Deck;
import com.vexor.phone.net.Deck.Now;
import com.vexor.phone.net.Disc;
import com.vexor.phone.net.Remote;
import com.vexor.phone.net.Shelf;
import com.vexor.phone.net.Song;
import com.vexor.phone.net.Spotify;
import com.vexor.phone.ui.Field;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Mediathek und Suche. Jede Liste laedt erst, wenn sie zu sehen ist. */
final class MusicShelves {
   static final float ROW = 66.0F;
   private static final float TOP = 150.0F;
   private static final float FIND = 210.0F;
   private final MusicApp app;
   private final Shelf<Disc> playlists = Shelf.playlists();
   private final Shelf<Disc> albums = Shelf.albums();
   private final Shelf<Song> liked = Shelf.liked();
   private final Scroll[] scrolls = {new Scroll(), new Scroll(), new Scroll()};
   private int part;
   private final Field query = new Field("", 80);
   private final Scroll[] found = {new Scroll(), new Scroll(), new Scroll()};
   private int kind;
   private String typed = "";
   private long typedAt;
   private String asked = "";
   private Shelf<Song> songs;
   private Shelf<Disc> discs;
   private Shelf<Disc> lists;

   MusicShelves(MusicApp app) {
      this.app = app;
      this.query.onEnter(() -> {
         this.typedAt = 0L;
         Phone.os.ui.focus(null);
      });
   }

   void visit() {
      this.playlists.visit();
      this.albums.visit();
      this.liked.visit();
   }

   /** Noch einmal auf die Mediathek getippt: nach oben und neu laden. */
   void top() {
      this.scrolls[this.part].to(0.0F);
      (this.part == 0 ? this.playlists : this.part == 1 ? this.albums : this.liked).refresh();
   }

   /** Leert die Suche. @return false, wenn nichts zu leeren war */
   boolean clear() {
      if (this.query.text().isEmpty()) {
         return false;
      }

      this.query.set("");
      return true;
   }

   // ------------------------------------------------------------ Zeilen

   static void press(Ui ui, int id, float y) {
      float p = ui.press(id);
      if (p > 0.01F) {
         ui.c.rect(8.0F, y + 2.0F, Canvas.W - 16.0F, ROW - 4.0F, 16.0F, Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, p * 0.07F));
      }
   }

   /** Zeile fuer eine Playlist oder ein Album. */
   private static boolean disc(Ui ui, int id, Disc d, float y) {
      Canvas c = ui.c;
      boolean hit = ui.tap(id, 0.0F, y, Canvas.W, ROW);
      press(ui, id, y);
      MusicNow.art(c, d.small().isEmpty() ? null : Remote.cover(d.small(), 128), 18.0F, y + 8.0F, 50.0F, 4.0F, Icon.NOTE);
      float room = Canvas.W - 84.0F - 44.0F;
      c.bold(16.0F, Type.fit(Face.BOLD, 16.0F, d.name(), room), 82.0F, y + 29.0F, Look.text());
      c.text(13.5F, Type.fit(Face.TEXT, 13.5F, about(d), room), 82.0F, y + 49.0F, Look.sub());
      c.icon(Icon.FORWARD, Canvas.W - 24.0F, y + ROW * 0.5F, 14.0F, Look.faint());
      return hit;
   }

   static String count(int n) {
      return n < 0 ? "" : n == 1 ? Tx.t("1 song", "1 Lied") : Tx.number(n) + Tx.t(" songs", " Lieder");
   }

   static String about(Disc d) {
      String n = count(d.count());
      return d.by().isEmpty() ? n : n.isEmpty() ? d.by() : d.by() + " · " + n;
   }

   /**
    * Zeile fuer ein Lied.
    *
    * @param number Platz im Album statt eines Titelbilds; 0 = mit Bild
    * @return 0 nichts, 1 angetippt, 2 mehr dazu
    */
   static int song(Ui ui, int id, Song s, int number, float y) {
      Canvas c = ui.c;
      boolean hit = ui.tap(id, 0.0F, y, Canvas.W - 52.0F, ROW);
      boolean held = ui.held(id);
      boolean more = ui.tap(id + 2, Canvas.W - 52.0F, y, 52.0F, ROW);
      press(ui, id, y);
      Now n = Deck.now();
      boolean on = n != null && !s.uri().isEmpty() && s.uri().equals(n.song().uri());
      float x = 82.0F;
      c.push();
      if (!s.playable()) {
         c.alpha(0.45F);
      }

      if (number > 0) {
         x = 58.0F;
         c.centered(Face.TEXT, 14.5F, Integer.toString(number), 34.0F, y + ROW * 0.5F, Look.faint());
      } else {
         MusicNow.art(c, s.small().isEmpty() ? null : Remote.cover(s.small(), 128), 18.0F, y + 8.0F, 50.0F, 4.0F, Icon.NOTE);
      }

      float room = Canvas.W - x - 54.0F - (on ? 28.0F : 0.0F);
      c.bold(16.0F, Type.fit(Face.BOLD, 16.0F, s.title(), room), x, y + 29.0F, Look.text());
      float at = x;
      if (s.explicit()) {
         MusicNow.explicit(c, x, y + 49.0F, Look.sub());
         at += 21.0F;
      }

      String time = s.ms() > 0L ? " · " + Tx.duration(s.ms() / 1000L) : "";
      float tw = Type.width(Face.TEXT, 13.5F, time);
      at += c.text(13.5F, Type.fit(Face.TEXT, 13.5F, s.artist(), room - tw - (at - x)), at, y + 49.0F, Look.sub());
      c.text(13.5F, time, at, y + 49.0F, Look.faint());
      if (on) {
         MusicNow.bars(ui, Canvas.W - 74.0F, y + ROW * 0.5F, n.playing() ? Look.text() : Look.faint());
      }

      c.icon(Icon.MORE, Canvas.W - 27.0F, y + ROW * 0.5F, 20.0F, Look.sub());
      c.pop();
      return more || held ? 2 : hit ? 1 : 0;
   }

   /** @return true, wenn die Liste fertig und leer ist */
   static boolean waiting(Ui ui, Shelf<?> s, float cy) {
      if (s.loaded()) {
         return true;
      }

      if (s.trouble() == null || s.loading()) {
         ui.spinner(Canvas.W * 0.5F, cy - 20.0F, 14.0F, Look.text());
      } else {
         ui.empty(Icon.OFFLINE, Tx.t("Could not load", "Konnte nicht laden"), Spotify.say(s.trouble()), cy, Look.sub());
         if (ui.button(Ui.id("music-retry"), Tx.t("Try again", "Noch einmal"), 115.0F, cy + 92.0F, 160.0F, 44.0F, Ui.SECONDARY)) {
            s.refresh();
         }
      }

      return false;
   }

   /** Unter jeder Liste geht es bei Spotify weiter. */
   static void onward(Ui ui, float y, String uri, String link) {
      String s = MusicApp.link();
      float w = Type.width(Face.BOLD, 12.5F, s) + 36.0F;
      if (MusicNow.outlined(ui, Ui.id("music-onward"), s, (Canvas.W - w) * 0.5F, y + 18.0F, w, 36.0F, Look.text())) {
         Spotify.open(uri, link);
      }
   }

   private static final float END = 76.0F;

   private void discs(Ui ui, Shelf<Disc> s, Scroll scroll, String name, float top, String uri, String link) {
      ui.beginScroll(scroll, 0.0F, top, Canvas.W, Canvas.H - top - ui.keyboard, s.items.size() * ROW + END + MusicApp.FLOOR);
      Disc go = null;
      for (int i = 0; i < s.items.size(); i++) {
         float y = i * ROW;
         if (ui.c.shows(0.0F, y, Canvas.W, ROW) && disc(ui, Ui.id(name, i * 4), s.items.get(i), y)) {
            go = s.items.get(i);
         }
      }

      onward(ui, s.items.size() * ROW, uri, link);
      ui.endScroll();
      this.end(s, scroll, top);
      if (go != null) {
         this.app.show(go);
      }
   }

   private void songs(Ui ui, Shelf<Song> s, Scroll scroll, String name, float top, float before, String uri, String link) {
      float end = before + s.items.size() * ROW;
      ui.beginScroll(scroll, 0.0F, top, Canvas.W, Canvas.H - top - ui.keyboard, end + END + MusicApp.FLOOR);
      if (before > 0.0F) {
         this.mix(ui, s);
      }

      Song play = null;
      Song more = null;
      for (int i = 0; i < s.items.size(); i++) {
         float y = before + i * ROW;
         if (ui.c.shows(0.0F, y, Canvas.W, ROW)) {
            int hit = song(ui, Ui.id(name, i * 4), s.items.get(i), 0, y);
            play = hit == 1 ? s.items.get(i) : play;
            more = hit == 2 ? s.items.get(i) : more;
         }
      }

      onward(ui, end, uri, link);
      ui.endScroll();
      this.end(s, scroll, top);
      if (more != null) {
         this.app.more(more);
      } else if (play != null) {
         ui.focus(null);
         this.start(s.items, play);
      }
   }

   private void start(List<Song> list, Song from) {
      if (from.playable()) {
         Deck.play(list, from, no -> this.app.refused(no, from.uri(), from.link()));
      } else {
         Phone.os.ui.toast(
            from.local()
               ? Tx.t("This is a file on your PC. Only Spotify itself can play it.", "Das ist eine Datei auf deinem PC. Die spielt nur Spotify selbst.")
               : Tx.t("This song is not available in your country.", "Dieses Lied gibt es in deinem Land nicht.")
         );
      }
   }

   /** Alles abspielen oder gemischt. */
   private void mix(Ui ui, Shelf<Song> s) {
      float w = (Canvas.W - 46.0F) * 0.5F;
      List<Song> good = null;
      if (ui.button(Ui.id("music-all"), Tx.t("Play", "Abspielen"), Icon.PLAY, 18.0F, 6.0F, w, 44.0F, Ui.SECONDARY, true)) {
         good = new ArrayList<>(s.items);
      }

      if (ui.button(Ui.id("music-mix"), Tx.t("Shuffle", "Zufall"), Icon.SHUFFLE, 28.0F + w, 6.0F, w, 44.0F, Ui.SECONDARY, true)) {
         good = new ArrayList<>(s.items);
         Collections.shuffle(good);
      }

      if (good != null) {
         good.removeIf(x -> !x.playable());
         if (!good.isEmpty()) {
            this.start(good, good.get(0));
         }
      }
   }

   private void end(Shelf<?> s, Scroll scroll, float top) {
      if (scroll.pos > s.items.size() * ROW - (Canvas.H - top) - 700.0F) {
         s.further();
      }
   }

   // ------------------------------------------------------------ Mediathek

   void library(Ui ui) {
      Canvas c = ui.c;
      Shelf<?> s = this.part == 0 ? this.playlists : this.part == 1 ? this.albums : this.liked;
      s.look();
      if (!s.items.isEmpty()) {
         if (this.part == 0) {
            this.discs(ui, this.playlists, this.scrolls[0], "music-list", TOP, "", "https://open.spotify.com/collection/playlists");
         } else if (this.part == 1) {
            this.discs(ui, this.albums, this.scrolls[1], "music-album", TOP, "", "https://open.spotify.com/collection/albums");
         } else {
            this.songs(ui, this.liked, this.scrolls[2], "music-liked", TOP, 58.0F, "", "https://open.spotify.com/collection/tracks");
         }
      } else if (waiting(ui, s, 400.0F)) {
         String title = this.part == 0
            ? Tx.t("No playlists yet", "Noch keine Playlists")
            : this.part == 1 ? Tx.t("No saved albums yet", "Noch keine Alben gemerkt") : Tx.t("No liked songs yet", "Noch keine Lieblingssongs");
         String text = this.part == 0
            ? Tx.t("Playlists you make or follow in Spotify show up here.", "Hier siehst du Playlists, die du in Spotify anlegst oder denen du folgst.")
            : this.part == 1
               ? Tx.t("Albums you save in Spotify show up here.", "Hier siehst du Alben, die du in Spotify gemerkt hast.")
               : Tx.t("Tap the plus in the player and the song lands here.", "Tipp im Player auf das Plus, dann landet das Lied hier.");
         ui.empty(this.part == 2 ? Icon.HEART_LINE : Icon.NOTE, title, text, 380.0F, Look.sub());
         onward(ui, 470.0F, "", "https://open.spotify.com/");
      }

      c.rect(0.0F, 0.0F, Canvas.W, TOP, 0.0F, Look.alpha(Look.bg(), 0.95F));
      c.bold(30.0F, Tx.t("Library", "Mediathek"), 18.0F, 88.0F, Look.text());
      this.part = ui.segments(
         Ui.id("music-part"), new String[]{"Playlists", Tx.t("Albums", "Alben"), Tx.t("Liked Songs", "Lieblingssongs")}, this.part, 16.0F, 104.0F, Canvas.W - 32.0F
      );
   }

   // ------------------------------------------------------------ Suche

   private void ask() {
      String now = this.query.text().strip();
      long t = System.currentTimeMillis();
      if (!now.equals(this.typed)) {
         this.typed = now;
         this.typedAt = t;
      }

      // Erst wenn kurz niemand tippt, geht eine Anfrage hinaus: Spotify zaehlt jede.
      if (now.length() > 1 && !now.equals(this.asked) && t - this.typedAt > 500L) {
         this.asked = now;
         this.songs = Shelf.findSongs(now);
         this.discs = Shelf.findAlbums(now);
         this.lists = Shelf.findPlaylists(now);
         for (Scroll s : this.found) {
            s.jump(0.0F);
         }
      }
   }

   void search(Ui ui) {
      Canvas c = ui.c;
      this.ask();
      boolean any = this.typed.length() > 1 && this.songs != null;
      if (any) {
         Shelf<?> s = this.kind == 0 ? this.songs : this.kind == 1 ? this.discs : this.lists;
         s.look();
         String link = "https://open.spotify.com/search/" + Spotify.encode(this.asked);
         String uri = "spotify:search:" + Spotify.encode(this.asked);
         if (!s.items.isEmpty()) {
            if (this.kind == 0) {
               this.songs(ui, this.songs, this.found[0], "music-found", FIND, 0.0F, uri, link);
            } else {
               this.discs(ui, this.kind == 1 ? this.discs : this.lists, this.found[this.kind], "music-find-" + this.kind, FIND, uri, link);
            }
         } else if (waiting(ui, s, ui.keyboard > 1.0F ? 330.0F : 400.0F)) {
            ui.empty(
               Icon.SEARCH,
               Tx.t("Nothing found", "Nichts gefunden"),
               Tx.t("Try another word or check the spelling.", "Versuch ein anderes Wort oder prüf, ob du dich vertippt hast."),
               ui.keyboard > 1.0F ? 340.0F : 400.0F,
               Look.sub()
            );
         }
      } else if (ui.keyboard < 1.0F) {
         ui.empty(Icon.SEARCH, Tx.t("Find your music", "Finde deine Musik"), Tx.t("Search songs, albums and playlists on Spotify.", "Such auf Spotify nach Liedern, Alben und Playlists."), 400.0F, Look.sub());
      }

      float head = any ? FIND : 160.0F;
      c.rect(0.0F, 0.0F, Canvas.W, head, 0.0F, Look.alpha(Look.bg(), 0.95F));
      c.bold(30.0F, Tx.t("Search", "Suche"), 18.0F, 88.0F, Look.text());
      this.query.hint = Tx.t("Songs, artists, albums", "Lieder, Künstler, Alben");
      ui.field(this.query, Ui.id("music-query"), 16.0F, 104.0F, Canvas.W - 32.0F, 46.0F, Icon.SEARCH);
      if (any) {
         this.kind = ui.segments(Ui.id("music-kind"), new String[]{Tx.t("Songs", "Lieder"), Tx.t("Albums", "Alben"), "Playlists"}, this.kind, 16.0F, 162.0F, Canvas.W - 32.0F);
      }
   }
}
