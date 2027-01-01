package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.audio.Desk;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Tone;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Deck;
import com.vexor.phone.net.Deck.Gear;
import com.vexor.phone.net.Deck.Now;
import com.vexor.phone.net.Remote;
import com.vexor.phone.net.Song;
import com.vexor.phone.net.Spotify;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Der Player: gross in der App, klein unter den Listen, in der Leiste oben und auf dem Sperrbildschirm. */
final class MusicNow {
   private static final float SIDE = 28.0F;
   private static final int SOFT = 0xB3FFFFFF;
   private static final int FAINT = 0x80FFFFFF;
   private static final int DARK = 0xFF0C0C0F;
   /** So lange bleibt angehaltene Musik in der Leiste und auf dem Sperrbildschirm stehen. */
   private static final long STAY = 600_000L;
   private final MusicApp app;
   private int from = Tone.NONE;
   private int to = Tone.NONE;
   private float fade = 1.0F;
   private float volume = -1.0F;
   private long pausedAt;

   MusicNow(MusicApp app) {
      this.app = app;
   }

   // ------------------------------------------------------------ Bausteine

   /** Titelbilder bleiben, wie sie sind: nie beschnitten, nichts liegt darauf, nur die Ecken sind rund. */
   static void art(Canvas c, Tex t, float x, float y, float size, float r) {
      float k = size / Math.max(t.width, t.height);
      float w = t.width * k;
      float h = t.height * k;
      c.image(t, x + (size - w) * 0.5F, y + (size - h) * 0.5F, w, h, r);
   }

   /** Titelbild oder, solange es fehlt, eine Note auf ruhigem Grund. */
   static void art(Canvas c, Tex t, float x, float y, float size, float r, Icon icon) {
      if (t != null) {
         art(c, t, x, y, size, r);
      } else {
         c.rect(x, y, size, size, r, Look.dark ? 0x24FFFFFF : 0x14101426);
         c.icon(icon, x + size * 0.5F, y + size * 0.5F, size * 0.42F, Look.dark ? 0x66FFFFFF : 0x4D101426);
      }
   }

   /** Vier Balken, die zeigen: es laeuft. Sie haben ihren eigenen Takt, mit der Musik haben sie nichts zu tun. */
   static void bars(Ui ui, float x, float cy, int color) {
      for (int i = 0; i < 4; i++) {
         float h = 4.0F + 9.0F * (0.5F + 0.5F * (float)Math.sin(ui.time * (4.1F + i * 0.9F) + i * 1.7F));
         ui.c.rect(x + i * 5.0F, cy - h * 0.5F, 3.0F, h, 1.5F, color);
      }
   }

   /** Zu lange Titel wandern langsam hin und zurueck, so laesst sich immer alles lesen. */
   private static void sliding(Ui ui, Face face, float size, String s, float x, float base, float room, int color) {
      Canvas c = ui.c;
      float over = Type.width(face, size, s) - room;
      if (over <= 0.5F) {
         c.text(face, size, s, x, base, color);
         return;
      }

      float move = over / 30.0F;
      float t = ui.time % (2.0F * move + 5.0F);
      float at = t < 2.5F ? 0.0F : t < 2.5F + move ? (t - 2.5F) / move : t < 5.0F + move ? 1.0F : 1.0F - (t - 5.0F - move) / move;
      c.clip(x, base - size * 1.1F, room, size * 1.6F);
      c.text(face, size, s, x - over * at, base, color);
      c.unclip();
   }

   /** Der Fortschritt zeigt nur an, er ist kein Regler. */
   private static void progress(Canvas c, Now n, float x, float y, float w, int color) {
      c.rect(x, y, w, 4.0F, 2.0F, Look.alpha(color, 0.24F));
      if (n.song().ms() > 0L) {
         c.rect(x, y, Math.max(4.0F, w * n.position() / n.song().ms()), 4.0F, 2.0F, Look.alpha(color, 0.92F));
      }
   }

   private static String title(Now n) {
      return n.ad() ? Tx.t("Advertisement", "Werbung") : n.song().title();
   }

   private boolean button(Ui ui, String name, Icon icon, float cx, float cy, float size, int color, boolean works) {
      if (works) {
         return ui.iconButton(Ui.id(name), icon, cx, cy, size, color, 0);
      }

      ui.c.icon(icon, cx, cy, size, Look.alpha(color, 0.3F));
      return false;
   }

   // ------------------------------------------------------------ Der grosse Player

   /** @param full ein Konto ist verbunden */
   void draw(Ui ui, boolean full, Consumer<Ui> bar) {
      boolean was = Look.dark;
      // Diese Seite ist immer dunkel, damit das Titelbild leuchtet.
      Look.dark = true;

      try {
         Deck.look(true);
         this.page(ui, full);
         if (bar != null) {
            bar.accept(ui);
         }
      } finally {
         Look.dark = was;
      }
   }

   private void ground(Ui ui) {
      byte[] own = Deck.coverBytes();
      String key = Deck.coverKey();
      Path file = own != null || key.isEmpty() ? null : Remote.coverFile(key);
      if (key.isEmpty() || own != null || file != null) {
         Integer tone = Tone.of(key, () -> {
            try {
               return own != null ? own : Files.readAllBytes(file);
            } catch (java.io.IOException e) {
               return null;
            }
         });
         if (tone != null && tone != this.to) {
            this.from = Canvas.mix(this.from, this.to, Ui.ease(this.fade));
            this.to = tone;
            this.fade = 0.0F;
         }
      }

      this.fade = Math.min(1.0F, this.fade + ui.dt * 1.6F);
      ui.c.vertical(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Canvas.mix(this.from, this.to, Ui.ease(this.fade)), DARK);
   }

   private void page(Ui ui, boolean full) {
      Canvas c = ui.c;
      this.ground(ui);
      Now n = Deck.now();
      if (n == null) {
         this.nothing(ui, full);
         return;
      }

      Song s = n.song();
      Gear g = Deck.gear();
      String where = g != null && !g.name().isEmpty() ? Tx.t("Playing on ", "Läuft auf ") + g.name() : n.here() ? Tx.t("Playing on this PC", "Läuft auf diesem PC") : Tx.t("Playing on Spotify", "Läuft bei Spotify");
      where = Type.fit(Face.BOLD, 13.5F, where, 200.0F);
      float ww = Type.width(Face.BOLD, 13.5F, where) + (full ? 24.0F : 0.0F);
      if (full && ui.tap(Ui.id("music-where"), (Canvas.W - ww) * 0.5F - 12.0F, 54.0F, ww + 24.0F, 40.0F)) {
         this.app.devices();
      }

      if (full) {
         c.icon(Icon.DEVICE, (Canvas.W - ww) * 0.5F + 8.0F, 74.0F, 17.0F, SOFT);
      }

      c.bold(13.5F, where, (Canvas.W - ww) * 0.5F + (full ? 24.0F : 0.0F), 78.8F, SOFT);
      if (!n.ad() && ui.iconButton(Ui.id("music-more"), Icon.MORE, Canvas.W - 36.0F, 74.0F, 24.0F, SOFT, 0)) {
         this.app.more(s);
      }

      float size = 292.0F;
      float x = (Canvas.W - size) * 0.5F;
      float y = 104.0F;
      float k = ui.anim(Ui.id("music-size"), n.playing() ? 1.0F : 0.0F, 12.0F);
      float side = size * (0.9F + 0.1F * k);
      c.shadow(x + (size - side) * 0.5F, y + (size - side) * 0.5F + 12.0F, side, side, 8.0F, 34.0F, 0x73000000);
      art(c, Deck.cover(640), x + (size - side) * 0.5F, y + (size - side) * 0.5F, side, 8.0F, Icon.NOTE);
      Boolean liked = full && !s.episode() && !n.ad() ? Deck.liked(s) : null;
      boolean heart = full && !s.episode() && !n.ad() && !s.uri().isEmpty() && !s.local();
      float room = Canvas.W - 2.0F * SIDE - (heart ? 52.0F : 0.0F);
      float badge = s.explicit() ? 22.0F : 0.0F;
      sliding(ui, Face.BOLD, 23.0F, title(n), SIDE, 436.0F, room, Look.WHITE);
      if (s.explicit()) {
         explicit(c, SIDE, 461.0F, SOFT);
      }

      sliding(ui, Face.TEXT, 16.5F, n.ad() ? "Spotify" : s.artist(), SIDE + badge, 461.0F, room - badge, SOFT);
      if (heart) {
         this.like(ui, s, liked, Canvas.W - SIDE - 16.0F, 442.0F);
      }

      progress(c, n, SIDE, 484.0F, Canvas.W - 2.0F * SIDE, Look.WHITE);
      if (s.ms() > 0L) {
         c.text(12.5F, Tx.duration(n.position() / 1000L), SIDE, 507.0F, FAINT);
         c.right(Face.TEXT, 12.5F, "-" + Tx.duration(Math.max(0L, s.ms() - n.position()) / 1000L), Canvas.W - SIDE, 507.0F, FAINT);
      }

      this.controls(ui, n, 562.0F);
      y = 634.0F;
      if (full && Deck.rich() && g != null && g.volume() >= 0) {
         this.level(ui, g, y);
         y += 50.0F;
      }

      this.source(ui, s, full ? Math.max(y, 684.0F) : y);
      if (!full) {
         this.offer(ui, 678.0F);
      }
   }

   private void controls(Ui ui, Now n, float cy) {
      Canvas c = ui.c;
      boolean works = !n.ad();
      if (this.button(ui, "music-previous", Icon.PREVIOUS, 113.0F, cy, 34.0F, Look.WHITE, works && Deck.allowed("skipping_prev"))) {
         this.app.previous();
      }

      if (this.button(ui, "music-next", Icon.NEXT, Canvas.W - 113.0F, cy, 34.0F, Look.WHITE, works && Deck.allowed("skipping_next"))) {
         this.app.next();
      }

      int id = Ui.id("music-play");
      boolean may = Deck.allowed(n.playing() ? "pausing" : "resuming");
      boolean hit = may && ui.tap(id, Canvas.W * 0.5F - 37.0F, cy - 37.0F, 74.0F, 74.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.08F, Canvas.W * 0.5F, cy);
      c.circle(Canvas.W * 0.5F, cy, 35.0F, may ? Look.WHITE : 0x66FFFFFF);
      c.icon(n.playing() ? Icon.PAUSE : Icon.PLAY, Canvas.W * 0.5F + (n.playing() ? 0.0F : 2.0F), cy, 34.0F, DARK);
      c.pop();
      if (hit) {
         this.app.toggle();
      }

      if (!Deck.rich()) {
         return;
      }

      if (n.song().episode()) {
         // Bei Podcasts springt man lieber ein Stueck vor oder zurueck.
         if (jump(ui, "music-back", "−15", 45.0F, cy)) {
            Deck.jump(-15_000L, this.app::refused);
         }

         if (jump(ui, "music-ahead", "+15", Canvas.W - 45.0F, cy)) {
            Deck.jump(15_000L, this.app::refused);
         }

         return;
      }

      boolean mixed = Deck.shuffle();
      if (this.button(ui, "music-shuffle", Icon.SHUFFLE, 45.0F, cy, 24.0F, mixed ? Look.WHITE : FAINT, Deck.allowed("toggling_shuffle"))) {
         Deck.shuffle(!mixed, this.app::refused);
      }

      String repeat = Deck.repeat();
      boolean again = !repeat.equals("off");
      if (this.button(ui, "music-repeat", Icon.REPEAT, Canvas.W - 45.0F, cy, 24.0F, again ? Look.WHITE : FAINT, Deck.allowed(again ? "toggling_repeat_track" : "toggling_repeat_context"))) {
         Deck.repeat(repeat.equals("off") ? "context" : repeat.equals("context") ? "track" : "off", this.app::refused);
      }

      if (mixed) {
         c.circle(45.0F, cy + 21.0F, 2.4F, Look.WHITE);
      }

      if (repeat.equals("track")) {
         c.centered(Face.BOLD, 11.5F, "1", Canvas.W - 45.0F, cy + 21.0F, Look.WHITE);
      } else if (again) {
         c.circle(Canvas.W - 45.0F, cy + 21.0F, 2.4F, Look.WHITE);
      }
   }

   private static boolean jump(Ui ui, String name, String text, float cx, float cy) {
      int id = Ui.id(name);
      boolean hit = ui.tap(id, cx - 24.0F, cy - 24.0F, 48.0F, 48.0F);
      ui.c.push();
      ui.c.scale(1.0F - ui.press(id) * 0.12F, cx, cy);
      ui.c.ring(cx, cy, 17.0F, 1.8F, 0.0F, 1.0F, SOFT);
      ui.c.centered(Face.BOLD, 12.5F, text, cx, cy, Look.WHITE);
      ui.c.pop();
      return hit;
   }

   /** Plus: noch nicht gemerkt. Haken: steht bei den Lieblingssongs. */
   private void like(Ui ui, Song s, Boolean on, float cx, float cy) {
      Canvas c = ui.c;
      int id = Ui.id("music-like");
      boolean hit = on != null && ui.tap(id, cx - 24.0F, cy - 24.0F, 48.0F, 48.0F);
      float t = ui.anim(id + 2, Boolean.TRUE.equals(on) ? 1.0F : 0.0F, 16.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.14F, cx, cy);
      c.ring(cx, cy, 14.0F, 2.0F, 0.0F, 1.0F, on == null ? 0x4DFFFFFF : Look.WHITE);
      c.circle(cx, cy, 14.0F * t, Look.WHITE);
      c.icon(t > 0.5F ? Icon.CHECK : Icon.PLUS, cx, cy, 17.0F, on == null ? 0x4DFFFFFF : t > 0.5F ? DARK : Look.WHITE);
      c.pop();
      if (hit) {
         this.app.like(s, !on);
      }
   }

   /** Lautstaerke des Geraets, auf dem es spielt; gesendet wird erst beim Loslassen. */
   private void level(Ui ui, Gear g, float y) {
      Canvas c = ui.c;
      float x = SIDE + 30.0F;
      float w = Canvas.W - 2.0F * x;
      int id = Ui.id("music-volume");
      float now = this.volume >= 0.0F ? this.volume : g.volume() / 100.0F;
      if (ui.drag(id, x - 12.0F, y - 20.0F, w + 24.0F, 40.0F)) {
         now = Math.max(0.0F, Math.min(1.0F, (ui.pointerX() - x) / w));
         this.volume = now;
      }

      if (ui.dropped(id) || ui.tappedOn(id)) {
         Deck.volume(Math.round(now * 100.0F), this.app::refused);
         this.volume = -1.0F;
      }

      c.icon(Icon.MUTE, SIDE + 8.0F, y, 17.0F, FAINT);
      c.icon(Icon.VOLUME, Canvas.W - SIDE - 8.0F, y, 17.0F, FAINT);
      float p = ui.press(id);
      c.rect(x, y - 2.0F - p, w, 4.0F + p * 2.0F, 2.0F + p, 0x3DFFFFFF);
      c.rect(x, y - 2.0F - p, Math.max(4.0F, w * now), 4.0F + p * 2.0F, 2.0F + p, 0xE6FFFFFF);
      c.circle(x + w * now, y, 6.5F + p * 2.0F, Look.WHITE);
   }

   /** Woher es kommt, und der Weg dorthin. */
   private void source(Ui ui, Song s, float cy) {
      Canvas c = ui.c;
      String link = MusicApp.link();
      float w = Type.width(Face.BOLD, 12.5F, link) + 32.0F;
      c.text(13.5F, Tx.t("Music from Spotify", "Musik von Spotify"), SIDE, cy + 4.8F, SOFT);
      if (outlined(ui, Ui.id("music-open"), link, Canvas.W - SIDE - w, cy - 16.0F, w, 32.0F, Look.WHITE)) {
         Spotify.open(s.uri(), s.link());
      }
   }

   static boolean outlined(Ui ui, int id, String label, float x, float y, float w, float h, int color) {
      boolean hit = ui.tap(id, x, y - 4.0F, w, h + 8.0F);
      ui.c.push();
      ui.c.scale(1.0F - ui.press(id) * 0.04F, x + w * 0.5F, y + h * 0.5F);
      ui.c.stroke(x, y, w, h, h * 0.5F, 1.2F, Look.alpha(color, 0.55F));
      ui.c.centered(Face.BOLD, 12.5F, label, x + w * 0.5F, y + h * 0.5F, color);
      ui.c.pop();
      return hit;
   }

   /** Kennzeichen fuer Lieder mit derber Sprache, so wie Spotify es verlangt. */
   static void explicit(Canvas c, float x, float base, int color) {
      c.rect(x, base - 12.5F, 15.0F, 15.0F, 3.5F, color);
      c.centered(Face.BOLD, 10.5F, "E", x + 7.5F, base - 5.0F, Look.dark ? 0xFF16171C : Look.WHITE);
   }

   /** Ohne Konto: was mit einem dazukaeme. */
   private void offer(Ui ui, float y) {
      Canvas c = ui.c;
      c.rect(16.0F, y, Canvas.W - 32.0F, 122.0F, 22.0F, 0x1FFFFFFF);
      c.stroke(16.0F, y, Canvas.W - 32.0F, 122.0F, 22.0F, 1.0F, 0x1FFFFFFF);
      boolean over = Spotify.trouble() != null && Spotify.trouble().code().equals("expired");
      c.bold(16.0F, over ? Tx.t("Your sign-in has ended", "Deine Anmeldung ist abgelaufen") : Tx.t("Connect your account", "Verbinde dein Konto"), 34.0F, y + 28.0F, Look.WHITE);
      c.text(
         13.5F,
         over ? Tx.t("Connect again, it takes a few seconds.", "Verbinde dich neu, das dauert nur Sekunden.") : Tx.t("For playlists, liked songs, albums and search.", "Für Playlists, Lieblingssongs, Alben und Suche."),
         34.0F,
         y + 49.0F,
         SOFT
      );
      if (ui.button(Ui.id("music-connect"), Tx.t("Connect Spotify", "Spotify verbinden"), 30.0F, y + 64.0F, Canvas.W - 60.0F, 44.0F, Ui.PRIMARY)) {
         this.app.connect();
      }
   }

   private void nothing(Ui ui, boolean full) {
      Canvas c = ui.c;
      Desk.State d = Desk.state();
      float size = 236.0F;
      float x = (Canvas.W - size) * 0.5F;
      art(c, null, x, 124.0F, size, 8.0F, Icon.NOTE);
      String title = Tx.t("Nothing is playing", "Gerade läuft nichts");
      String text;
      if (full) {
         text = Tx.t("Pick something from your library, or start a song in Spotify.", "Such dir etwas aus deiner Mediathek aus oder starte ein Lied in Spotify.");
      } else if (d == Desk.State.WAITING) {
         title = Tx.t("One moment", "Einen Moment");
         text = Tx.t("Looking for Spotify on this PC.", "Sucht Spotify auf diesem PC.");
      } else if (d == Desk.State.NEVER) {
         title = Tx.t("Connect your account", "Verbinde dein Konto");
         text = Tx.t("On this PC the phone can only see your music with your Spotify account.", "Auf diesem PC sieht das Handy deine Musik nur mit deinem Spotify-Konto.");
      } else if (d == Desk.State.IDLE) {
         text = Tx.t("Spotify is open. Start a song and it shows up here.", "Spotify ist offen. Starte ein Lied, dann siehst du es hier.");
      } else {
         title = Tx.t("Spotify is not open", "Spotify ist nicht offen");
         text = Tx.t("Open it on this PC and start a song. You can then control it from here.", "Öffne es auf diesem PC und starte ein Lied. Dann steuerst du es von hier.");
      }

      c.centered(Face.BOLD, 22.0F, title, Canvas.W * 0.5F, 402.0F, Look.WHITE);
      c.paragraph(Face.TEXT, 15.0F, text, 44.0F, 436.0F, Canvas.W - 88.0F, 21.0F, SOFT, true);
      String link = MusicApp.link();
      float w = Type.width(Face.BOLD, 12.5F, link) + 44.0F;
      if (outlined(ui, Ui.id("music-open"), link, (Canvas.W - w) * 0.5F, 494.0F, w, 40.0F, Look.WHITE)) {
         Spotify.open("", "");
      }

      if (!full) {
         this.offer(ui, 678.0F);
      }
   }

   // ------------------------------------------------------------ Die kleinen Player

   /** Schmaler Player unter einer Liste; ein Tipp oeffnet den grossen. */
   void strip(Ui ui, float y) {
      Deck.look(false);
      Now n = Deck.now();
      int id = Ui.id("music-strip");
      float up = ui.anim(id + 2, n == null ? 0.0F : 1.0F, 14.0F);
      if (up > 0.02F && n != null) {
         Canvas c = ui.c;
         float x = 14.0F;
         float w = Canvas.W - 28.0F;
         float h = 58.0F;
         y += (1.0F - up) * 20.0F;
         c.push();
         c.alpha(up);
         c.vertical(0.0F, y - 26.0F, Canvas.W, Canvas.H - y + 26.0F, 0.0F, Look.alpha(Look.bg(), 0.0F), Look.bg());
         boolean hit = ui.tap(id, x, y, w - 104.0F, h);
         ui.block(id + 4, x + w - 104.0F, y, 104.0F, h);
         c.shadow(x, y + 5.0F, w, h, 17.0F, 18.0F, Look.dark ? 0x80000000 : 0x2E101426);
         c.rect(x, y, w, h, 17.0F, Look.dark ? 0xFF20222D : Look.WHITE);
         c.stroke(x, y, w, h, 17.0F, 1.0F, Look.line());
         art(c, Deck.cover(128), x + 9.0F, y + 9.0F, 40.0F, 4.0F, Icon.NOTE);
         sliding(ui, Face.BOLD, 14.5F, title(n), x + 60.0F, y + 25.5F, w - 170.0F, Look.text());
         c.text(13.0F, Type.fit(Face.TEXT, 13.0F, n.ad() ? "Spotify" : n.song().artist(), w - 170.0F), x + 60.0F, y + 43.5F, Look.sub());
         if (this.button(ui, "music-strip-play", n.playing() ? Icon.PAUSE : Icon.PLAY, x + w - 76.0F, y + h * 0.5F, 27.0F, Look.text(), Deck.allowed(n.playing() ? "pausing" : "resuming"))) {
            this.app.toggle();
         }

         if (this.button(ui, "music-strip-next", Icon.NEXT, x + w - 32.0F, y + h * 0.5F, 25.0F, Look.text(), !n.ad() && Deck.allowed("skipping_next"))) {
            this.app.next();
         }

         if (n.song().ms() > 0L) {
            c.rect(x + 14.0F, y + h - 2.5F, w - 28.0F, 1.5F, 0.75F, Look.line());
            c.rect(x + 14.0F, y + h - 2.5F, (w - 28.0F) * n.position() / n.song().ms(), 1.5F, 0.75F, Look.text());
         }

         c.pop();
         if (hit) {
            this.app.stagelight();
         }
      }
   }

   /** Feld ausserhalb der App. @return false, wenn es nichts zu zeigen gibt */
   boolean card(Ui ui, float x, float y, float w, float h) {
      Deck.look(false);
      Now n = Deck.now();
      long t = System.currentTimeMillis();
      if (n == null || n.playing()) {
         this.pausedAt = 0L;
      } else if (this.pausedAt == 0L) {
         this.pausedAt = t;
      }

      if (n == null || !n.playing() && t - this.pausedAt > STAY) {
         return false;
      }

      Canvas c = ui.c;
      boolean was = Look.dark;
      Look.dark = true;
      int id = Ui.id("music-card");
      boolean hit = ui.tap(id, x, y, w, h);
      Phone.os.glass(x, y, w, h, 24.0F, 0.42F);
      art(c, Deck.cover(128), x + 14.0F, y + 14.0F, h - 28.0F, 4.0F, Icon.NOTE);
      float tx = x + h - 1.0F;
      float room = w - h - 15.0F;
      sliding(ui, Face.BOLD, 15.0F, title(n), tx, y + 28.0F, room - 28.0F, Look.WHITE);
      c.text(13.0F, Type.fit(Face.TEXT, 13.0F, n.ad() ? "Spotify" : n.song().artist(), room - 28.0F), tx, y + 46.0F, SOFT);
      if (n.playing()) {
         bars(ui, x + w - 35.0F, y + 26.0F, SOFT);
      }

      float cy = y + h - 24.0F;
      float cx = tx + room * 0.5F - 8.0F;
      if (this.button(ui, "music-card-previous", Icon.PREVIOUS, cx - 62.0F, cy, 25.0F, Look.WHITE, !n.ad() && Deck.allowed("skipping_prev"))) {
         this.app.previous();
         hit = false;
      }

      if (this.button(ui, "music-card-play", n.playing() ? Icon.PAUSE : Icon.PLAY, cx, cy, 29.0F, Look.WHITE, Deck.allowed(n.playing() ? "pausing" : "resuming"))) {
         this.app.toggle();
         hit = false;
      }

      if (this.button(ui, "music-card-next", Icon.NEXT, cx + 62.0F, cy, 25.0F, Look.WHITE, !n.ad() && Deck.allowed("skipping_next"))) {
         this.app.next();
         hit = false;
      }

      Look.dark = was;
      if (hit) {
         this.app.stagelight();
         Phone.os.open(this.app);
      }

      return true;
   }
}
