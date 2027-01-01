package com.vexor.phone.apps;

import com.google.gson.JsonObject;
import com.vexor.phone.Data;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.net.Social;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import com.vexor.phone.web.Pane;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * TikToks, die Vexor-Spieler geteilt haben. Es laeuft der offizielle Player von TikTok, eingebettet in eine Seite des
 * Vexor-Servers; darunter steht, wer das Video geteilt hat, mit Herz und Kommentaren der Spieler. Der Player selbst bleibt frei.
 */
final class Players implements Leaf.Place, Pane.Owner {
   static final float TOP = 92.0F;
   private static final float LOW = 728.0F;
   private static final int SWIPE = Ui.id("players-swipe");
   private static final int BLACK = 0xFF000000;
   /** So lange braucht die Beruehrung, bis sie auf der Seite ankommt; erst danach darf ein Video mit Ton anfangen. */
   private static final long TOUCHED = 150_000_000L;
   private final String app;
   private final Consumer<Pane> outside;
   private final Runnable share;
   private final Nav<Leaf> nav = new Nav<>(this::videos);
   private final Comments comments = new Comments();
   private final Viewer viewer = new Viewer();
   private long owner = -1L;
   private Feed main;
   private Feed feed;
   private Item now;
   private int index;
   private Pane pane;
   /** Ab dann nimmt die Seite Befehle an; 0 = sie hat sich noch nicht gemeldet. */
   private long readyAt;
   /** Die Reihe, die sie zuletzt bekommen hat. */
   private String told = "";
   private String playing = "";
   private int error;
   private float dragged;
   private long draggedAt;
   private long wheeledAt;

   /**
    * @param outside nimmt ein Fenster auf, das der Player geoeffnet hat
    * @param share laesst den Spieler ein Video teilen
    */
   Players(String app, Consumer<Pane> outside, Runnable share) {
      this.app = app;
      this.outside = outside;
      this.share = share;
   }

   // ------------------------------------------------------------ Von aussen

   private void check() {
      if (this.owner != Social.me.id) {
         this.owner = Social.me.id;
         this.nav.reset(this::videos);
         this.comments.vanish();
         this.viewer.vanish();
         this.main = Feed.clips(null);
         this.feed = this.main;
         this.now = null;
         this.index = 0;
      }
   }

   /** Zeigt dieses Video und danach die anderen aus derselben Liste. */
   void show(Feed f, Item i) {
      this.check();
      this.feed = f;
      this.now = i;
      this.index = Math.max(0, f.items.indexOf(i));
      this.told = "";
      this.nav.reset(this::videos);
      this.comments.vanish();
      this.viewer.vanish();
   }

   /** Gerade geteilt: steht oben in der gemeinsamen Liste und laeuft gleich. */
   void added(Item i) {
      this.check();
      this.main.put(i);
      this.show(this.main.items.contains(i) ? this.main : Feed.of(i), i);
   }

   void visit() {
      this.check();
      this.main.visit();
   }

   /** Laeuft gerade ein Video, ohne dass eine andere Seite darueber liegt? */
   boolean dark() {
      return this.nav.depth() == 1 && this.now != null || this.viewer.shown();
   }

   boolean first() {
      return this.nav.depth() == 1;
   }

   /** Ist es eine andere Liste als die gemeinsame? Dann fuehrt ein Pfeil zurueck. */
   boolean aside() {
      return this.feed != this.main;
   }

   void vanish() {
      this.comments.vanish();
      this.viewer.vanish();
   }

   // ------------------------------------------------------------ Seiten

   @Override
   public void open(Leaf page) {
      this.comments.close();
      this.nav.push(page);
   }

   @Override
   public boolean back() {
      if (this.viewer.close() || this.comments.close() || this.nav.pop()) {
         return true;
      }

      if (this.aside()) {
         this.feed = this.main;
         this.now = null;
         this.index = 0;
         return true;
      }

      return false;
   }

   @Override
   public Comments comments() {
      return this.comments;
   }

   @Override
   public Viewer viewer() {
      return this.viewer;
   }

   boolean wheel(float steps) {
      if (this.viewer.wheel(steps)) {
         return true;
      }

      if (this.comments.shown() || !this.dark()) {
         return false;
      }

      long t = System.nanoTime();
      if (t - this.wheeledAt > 350_000_000L) {
         this.wheeledAt = t;
         this.go(this.index - (int)Math.signum(steps));
      }

      return true;
   }

   boolean page(int by, boolean again) {
      if (this.viewer.shown() || this.comments.shown() || !this.dark()) {
         return false;
      }

      long t = System.nanoTime();
      if (!again || t - this.wheeledAt > 600_000_000L) {
         this.wheeledAt = t;
         this.go(this.index + by);
      }

      return true;
   }

   boolean key(int scancode, boolean down) {
      if (!this.dark() || this.comments.shown() || scancode != 81 && scancode != 82) {
         return false;
      }

      if (down) {
         this.go(this.index + (scancode == 81 ? 1 : -1));
      }

      return true;
   }

   void draw(Ui ui, Consumer<Ui> head) {
      this.check();
      boolean was = ui.passive;
      ui.passive = was || this.viewer.shown() || this.comments.shown();
      this.nav.draw(ui, p -> {
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         p.draw(ui, this);
         if (this.nav.top() == p && this.first()) {
            head.accept(ui);
         }
      });
      ui.passive = was || this.viewer.shown();
      this.comments.draw(ui, who -> this.open(new ProfilePage(who)));
      ui.passive = was;
      this.viewer.draw(ui);
   }

   // ------------------------------------------------------------ Player

   @Override
   public String app() {
      return this.app;
   }

   @Override
   public void popup(Pane child) {
      this.outside.accept(child);
   }

   @Override
   public void over(Pane p) {
      p.close();
      if (p == this.pane) {
         this.pane = null;
      }
   }

   @Override
   public void heard(Pane p, JsonObject m) {
      if (p != this.pane) {
         return;
      }

      if (m.has("hello")) {
         // Ton gibt es im Browser erst, wenn jemand die Seite beruehrt hat. Noch ist sie leer, da trifft der Tipp nichts.
         p.tap(5.0F, 5.0F);
         this.readyAt = System.nanoTime() + TOUCHED;
         this.told = "";
         this.error = 0;
      } else {
         this.playing = Data.text(m, "id", "");
         int now = (int)Data.number(m, "error", 0L);
         if (now != 0 && now != this.error) {
            Data.LOG.info("[Vexor] Handy: TikToks Player meldet Fehler {} bei {}", now, this.playing);
         }

         this.error = now;
      }
   }

   private void send(String js) {
      if (this.pane != null && this.readyAt != 0L) {
         this.pane.script(js, null);
      }
   }

   private void go(int to) {
      List<Item> all = this.feed.items;
      if (all.isEmpty()) {
         return;
      }

      to = Math.max(0, Math.min(all.size() - 1, to));
      if (to != this.index || this.dragged != 0.0F) {
         this.index = to;
         this.now = all.get(to);
         this.dragged = 0.0F;
         this.send("vexor.go(" + to + ",true)");
      }
   }

   /** Sagt der Seite, welche Videos an der Reihe sind; nur wenn sich daran etwas geaendert hat. */
   private void tell() {
      if (this.readyAt == 0L || System.nanoTime() < this.readyAt) {
         return;
      }

      StringBuilder s = new StringBuilder("vexor.list([");
      for (Item i : this.feed.items) {
         s.append('\'').append(i.video.replaceAll("\\D", "")).append("',");
      }

      s.append("]);vexor.go(").append(this.index).append(",false)");
      String all = s.toString();
      // Beim Blaettern aendert sich nur die Zahl am Ende; das hat die Seite schon erfahren.
      String list = all.substring(0, all.indexOf(';'));
      if (!list.equals(this.told)) {
         this.told = list;
         this.send(all);
      }
   }

   private void videos(Ui ui, Leaf.Place place) {
      Canvas c = ui.c;
      if (Parts.gate(ui, 400.0F, Tx.t("With your Vexor account you can watch what other players share, and share your own favorites.", "Mit deinem Vexor-Konto siehst du, was andere Spieler teilen, und teilst selbst deine Lieblinge."))) {
         this.now = null;
         return;
      }

      this.feed.look();
      List<Item> all = this.feed.items;
      if (all.isEmpty()) {
         this.now = null;
         if (PostList.waiting(ui, this.feed, 400.0F)) {
            this.nothing(ui);
         }

         return;
      }

      int at = all.indexOf(this.now);
      if (at < 0) {
         // Geloescht oder noch nie gesetzt: weiter mit dem, was jetzt an dieser Stelle steht.
         at = Math.min(this.index, all.size() - 1);
      }

      this.index = at;
      this.now = all.get(at);
      if (this.feed.more() && at > all.size() - 6) {
         this.feed.further();
      }

      c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, BLACK);
      if (this.pane == null) {
         this.pane = new Pane(this, Cloud.page("/player"), true).ground(BLACK);
         this.readyAt = 0L;
      }

      if (this.pane.show(ui, 0.0F, TOP, Canvas.W, LOW - TOP)) {
         this.tell();
         this.finger(ui, all.size());
         if (this.covered()) {
            this.broken(ui);
         }
      }

      this.panel(ui, this.now);
   }

   /** Liegt unsere Meldung ueber dem Video? */
   private boolean covered() {
      return this.error != 0 && this.playing.equals(this.now.video);
   }

   private void finger(Ui ui, int count) {
      boolean held = ui.drag(SWIPE, 0.0F, TOP, Canvas.W, LOW - TOP);
      if (held && ui.dragging()) {
         float way = ui.dragY();
         // Vor dem ersten und nach dem letzten gibt es nichts: der Finger zieht nur ein wenig.
         way = this.index == 0 && way > 0.0F || this.index == count - 1 && way < 0.0F ? way * 0.3F : way;
         long t = System.nanoTime();
         if (t - this.draggedAt > 12_000_000L && Math.abs(way - this.dragged) > 0.5F) {
            this.draggedAt = t;
            this.dragged = way;
            this.send(String.format(Locale.ROOT, "vexor.drag(%.1f)", way));
         }
      } else if (ui.dropped(SWIPE) && !ui.tappedOn(SWIPE)) {
         float way = ui.dragY();
         float speed = ui.dropSpeedY();
         boolean far = Math.abs(way) > (LOW - TOP) * 0.22F || Math.abs(way) > 24.0F && Math.abs(speed) > 450.0F && speed * way > 0.0F;
         if (this.dragged == 0.0F) {
            this.dragged = way;
         }

         this.go(this.index + (far ? way < 0.0F ? 1 : -1 : 0));
      } else if (ui.tappedOn(SWIPE) && !this.covered()) {
         // Unter der Meldung wuerde ein Tipp etwas treffen, was der Spieler nicht sieht.
         float x = ui.pointerX();
         float y = ui.pointerY() - TOP;
         this.send(String.format(Locale.ROOT, "vexor.tap(%.1f,%.1f)", x, y));
         this.pane.tap(x, y);
      } else if (!held && this.dragged != 0.0F) {
         // Mitten im Wischen weggesteckt: zurueck an den Platz.
         this.go(this.index);
      }
   }

   private void broken(Ui ui) {
      Canvas c = ui.c;
      float cy = (TOP + LOW) * 0.5F;
      boolean gone = this.error > 1000 && this.error < 2000;
      c.rect(0.0F, TOP, Canvas.W, LOW - TOP, 0.0F, BLACK);
      c.circle(Canvas.W * 0.5F, cy - 74.0F, 36.0F, 0x1FFFFFFF);
      c.icon(gone ? Icon.EYE_OFF : Icon.OFFLINE, Canvas.W * 0.5F, cy - 74.0F, 32.0F, Look.WHITE);
      String title = gone ? Tx.t("This video isn't available", "Dieses Video ist nicht verfügbar") : this.error == 2005 ? Tx.t("TikTok is busy", "TikTok ist gerade überlastet") : Tx.t("The video doesn't load", "Das Video lädt nicht");
      String text = gone
         ? Tx.t("It was deleted, is private or may only be shown on TikTok itself.", "Es wurde gelöscht, ist privat oder darf nur bei TikTok selbst gezeigt werden.")
         : this.error == 2005 ? Tx.t("Too many videos at once. Wait a moment and try again.", "Zu viele Videos auf einmal. Warte kurz und versuch es noch einmal.") : Tx.t("Check your internet connection and try again.", "Prüfe deine Internetverbindung und versuch es noch einmal.");
      c.centered(Face.BOLD, 18.0F, title, Canvas.W * 0.5F, cy - 12.0F, Look.WHITE);
      c.paragraph(Face.TEXT, 14.0F, text, 48.0F, cy + 18.0F, Canvas.W - 96.0F, 20.0F, 0xB3FFFFFF, true);
      if (gone) {
         if (ProfilePage.pink(ui, Ui.id("players-there"), Tx.t("Open on TikTok", "Bei TikTok öffnen"), null, 95.0F, cy + 78.0F, 200.0F)) {
            PhoneApps.CLIPS.visit(Deeds.link(this.now));
         }
      } else if (ProfilePage.pink(ui, Ui.id("players-again"), Tx.t("Try again", "Noch einmal"), Icon.REPEAT, 105.0F, cy + 78.0F, 180.0F)) {
         this.error = 0;
         this.send("vexor.go(" + this.index + ",false)");
      }
   }

   /** Wer es geteilt hat und was die anderen Spieler dazu sagen. */
   private void panel(Ui ui, Item i) {
      Canvas c = ui.c;
      float cy = LOW + 45.0F;
      i.look();
      c.vertical(0.0F, LOW, Canvas.W, Canvas.H - LOW, 0.0F, 0xFF14151C, BLACK);
      c.rect(0.0F, LOW, Canvas.W, 0.75F, 0.0F, 0x26FFFFFF);
      int id = Ui.id("players-who");
      if (ui.tap(id, 0.0F, LOW + 6.0F, 196.0F, 78.0F)) {
         this.open(new ProfilePage(i.who));
      }

      c.push();
      c.alpha(1.0F - ui.press(id) * 0.35F);
      Parts.face(c, i.who, 14.0F, cy - 21.0F, 42.0F, 0xFF101117);
      Parts.name(c, i.who, 15.0F, 66.0F, cy - 3.0F, 126.0F, Look.WHITE);
      c.text(12.0F, Type.fit(Face.TEXT, 12.0F, Tx.t("shared · ", "geteilt · ") + Tx.ago(i.at), 126.0F), 66.0F, cy + 14.0F, 0xA6FFFFFF);
      c.pop();
      Deeds.columns(ui, i, Canvas.W - 28.0F, cy, this.comments);
   }

   private void nothing(Ui ui) {
      ui.empty(
         Icon.PLAY,
         Tx.t("No videos yet", "Noch keine Videos"),
         Tx.t("Players show each other their favorite TikToks here. Share the first one!", "Hier zeigen sich Spieler ihre liebsten TikToks. Teile das erste!"),
         360.0F,
         Deeds.PINK
      );
      if (ProfilePage.pink(ui, Ui.id("players-share"), Tx.t("Share a video", "Video teilen"), Icon.PLUS, 95.0F, 450.0F, 200.0F)) {
         this.share.run();
      }
   }
}
