package com.vexor.phone.apps;

import com.vexor.phone.Data;
import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.PhoneApps;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Tex;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.net.Cloud;
import com.vexor.phone.net.Feed;
import com.vexor.phone.net.Feed.Event;
import com.vexor.phone.net.Feed.Item;
import com.vexor.phone.net.Person;
import com.vexor.phone.net.Remote;
import com.vexor.phone.net.Social;
import com.vexor.phone.net.Social.Push;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Modal;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Note;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.nio.file.Path;
import java.util.List;

/** Fotos der Vexor-Spieler: ansehen, Herz geben, kommentieren, teilen. Hier zeigen Spieler nur, was sie selbst hochladen. */
public final class InstaApp extends App implements Leaf.Place {
   private static final int BAR = Ui.id("insta-bar");
   private static final float FLOOR = 122.0F;

   private enum Tab {
      HOME, SEARCH, NEWS, ME
   }

   private final Nav<Leaf> nav = new Nav<>(this::root);
   private final Comments comments = new Comments();
   private final Viewer viewer = new Viewer();
   private final Finder finder = new Finder("insta", null).plain();
   private final Scroll found = new Scroll();
   private final Scroll tiles = new Scroll();
   private final Scroll newsScroll = new Scroll();
   private Tab tab = Tab.HOME;
   private PostList home;
   private Feed all;
   private ProfilePage mine;
   private List<Event> news;
   private boolean newsLoading;
   private long newsAt;
   private float foundHigh = 400.0F;
   /** Fuer dieses Konto gilt, was gerade zu sehen ist. */
   private long owner = -1L;

   public InstaApp() {
      super("insta");
      PhotosApp.TARGETS.add(new PhotosApp.Target("insta", Icon.HEART, "Share on Instacraft", "Auf Instacraft teilen", this::compose));
      Social.LISTENERS.add(this::heard);
   }

   @Override
   public String name() {
      return "Instacraft";
   }

   @Override
   public String category() {
      return Tx.t("Photos & friends", "Fotos und Freunde");
   }

   @Override
   public String about() {
      return Tx.t(
         "Show others what you built and found. Give hearts, comment and follow players from any server.",
         "Zeig anderen, was du gebaut und gefunden hast. Gib Herzen, kommentiere und folge Spielern von jedem Server."
      );
   }

   @Override
   public int badge() {
      return Social.news;
   }

   @Override
   public boolean fullscreen() {
      return this.viewer.shown();
   }

   @Override
   public float toastBottom() {
      return 736.0F;
   }

   // ------------------------------------------------------------ Von aussen

   private void check() {
      if (this.owner != Social.me.id) {
         // An- oder abgemeldet: nichts vom vorigen Konto bleibt stehen.
         this.owner = Social.me.id;
         this.nav.reset(this::root);
         this.comments.vanish();
         this.viewer.vanish();
         this.finder.clear();
         this.tab = Tab.HOME;
         this.home = new PostList(Feed.posts("home", null), null);
         this.all = Feed.posts("new", null);
         this.mine = null;
         this.news = null;
         this.newsAt = 0L;
      }
   }

   /** Oeffnet die Seite eines Spielers. */
   public void show(Person p) {
      this.lay(new ProfilePage(p));
   }

   /** Oeffnet ein einzelnes Bild, zum Beispiel aus einem Gespraech. */
   public void show(long post) {
      Feed.get(Feed.POST, post, i -> {
         if (i != null) {
            this.lay(new PostsPage(Tx.t("Picture", "Bild"), Feed.of(i), null));
         }
      });
   }

   private void lay(Leaf page) {
      this.check();
      this.comments.vanish();
      this.viewer.vanish();
      if (Phone.os.showing(this.id)) {
         this.nav.push(page);
      } else {
         this.nav.reset(this::root);
         this.nav.lay(page);
         Phone.os.open(this);
      }
   }

   /** Fragt, woher das neue Bild kommt. */
   void add() {
      Phone.os.ask(
         Modal.sheet(Tx.t("New picture", "Neues Bild"))
            .add(Tx.t("From Photos", "Aus „Fotos“"), Icon.IMAGE, false, () -> PhoneApps.PHOTOS.pick(this.id, this::compose))
            .add(Tx.t("Open camera", "Kamera öffnen"), Icon.CAMERA, false, () -> Phone.os.open("camera"))
            .add(Tx.t("From this PC", "Von diesem PC"), Icon.FOLDER, false, () -> Pick.choose(this::compose))
      );
   }

   private void compose(Path file) {
      this.lay(new ComposePage(file, i -> {
         this.home.feed.put(i);
         this.all.put(i);
         if (this.mine != null) {
            this.mine.profile().posts.put(i);
            this.mine.profile().refresh();
         }

         this.nav.reset(this::root);
         this.tab = Tab.HOME;
         this.home.scroll.top();
         Phone.os.ui.toast(Tx.t("Shared on Instacraft", "Auf Instacraft geteilt"));
      }));
   }

   @Override
   public boolean drop(List<Path> files) {
      List<Path> good = Cloud.online() && this.nav.depth() == 1 ? Pick.pictures(files) : List.of();
      if (!good.isEmpty()) {
         this.compose(good.get(0));
      }

      return !good.isEmpty();
   }

   /** Meldung vom Server: jemand hat etwas mit mir zu tun gehabt oder etwas Neues gezeigt. */
   private void heard(Push p) {
      Person who = Social.person(p.data().get("who"));
      if (who == null) {
         return;
      }

      long item = Data.number(p.data(), "item", 0L);
      if (p.kind().equals("post")) {
         long id = Data.number(p.data(), "id", 0L);
         if (Phone.os.has(this)) {
            Phone.os.notify(new Note(this.id, "post-" + who.id, who.name, Tx.t("shared a new picture", "hat ein neues Bild geteilt"), who::face, () -> this.show(id)));
         }
      } else if (p.kind().equals("news")) {
         int kind = (int)Data.number(p.data(), "kind", 0L);
         Social.news++;
         this.newsAt = 0L;
         if (kind == 1 || kind == 2 || kind == 4 || kind == 5) {
            Feed.changed(kind < 3 ? Feed.POST : Feed.CLIP, item, kind == 2 || kind == 5);
         }

         App to = kind == 4 || kind == 5 ? PhoneApps.CLIPS : this;
         // Neue Freunde meldet schon die App „Nachrichten".
         if (kind != 7 && Phone.os.has(to) && !(this.tab == Tab.NEWS && Phone.os.showing(this.id))) {
            Phone.os.notify(new Note(to.id, "news-" + kind + "-" + item + "-" + who.id, who.name, Feed.told(kind), who::face, () -> this.follow(kind, item, who)));
         }
      }
   }

   private void follow(int kind, long item, Person who) {
      switch (kind) {
         case 1, 2 -> this.show(item);
         case 4, 5 -> PhoneApps.CLIPS.show(item);
         default -> this.show(who);
      }
   }

   // ------------------------------------------------------------ App

   @Override
   public void opened() {
      this.check();
      this.home.feed.visit();
      this.all.visit();
   }

   @Override
   public void closed() {
      this.viewer.vanish();
      this.comments.vanish();
   }

   @Override
   public void open(Leaf page) {
      this.comments.close();
      this.nav.push(page);
   }

   @Override
   public Comments comments() {
      return this.comments;
   }

   @Override
   public Viewer viewer() {
      return this.viewer;
   }

   @Override
   public boolean back() {
      if (this.viewer.close() || this.comments.close()) {
         return true;
      }

      if (this.nav.top() instanceof ComposePage p && p.busy()) {
         return true;
      }

      if (this.nav.pop()) {
         return true;
      }

      if (this.tab == Tab.SEARCH && this.finder.active()) {
         this.finder.clear();
         return true;
      }

      if (this.tab != Tab.HOME && this.owner > 0L) {
         this.tab = Tab.HOME;
         return true;
      }

      return false;
   }

   @Override
   public boolean wheel(float steps) {
      if (this.viewer.wheel(steps)) {
         return true;
      }

      if (this.nav.top() instanceof ComposePage p) {
         p.wheel(steps);
         return true;
      }

      return false;
   }

   @Override
   public boolean page(int by, boolean again) {
      if (this.viewer.shown() || this.comments.shown()) {
         return false;
      }

      return this.nav.top() instanceof PostsPage p ? p.page(by) : this.nav.depth() == 1 && this.tab == Tab.HOME && this.home != null && this.home.page(by);
   }

   @Override
   public boolean feed() {
      return true;
   }

   @Override
   public void draw(Ui ui) {
      this.check();
      boolean was = ui.passive;
      ui.passive = was || this.viewer.shown() || this.comments.shown();
      this.nav.draw(ui, p -> {
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         p.draw(ui, this);
      });
      ui.passive = was || this.viewer.shown();
      this.comments.draw(ui, who -> this.open(new ProfilePage(who)));
      ui.passive = was;
      this.viewer.draw(ui);
   }

   // ------------------------------------------------------------ Reiter

   private void root(Ui ui, Leaf.Place place) {
      Canvas c = ui.c;
      if (Parts.gate(ui, 400.0F, Tx.t("With your Vexor account you can share your pictures, like others and comment on them.", "Mit deinem Vexor-Konto teilst du deine Bilder, verteilst Herzen und schreibst Kommentare."))) {
         this.mark(c);
         return;
      }

      switch (this.tab) {
         case HOME -> this.home(ui);
         case SEARCH -> this.search(ui);
         case NEWS -> this.news(ui);
         case ME -> {
            if (this.mine == null) {
               this.mine = new ProfilePage(Social.myself(), true);
            }

            this.mine.draw(ui, this);
         }
      }

      this.bar(ui);
   }

   /** Name und Zeichen der App oben links. */
   private void mark(Canvas c) {
      this.icon(c, 18.0F, 55.0F, 36.0F);
      c.bold(26.0F, this.name(), 64.0F, 82.5F, Look.text());
   }

   private void home(Ui ui) {
      Canvas c = ui.c;
      float top = 102.0F;
      if (!this.home.draw(ui, this, top, FLOOR)) {
         ui.empty(
            Icon.IMAGE,
            Tx.t("Nothing here yet", "Hier ist noch nichts"),
            Tx.t("Pictures from friends and players you follow show up here.", "Hier siehst du Bilder von Freunden und von Spielern, denen du folgst."),
            320.0F,
            Deeds.PINK
         );
         if (ProfilePage.pink(ui, Ui.id("insta-look"), Tx.t("Look around", "Umsehen"), Icon.SEARCH, 95.0F, 410.0F, 200.0F)) {
            this.go(Tab.SEARCH);
         }
      }

      c.rect(0.0F, 0.0F, Canvas.W, top, 0.0F, Look.alpha(Look.bg(), 0.95F));
      this.mark(c);
      if (!this.home.feed.items.isEmpty()) {
         Parts.offline(ui, top);
      }
   }

   private void search(Ui ui) {
      Canvas c = ui.c;
      float top = 164.0F;
      if (this.finder.active()) {
         ui.beginScroll(this.found, 0.0F, top, Canvas.W, Canvas.H - top - ui.keyboard, this.foundHigh + 60.0F);
         this.foundHigh = this.finder.results(ui, 0.0F, p -> {
            ui.focus(null);
            this.open(new ProfilePage(p));
         });
         ui.endScroll();
      } else {
         this.all.look();
         if (!this.all.items.isEmpty()) {
            ui.beginScroll(this.tiles, 0.0F, top, Canvas.W, Canvas.H - top, Tiles.high(this.all) + FLOOR);
            Item hit = Tiles.draw(ui, "all", this.all, 0.0F);
            ui.endScroll();
            if (hit != null) {
               this.open(new PostsPage(Tx.t("New from everyone", "Neu von allen"), this.all, hit));
            }
         } else if (PostList.waiting(ui, this.all, 400.0F)) {
            ui.empty(Icon.CAMERA, Tx.t("Be the first", "Sei der Erste"), Tx.t("Nobody has shared a picture yet.", "Noch hat niemand ein Bild geteilt."), 360.0F, Deeds.PINK);
         }
      }

      c.rect(0.0F, 0.0F, Canvas.W, top - 8.0F, 0.0F, Look.alpha(Look.bg(), 0.95F));
      c.bold(30.0F, Tx.t("Explore", "Entdecken"), 18.0F, 88.0F, Look.text());
      this.finder.draw(ui, 104.0F);
   }

   // ------------------------------------------------------------ Neuigkeiten

   private void loadNews() {
      long now = System.currentTimeMillis();
      if (this.newsLoading || !Cloud.online() || now - this.newsAt < 60_000L) {
         return;
      }

      this.newsLoading = true;
      this.newsAt = now;
      Feed.news(l -> {
         this.newsLoading = false;
         if (l != null) {
            this.news = l;
         } else {
            // In fuenf Sekunden noch einmal.
            this.newsAt -= 55_000L;
         }
      });
   }

   private void news(Ui ui) {
      Canvas c = ui.c;
      this.loadNews();
      float top = 102.0F;
      if (this.news == null) {
         Parts.loading(ui, 380.0F);
      } else if (this.news.isEmpty()) {
         ui.empty(
            Icon.HEART,
            Tx.t("Nothing new yet", "Noch nichts Neues"),
            Tx.t("Hearts, comments and new followers show up here.", "Hier siehst du Herzen, Kommentare und neue Follower."),
            360.0F,
            Deeds.PINK
         );
      } else {
         ui.beginScroll(this.newsScroll, 0.0F, top, Canvas.W, Canvas.H - top, this.news.size() * 66.0F + FLOOR);
         float y = 4.0F;
         for (Event e : this.news) {
            if (c.shows(0.0F, y, Canvas.W, 66.0F)) {
               this.event(ui, e, y);
            }

            y += 66.0F;
         }

         ui.endScroll();
      }

      c.rect(0.0F, 0.0F, Canvas.W, top, 0.0F, Look.alpha(Look.bg(), 0.95F));
      c.bold(30.0F, Tx.t("Activity", "Aktivität"), 18.0F, 88.0F, Look.text());
   }

   private void event(Ui ui, Event e, float y) {
      Canvas c = ui.c;
      int id = Ui.id("news", (int)e.id());
      if (ui.tap(id, 0.0F, y, Canvas.W, 66.0F)) {
         this.follow(e.kind(), e.item(), e.who());
      }

      float press = ui.press(id);
      if (e.fresh() || press > 0.01F) {
         c.rect(8.0F, y + 2.0F, Canvas.W - 16.0F, 62.0F, 18.0F, e.fresh() ? Look.alpha(Deeds.PINK, 0.1F + press * 0.08F) : Look.alpha(Look.dark ? 0xFFFFFFFF : 0xFF000000, press * 0.07F));
      }

      Parts.face(c, e.who(), 18.0F, y + 11.0F, 44.0F, Look.bg());
      Tex t = e.media().isEmpty() ? null : Remote.photo(e.media(), 400);
      float room = Canvas.W - 76.0F - (e.media().isEmpty() ? 22.0F : 78.0F);
      Parts.name(c, e.who(), 15.0F, 76.0F, y + 29.0F, room, Look.text());
      String when = " · " + Tx.ago(e.at());
      float ww = Type.width(Face.TEXT, 13.5F, when);
      float w = c.text(13.5F, Type.fit(Face.TEXT, 13.5F, e.text(), room - ww), 76.0F, y + 48.0F, Look.sub());
      c.text(13.5F, when, 76.0F + w, y + 48.0F, Look.faint());
      if (!e.media().isEmpty()) {
         c.rect(Canvas.W - 64.0F, y + 10.0F, 46.0F, 46.0F, 12.0F, Look.raised());
         if (t != null) {
            c.cover(t, Canvas.W - 64.0F, y + 10.0F, 46.0F, 46.0F, 12.0F, true);
         }
      } else if (e.kind() == 4 || e.kind() == 5) {
         c.icon(Icon.PLAY, Canvas.W - 36.0F, y + 33.0F, 19.0F, Look.faint());
      }
   }

   // ------------------------------------------------------------ Leiste unten

   private void go(Tab to) {
      Phone.os.ui.focus(null);
      if (this.tab != to) {
         this.tab = to;
         if (to == Tab.ME && this.mine != null) {
            this.mine.visit();
         }

         return;
      }

      // Noch einmal auf denselben Reiter: nach oben und nachsehen, ob es etwas Neues gibt.
      switch (to) {
         case HOME -> {
            this.home.scroll.to(0.0F);
            this.home.feed.refresh();
         }
         case SEARCH -> {
            this.finder.clear();
            this.tiles.to(0.0F);
            this.all.refresh();
         }
         case NEWS -> this.newsScroll.to(0.0F);
         case ME -> this.mine.visit();
      }
   }

   private void bar(Ui ui) {
      Canvas c = ui.c;
      float hide = ui.anim(BAR + 2, ui.keyboard > 1.0F ? 1.0F : 0.0F, 18.0F);
      if (hide > 0.98F) {
         return;
      }

      float x = 18.0F;
      float w = Canvas.W - 36.0F;
      float h = 62.0F;
      float y = Canvas.H - 95.0F + hide * 120.0F;
      c.vertical(0.0F, y - 40.0F, Canvas.W, Canvas.H - y + 40.0F, 0.0F, Look.alpha(Look.bg(), 0.0F), Look.bg());
      ui.block(BAR, x, y, w, h);
      c.shadow(x, y + 6.0F, w, h, 31.0F, 22.0F, Look.dark ? 0x99000000 : 0x33101426);
      c.rect(x, y, w, h, 31.0F, Look.dark ? 0xFF1A1A1C : Look.WHITE);
      c.stroke(x, y, w, h, 31.0F, 1.0F, Look.line());
      float each = w / 5.0F;
      float cy = y + h * 0.5F;
      int now = this.tab.ordinal() + (this.tab.ordinal() > 1 ? 1 : 0);
      c.circle(x + (ui.anim(BAR + 4, now, 18.0F) + 0.5F) * each, cy, 23.0F, Look.alpha(Deeds.PINK, 0.17F));
      this.slot(ui, 0, Tab.HOME, Icon.HOME, x, each, cy);
      this.slot(ui, 1, Tab.SEARCH, Icon.SEARCH, x, each, cy);
      this.slot(ui, 3, Tab.NEWS, this.tab == Tab.NEWS ? Icon.HEART : Icon.HEART_LINE, x, each, cy);
      this.slot(ui, 4, Tab.ME, null, x, each, cy);
      ui.badge(Social.news, x + 3.5F * each + 14.0F, cy - 14.0F);
      int id = Ui.id("insta-new");
      float cx = x + 2.5F * each;
      boolean hit = ui.tap(id, cx - each * 0.5F, y, each, h);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.1F, cx, cy);
      c.rect(cx - 23.0F, cy - 23.0F, 46.0F, 46.0F, 14.0F, 0xFFE1455F);
      c.icon(Icon.PLUS, cx, cy, 25.0F, Look.WHITE);
      c.pop();
      if (hit) {
         this.add();
      }
   }

   private void slot(Ui ui, int place, Tab to, Icon icon, float x, float each, float cy) {
      Canvas c = ui.c;
      int id = Ui.id("insta-tab", place);
      float cx = x + (place + 0.5F) * each;
      if (ui.tap(id, cx - each * 0.5F, cy - 31.0F, each, 62.0F)) {
         this.go(to);
      }

      boolean on = this.tab == to;
      c.push();
      c.scale(1.0F - ui.press(id) * 0.12F, cx, cy);
      if (icon != null) {
         c.icon(icon, cx, cy, 25.0F, on ? Deeds.PINK : Look.sub());
      } else {
         c.face(Me.texture(Me.skin()), cx - 14.0F, cy - 14.0F, 28.0F, 9.0F);
      }

      c.pop();
   }
}
