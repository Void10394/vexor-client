package com.vexor.phone.apps;

import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Disc;
import com.vexor.phone.net.Remote;
import com.vexor.phone.net.Shelf;
import com.vexor.phone.net.Song;
import com.vexor.phone.net.Spotify;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/** Die Seite eines Albums oder einer Playlist. */
final class MusicDisc implements MusicApp.Page {
   private static final float COVER = 188.0F;
   private final MusicApp app;
   private final Disc disc;
   private final Shelf<Song> songs;
   private final Scroll scroll = new Scroll();
   private float high = Canvas.H;

   MusicDisc(MusicApp app, Disc disc) {
      this.app = app;
      this.disc = disc;
      this.songs = disc.open() ? Shelf.songs(disc) : null;
   }

   @Override
   public void draw(Ui ui) {
      Canvas c = ui.c;
      Disc d = this.disc;
      if (this.songs != null) {
         this.songs.look();
      }

      ui.beginScroll(this.scroll, 0.0F, 0.0F, Canvas.W, Canvas.H, this.high);
      float x = (Canvas.W - COVER) * 0.5F;
      c.shadow(x, 118.0F, COVER, COVER, 8.0F, 26.0F, Look.dark ? 0x80000000 : 0x33101426);
      MusicNow.art(c, d.big().isEmpty() ? null : Remote.cover(d.big(), 640), x, 108.0F, COVER, 8.0F, Icon.NOTE);
      float y = 332.0F;
      y += c.paragraph(Face.BOLD, 22.0F, d.name(), 30.0F, y, Canvas.W - 60.0F, 27.0F, Look.text(), true);
      int n = this.songs != null && this.songs.total() >= 0 ? this.songs.total() : d.count();
      String what = d.list() ? "Playlist" : Tx.t("Album", "Album");
      String about = what + (d.by().isEmpty() ? "" : " · " + d.by()) + (n < 0 ? "" : " · " + MusicShelves.count(n));
      y += c.paragraph(Face.TEXT, 14.5F, about, 30.0F, y - 2.0F, Canvas.W - 60.0F, 20.0F, Look.sub(), true) + 6.0F;
      float w = (Canvas.W - 46.0F) * 0.5F;
      if (ui.button(Ui.id("disc-play"), Tx.t("Play", "Abspielen"), Icon.PLAY, 18.0F, y, w, 46.0F, Ui.SECONDARY, true)) {
         this.app.play(d, null, false);
      }

      if (ui.button(Ui.id("disc-mix"), Tx.t("Shuffle", "Zufall"), Icon.SHUFFLE, 28.0F + w, y, w, 46.0F, Ui.SECONDARY, true)) {
         this.app.play(new Disc(d.list(), d.id(), d.uri(), d.name(), d.by(), d.small(), d.big(), d.link(), n, d.open()), null, true);
      }

      y += 60.0F;
      if (this.songs == null) {
         y += c.paragraph(
            Face.TEXT,
            14.5F,
            Tx.t(
               "Spotify only shows other apps the songs of your own playlists. You can still play this one, or open it in Spotify.",
               "Spotify zeigt anderen Apps nur die Lieder deiner eigenen Playlists. Abspielen kannst du diese trotzdem, oder du öffnest sie in Spotify."
            ),
            34.0F,
            y + 18.0F,
            Canvas.W - 68.0F,
            21.0F,
            Look.sub(),
            true
         ) + 20.0F;
      } else if (this.songs.items.isEmpty()) {
         if (MusicShelves.waiting(ui, this.songs, y + 90.0F)) {
            c.centered(Face.TEXT, 15.0F, Tx.t("There is nothing in here yet.", "Hier ist noch nichts drin."), Canvas.W * 0.5F, y + 50.0F, Look.sub());
         }

         // Mit dem Knopf fuer einen neuen Versuch braucht es etwas mehr Platz.
         y += this.songs.trouble() == null ? 210.0F : 246.0F;
      } else {
         y = this.list(ui, y);
      }

      MusicShelves.onward(ui, y, d.uri(), d.link());
      this.high = y + 76.0F + 110.0F;
      ui.endScroll();
      if (this.songs != null && this.scroll.pos > this.high - Canvas.H - 900.0F) {
         this.songs.further();
      }

      float shown = Math.max(0.0F, Math.min(1.0F, (this.scroll.pos - 210.0F) / 50.0F));
      c.rect(0.0F, 0.0F, Canvas.W, 98.0F, 0.0F, Look.alpha(Look.bg(), 0.95F * Math.max(shown, Math.min(1.0F, this.scroll.pos / 40.0F))));
      if (shown > 0.0F) {
         c.push();
         c.alpha(shown);
         c.centered(Face.BOLD, 17.0F, Type.fit(Face.BOLD, 17.0F, d.name(), 230.0F), Canvas.W * 0.5F, 74.0F, Look.text());
         c.pop();
      }

      if (ui.iconButton(Ui.id("disc-back"), Icon.BACK, 26.0F, 74.0F, 24.0F, Look.text(), 0)) {
         this.app.close();
      }

      if (d.link().startsWith("https://") && ui.iconButton(Ui.id("disc-send"), Icon.SEND, Canvas.W - 32.0F, 74.0F, 22.0F, Look.text(), 0)) {
         Site.send(d.link());
      }

      this.app.under(ui);
   }

   private float list(Ui ui, float y) {
      Song play = null;
      Song more = null;
      for (int i = 0; i < this.songs.items.size(); i++) {
         if (ui.c.shows(0.0F, y, Canvas.W, MusicShelves.ROW)) {
            int hit = MusicShelves.song(ui, Ui.id("disc-song", i * 4), this.songs.items.get(i), this.disc.list() ? 0 : i + 1, y);
            play = hit == 1 ? this.songs.items.get(i) : play;
            more = hit == 2 ? this.songs.items.get(i) : more;
         }

         y += MusicShelves.ROW;
      }

      if (this.songs.loading()) {
         ui.spinner(Canvas.W * 0.5F, y + 26.0F, 11.0F, Look.sub());
         y += 52.0F;
      }

      if (more != null) {
         this.app.more(more);
      } else if (play != null) {
         if (play.playable()) {
            this.app.play(this.disc, play, false);
         } else {
            Phone.os.ui.toast(
               play.local()
                  ? Tx.t("This is a file on your PC. Only Spotify itself can play it.", "Das ist eine Datei auf deinem PC. Die spielt nur Spotify selbst.")
                  : Tx.t("This song is not available in your country.", "Dieses Lied gibt es in deinem Land nicht.")
            );
         }
      }

      return y;
   }
}
