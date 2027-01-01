package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Phone;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.net.Cloud.No;
import com.vexor.phone.net.Deck;
import com.vexor.phone.net.Deck.Gear;
import com.vexor.phone.net.Deck.Now;
import com.vexor.phone.net.Disc;
import com.vexor.phone.net.Song;
import com.vexor.phone.net.Spotify;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;

/**
 * Musik: zeigt und steuert, was Spotify auf diesem PC spielt. Mit verbundenem Konto kommen Playlists, Alben, Lieblingssongs, Suche
 * und andere Geraete dazu. Der Ton kommt immer aus Spotify selbst, nie aus dem Handy.
 */
public final class MusicApp extends App implements Os.MiniPlayer {
   private static final int BAR = Ui.id("music-bar");
   /** So viel Platz brauchen die Leiste und der kleine Player unter jeder Liste. */
   static final float FLOOR = 176.0F;

   /** Eine Seite der App. */
   interface Page {
      void draw(Ui ui);
   }

   private enum Tab {
      NOW, LIBRARY, SEARCH, ME
   }

   private final Nav<Page> nav = new Nav<>(this::root);
   private final MusicNow player = new MusicNow(this);
   private final MusicConnect account = new MusicConnect(this);
   private MusicShelves shelves = new MusicShelves(this);
   private Tab tab = Tab.NOW;
   private int round;

   public MusicApp() {
      super("music");
   }

   @Override
   public String name() {
      return Tx.t("Music", "Musik");
   }

   @Override
   public String category() {
      return Tx.t("Music", "Musik");
   }

   @Override
   public String about() {
      return Tx.t(
         "See and control what Spotify plays on your PC while you play. Connect your own account for playlists, liked songs, albums and search.",
         "Sieh und steuere beim Spielen, was Spotify auf deinem PC spielt. Mit deinem eigenen Konto kommen Playlists, Lieblingssongs, Alben und die Suche dazu."
      );
   }

   /** Hat der Spieler die Erklaerung am Anfang gesehen? Vorher liest die App gar nichts. */
   private static boolean known() {
      return Data.flag(Data.section(Data.here, "spotify"), "seen", false);
   }

   static void begin() {
      Data.putHere("spotify", "seen", true);
   }

   @Override
   public void tick() {
      if (known()) {
         Deck.tick();
      }
   }

   private void check() {
      if (this.round != Spotify.round()) {
         // Verbunden oder getrennt: nichts vom vorigen Konto bleibt stehen.
         this.round = Spotify.round();
         this.nav.reset(this::root);
         this.shelves = new MusicShelves(this);
         this.tab = Spotify.in() ? Tab.LIBRARY : Tab.NOW;
         if (Spotify.in()) {
            Phone.os.ui.toast(Tx.t("Connected as " + Spotify.name(), "Verbunden als " + Spotify.name()));
         } else if (Spotify.trouble() != null && !Spotify.trouble().code().equals("expired")) {
            // Eine abgelaufene Anmeldung steht schon auf der Karte, vor deren Knopf der Hinweis sonst laege.
            Phone.os.ui.toast(Spotify.say(Spotify.trouble()));
         }
      }
   }

   // ------------------------------------------------------------ App

   @Override
   public void opened() {
      this.check();
      this.shelves.visit();
   }

   private boolean stage() {
      return known() && this.nav.depth() == 1 && this.tab == Tab.NOW;
   }

   @Override
   public boolean fullscreen() {
      return this.stage();
   }

   @Override
   public float toastBottom() {
      return !Spotify.in() ? 770.0F : this.tab == Tab.NOW || this.nav.depth() > 1 && Deck.now() == null ? 738.0F : 676.0F;
   }

   @Override
   public boolean back() {
      if (this.nav.top() == this.account.page && this.account.back()) {
         return true;
      }

      if (this.nav.pop()) {
         return true;
      }

      if (this.tab == Tab.SEARCH && this.shelves.clear()) {
         return true;
      }

      if (known() && this.tab != Tab.NOW) {
         this.tab = Tab.NOW;
         return true;
      }

      return false;
   }

   /** Leertaste und Pfeile steuern die Musik wie an jeder Tastatur. */
   @Override
   public boolean key(int scancode, boolean down) {
      Now n = Deck.now();
      if (!down || !known() || n == null || n.ad()) {
         return false;
      }

      switch (scancode) {
         case 44 -> this.toggle();
         case 79 -> this.next();
         case 80 -> this.previous();
         default -> {
            return false;
         }
      }

      return true;
   }

   @Override
   public void draw(Ui ui) {
      this.check();
      if (!known()) {
         this.account.hello(ui);
         return;
      }

      this.nav.draw(ui, p -> {
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         p.draw(ui);
      });
   }

   void open(Page page) {
      Phone.os.ui.focus(null);
      this.nav.push(page);
   }

   void close() {
      this.nav.pop();
   }

   /** Fuehrt durch das Verbinden mit dem eigenen Konto. */
   void connect() {
      if (this.nav.top() != this.account.page) {
         this.account.fresh();
         this.open(this.account.page);
      }
   }

   void show(Disc d) {
      this.open(new MusicDisc(this, d));
   }

   private void root(Ui ui) {
      if (!Spotify.in()) {
         this.player.draw(ui, false, null);
         return;
      }

      switch (this.tab) {
         case NOW -> this.player.draw(ui, true, this::bar);
         case LIBRARY -> this.shelves.library(ui);
         case SEARCH -> this.shelves.search(ui);
         case ME -> this.account.me(ui);
      }

      if (this.tab != Tab.NOW) {
         this.under(ui);
         this.bar(ui);
      }
   }

   /** Der kleine Player unter Listen und Alben. */
   void under(Ui ui) {
      if (ui.keyboard < 1.0F) {
         this.player.strip(ui, this.nav.depth() > 1 ? Canvas.H - 92.0F : Canvas.H - 161.0F);
      }
   }

   void stagelight() {
      this.nav.reset(this::root);
      this.tab = Tab.NOW;
   }

   private void bar(Ui ui) {
      Canvas c = ui.c;
      float hide = ui.anim(BAR + 2, ui.keyboard > 1.0F ? 1.0F : 0.0F, 18.0F);
      if (hide > 0.98F) {
         return;
      }

      float x = 34.0F;
      float w = Canvas.W - 68.0F;
      float h = 62.0F;
      float y = Canvas.H - 95.0F + hide * 120.0F;
      ui.block(BAR, x, y, w, h);
      c.shadow(x, y + 6.0F, w, h, 31.0F, 22.0F, Look.dark ? 0x99000000 : 0x33101426);
      c.rect(x, y, w, h, 31.0F, this.tab == Tab.NOW ? 0x33FFFFFF : Look.dark ? 0xFF1A1A1C : Look.WHITE);
      c.stroke(x, y, w, h, 31.0F, 1.0F, Look.line());
      Tab[] all = Tab.values();
      Icon[] icons = {Icon.NOTE, Icon.GRID, Icon.SEARCH, Icon.USER};
      float each = w / all.length;
      float cy = y + h * 0.5F;
      c.circle(x + (ui.anim(BAR + 4, this.tab.ordinal(), 18.0F) + 0.5F) * each, cy, 23.0F, Look.alpha(Look.text(), 0.14F));
      for (int i = 0; i < all.length; i++) {
         int id = Ui.id("music-tab", i);
         float cx = x + (i + 0.5F) * each;
         if (ui.tap(id, cx - each * 0.5F, y, each, h)) {
            this.go(all[i]);
         }

         c.push();
         c.scale(1.0F - ui.press(id) * 0.12F, cx, cy);
         c.icon(icons[i], cx, cy, 25.0F, this.tab == all[i] ? Look.text() : Look.sub());
         c.pop();
      }
   }

   private void go(Tab to) {
      Phone.os.ui.focus(null);
      if (this.tab == to) {
         if (to == Tab.LIBRARY) {
            this.shelves.top();
         } else if (to == Tab.SEARCH) {
            this.shelves.clear();
         }
      } else {
         this.tab = to;
         this.shelves.visit();
      }
   }

   // ------------------------------------------------------------ Steuern

   void toggle() {
      Deck.toggle(this::refused);
   }

   void next() {
      if (Deck.allowed("skipping_next")) {
         Deck.next(this::refused);
      }
   }

   void previous() {
      if (Deck.allowed("skipping_prev")) {
         Deck.previous(this::refused);
      }
   }

   void refused(No no) {
      this.refused(no, "", "");
   }

   /** Spotify will nicht: sagt, warum, und bietet an, was stattdessen geht. */
   void refused(No no, String uri, String link) {
      if (no.is("premium")) {
         Phone.os.ask(
            Modal.ask(
                  Tx.t("Only with Premium", "Nur mit Premium"),
                  Tx.t(
                     "Spotify only lets Premium members pick songs from other apps. Play, pause and skip work here without it, as long as Spotify runs on this PC.",
                     "Spotify lässt nur Mitglieder mit Premium aus anderen Apps Lieder aussuchen. Abspielen, Pause und Weiter gehen hier auch ohne, solange Spotify auf diesem PC läuft."
                  )
               )
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Open Spotify", "Spotify öffnen"), () -> Spotify.open(uri, link))
         );
      } else if (no.is("device")) {
         Phone.os.ask(
            Modal.ask(
                  Tx.t("Open Spotify first", "Öffne zuerst Spotify"),
                  Tx.t(
                     "The sound comes from Spotify itself. Open it on this PC or on another device, then pick your song again.",
                     "Der Ton kommt aus Spotify selbst. Öffne es auf diesem PC oder auf einem anderen Gerät und such dein Lied dann noch einmal aus."
                  )
               )
               .add(Tx.t("Cancel", "Abbrechen"), null)
               .add(Tx.t("Open Spotify", "Spotify öffnen"), () -> Spotify.open(uri, link))
         );
      } else {
         Phone.os.ui.toast(Spotify.say(no));
      }
   }

   void play(Disc d, Song from, boolean mixed) {
      Deck.play(d, from, mixed, no -> this.refused(no, from == null ? d.uri() : from.uri(), from == null ? d.link() : from.link()));
   }

   /** Alles, was man mit einem Lied machen kann; hier steht auch der volle Titel. */
   void more(Song s) {
      String text = s.artist() + (s.album().isEmpty() || s.album().equals(s.title()) ? "" : " · " + s.album());
      Modal m = Modal.sheet(s.title(), text.isBlank() ? " " : text);
      boolean mine = Spotify.in() && !s.uri().isEmpty() && !s.local();
      Now n = Deck.now();
      if (mine && s.playable() && !Spotify.free() && (n == null || !s.uri().equals(n.song().uri()))) {
         m.add(Tx.t("Add to queue", "Zur Warteschlange"), Icon.PLUS, false, () -> Deck.queue(s, no -> {
            if (no == null) {
               Phone.os.ui.toast(Tx.t("Added to queue", "In der Warteschlange"));
            } else {
               this.refused(no, s.uri(), s.link());
            }
         }));
      }

      if (mine && !s.episode()) {
         Boolean liked = Deck.liked(s);
         boolean on = liked == null || !liked;
         m.add(on ? Tx.t("Add to Liked Songs", "Zu Lieblingssongs hinzufügen") : Tx.t("Remove from Liked Songs", "Aus Lieblingssongs entfernen"), on ? Icon.HEART_LINE : Icon.HEART, false, () -> this.like(s, on));
      }

      if (mine && !s.albumId().isEmpty()) {
         m.add(Tx.t("Go to album", "Zum Album"), Icon.NOTE, false, () -> this.show(new Disc(false, s.albumId(), "spotify:album:" + s.albumId(), s.album(), s.artist(), s.small(), s.big(), "https://open.spotify.com/album/" + s.albumId(), -1, true)));
      }

      if (s.link().startsWith("https://")) {
         m.add(Tx.t("Send in a chat", "In einem Chat senden"), Icon.SEND, false, () -> Site.send(s.link()));
      }

      m.add(link(), Icon.ARROW_OUT, false, () -> Spotify.open(s.uri(), s.link()));
      Phone.os.ask(m);
   }

   void like(Song s, boolean on) {
      Deck.like(s, on, no -> Phone.os.ui.toast(
         no != null ? Spotify.say(no) : on ? Tx.t("Added to Liked Songs", "Zu Lieblingssongs hinzugefügt") : Tx.t("Removed from Liked Songs", "Aus Lieblingssongs entfernt")
      ));
   }

   /** Fragt, auf welchem Geraet die Musik spielen soll. */
   void devices() {
      Deck.gears((list, no) -> {
         if (no != null || list.isEmpty()) {
            this.refused(no == null ? new No("device") : no);
            return;
         }

         Modal m = Modal.sheet(Tx.t("Play on", "Abspielen auf"));
         for (Gear g : list.subList(0, Math.min(8, list.size()))) {
            m.add(g.name(), g.active() ? Icon.CHECK : g.computer() ? Icon.SCREEN : g.type().equalsIgnoreCase("smartphone") ? Icon.PHONE : Icon.VOLUME, false, () -> {
               if (g.closed()) {
                  this.refused(new No("restricted"));
               } else if (!g.active()) {
                  Deck.move(g, this::refused);
               }
            });
         }

         Phone.os.ask(m);
      });
   }

   /** So heisst der Weg zu Spotify, je nachdem ob es auf diesem PC ist. */
   static String link() {
      return Spotify.installed() ? Tx.t("OPEN SPOTIFY", "SPOTIFY ÖFFNEN") : Tx.t("GET SPOTIFY FREE", "SPOTIFY GRATIS HOLEN");
   }

   // ------------------------------------------------------------ Ausserhalb der App

   /** Feld in der heruntergezogenen Leiste und auf dem Sperrbildschirm. */
   @Override
   public boolean draw(Ui ui, float x, float y, float w, float h) {
      return known() && Phone.os.has(this) && this.player.card(ui, x, y, w, h);
   }

   /** Laeuft Musik, waehrend man etwas anderes tut, zeigt sie sich in der schwarzen Pille oben. */
   public final Os.Live pill = new Os.Live() {
      @Override
      public String app() {
         return MusicApp.this.id;
      }

      @Override
      public float width() {
         if (!known() || !Phone.os.has(MusicApp.this)) {
            return 0.0F;
         }

         Deck.look(false);
         Now n = Deck.now();
         return n != null && n.playing() ? 160.0F : 0.0F;
      }

      @Override
      public void draw(Ui ui, float x, float y, float w, float h) {
         Canvas c = ui.c;
         float cy = y + h * 0.5F;
         Tex t = Deck.cover(128);
         if (t != null) {
            MusicNow.art(c, t, x + 9.0F, cy - 11.0F, 22.0F, 4.0F);
         } else {
            c.icon(Icon.NOTE, x + 20.0F, cy, 17.0F, Look.WHITE);
         }

         MusicNow.bars(ui, x + w - 31.0F, cy, Look.WHITE);
      }
   };
}
