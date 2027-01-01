package com.vexor.phone.apps;

import com.vexor.phone.Me;
import com.vexor.phone.Phone;
import com.vexor.phone.Prefs;
import com.vexor.phone.audio.Sounds;
import com.vexor.phone.gfx.Canvas;
import com.vexor.phone.gfx.Icon;
import com.vexor.phone.gfx.Type;
import com.vexor.phone.gfx.Type.Face;
import com.vexor.phone.ui.App;
import com.vexor.phone.ui.Look;
import com.vexor.phone.ui.Nav;
import com.vexor.phone.ui.Os;
import com.vexor.phone.ui.Scroll;
import com.vexor.phone.ui.Tx;
import com.vexor.phone.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/** App Store: holt Apps auf die Startseite oder nimmt sie wieder herunter. Die Apps selbst stecken schon im Client. */
public final class StoreApp extends App {
   private static final class Page {
      final App app;
      final Scroll scroll = new Scroll();

      Page(App app) {
         this.app = app;
      }
   }

   private final Nav<Page> nav = new Nav<>(new Page(null));

   public StoreApp() {
      super("store");
   }

   @Override
   public String name() {
      return "App Store";
   }

   @Override
   public boolean fixed() {
      return true;
   }

   @Override
   public String category() {
      return Tx.t("System", "System");
   }

   @Override
   public String about() {
      return Tx.t("Get more apps for your phone or take them off your home screen again.", "Hol dir weitere Apps auf dein Handy oder nimm sie wieder von der Startseite.");
   }

   @Override
   public boolean back() {
      return this.nav.pop();
   }

   @Override
   public void draw(Ui ui) {
      this.nav.draw(ui, p -> {
         ui.c.rect(0.0F, 0.0F, Canvas.W, Canvas.H, 0.0F, Look.bg());
         if (p.app == null) {
            this.list(ui, p);
         } else {
            this.detail(ui, p);
         }
      });
   }

   private void list(Ui ui, Page p) {
      Canvas c = ui.c;
      Os os = Phone.os;
      List<App> more = new ArrayList<>();
      List<App> fixed = new ArrayList<>();
      for (App a : os.all()) {
         (a.fixed() ? fixed : more).add(a);
      }

      float poster = more.isEmpty() ? 0.0F : POSTER + 30.0F;
      float height = 128.0F + poster + 44.0F + more.size() * 84.0F + 54.0F + fixed.size() * 84.0F + 60.0F;
      ui.beginScroll(p.scroll, 0.0F, 0.0F, Canvas.W, Canvas.H, height);
      c.bold(13.0F, Tx.today().toUpperCase(Tx.locale()), 20.0F, 76.0F, Look.sub());
      c.bold(33.0F, Tx.t("Today", "Heute"), 20.0F, 111.0F, Look.text());
      c.face(Me.texture(Me.skin()), Canvas.W - 58.0F, 78.0F, 38.0F, 19.0F);
      float y = 128.0F;
      if (!more.isEmpty()) {
         // Jeden Tag eine andere App im grossen Feld
         App star = more.get((int)(System.currentTimeMillis() / 86_400_000L % more.size()));
         this.poster(ui, star, y);
         y += poster;
         c.bold(21.0F, Tx.t("More apps", "Weitere Apps"), 20.0F, y + 14.0F, Look.text());
         y += 30.0F;
         for (App a : more) {
            this.line(ui, a, y);
            y += 84.0F;
         }

         y += 14.0F;
      }

      c.bold(21.0F, Tx.t("Always on every phone", "Immer auf jedem Handy"), 20.0F, y + 14.0F, Look.text());
      y += 30.0F;

      for (App a : fixed) {
         this.line(ui, a, y);
         y += 84.0F;
      }

      ui.endScroll();
      c.rect(0.0F, 0.0F, Canvas.W, 46.0F, 0.0F, Look.bg());
      c.vertical(0.0F, 46.0F, Canvas.W, 18.0F, 0.0F, Look.bg(), Look.alpha(Look.bg(), 0.0F));
   }

   private static final float POSTER = 356.0F;

   private void poster(Ui ui, App a, float y) {
      Canvas c = ui.c;
      float x = 16.0F;
      float w = Canvas.W - 32.0F;
      int id = Ui.id("store-poster");
      boolean hit = ui.tap(id, x, y, w, POSTER);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.025F, Canvas.W * 0.5F, y + POSTER * 0.5F);
      c.shadow(x, y + 10.0F, w, POSTER, 20.0F, 26.0F, Look.dark ? 0x80000000 : 0x40101426);
      a.backdrop(c, x, y, w, POSTER, 20.0F);
      c.clip(x, y, w, POSTER);
      c.circle(x + w * 0.5F, y + 128.0F, 150.0F, 0x14FFFFFF);
      c.circle(x + w * 0.5F, y + 128.0F, 108.0F, 0x14FFFFFF);
      c.push();
      c.rotate(-8.0F, x + w * 0.5F, y + 128.0F);
      c.shadow(x + w * 0.5F - 70.0F, y + 72.0F, 140.0F, 140.0F, 37.0F, 28.0F, 0x80000000);
      a.icon(c, x + w * 0.5F - 70.0F, y + 58.0F, 140.0F);
      c.pop();
      c.vertical(x, y + 200.0F, w, POSTER - 200.0F, 0.0F, 0x00000000, 0xB3000000);
      c.unclip();
      c.bold(12.5F, Tx.t("APP OF THE DAY", "APP DES TAGES"), x + 20.0F, y + 258.0F, 0xBFFFFFFF);
      c.bold(29.0F, Type.fit(Face.BOLD, 29.0F, a.name(), 220.0F), x + 20.0F, y + 290.0F, Look.WHITE);
      c.paragraph(Face.TEXT, 14.0F, first(a.about()), x + 20.0F, y + 313.0F, 212.0F, 18.0F, 0xD9FFFFFF, false);
      c.pop();
      this.get(ui, a, x + w - 110.0F, y + POSTER - 52.0F, 92.0F, true);
      if (hit) {
         this.nav.push(new Page(a));
      }
   }

   private static String first(String s) {
      int end = s.indexOf(". ");
      return end < 0 ? s : s.substring(0, end + 1);
   }

   private void line(Ui ui, App a, float y) {
      Canvas c = ui.c;
      if (!c.shows(0.0F, y, Canvas.W, 84.0F)) {
         return;
      }

      int id = Ui.id("store-" + a.id);
      boolean hit = ui.tap(id, 10.0F, y, Canvas.W - 120.0F, 80.0F);
      c.push();
      c.alpha(1.0F - ui.press(id) * 0.35F);
      a.icon(c, 20.0F, y + 10.0F, 60.0F);
      c.bold(16.5F, Type.fit(Face.BOLD, 16.5F, a.name(), 176.0F), 94.0F, y + 35.0F, Look.text());
      c.text(13.0F, a.category(), 94.0F, y + 55.0F, Look.sub());
      c.pop();
      this.get(ui, a, Canvas.W - 108.0F, y + 25.0F, 90.0F, false);
      c.rect(94.0F, y + 83.0F, Canvas.W - 112.0F, 0.75F, 0.0F, Look.line());
      if (hit) {
         this.nav.push(new Page(a));
      }
   }

   /** Runder Knopf: graue Flaeche, farbige Schrift; auf dem Plakat hell. */
   private void get(Ui ui, App a, float x, float y, float w, boolean light) {
      Canvas c = ui.c;
      boolean has = Phone.os.has(a);
      int id = Ui.id("store-get-" + a.id, light ? 1 : 0);
      boolean hit = ui.tap(id, x - 4.0F, y - 6.0F, w + 8.0F, 42.0F);
      c.push();
      c.scale(1.0F - ui.press(id) * 0.06F, x + w * 0.5F, y + 15.0F);
      c.rect(x, y, w, 30.0F, 15.0F, light ? 0x40FFFFFF : Look.raised());
      c.centered(Face.BOLD, 13.5F, has ? Tx.t("OPEN", "ÖFFNEN") : Tx.t("GET", "HOLEN"), x + w * 0.5F, y + 15.0F, light ? Look.WHITE : Look.accent);
      c.pop();
      if (!hit) {
         return;
      }

      if (has) {
         Phone.os.open(a);
      } else {
         Prefs.install(a.id, true);
         Sounds.play(Sounds.POWER);
         ui.toast(Tx.t(a.name() + " is on your home screen", a.name() + " liegt auf deiner Startseite"));
      }
   }

   private void detail(Ui ui, Page p) {
      Canvas c = ui.c;
      App a = p.app;
      int lines = Type.wrap(Face.TEXT, 15.5F, a.about(), Canvas.W - 40.0F).size();
      ui.beginScroll(p.scroll, 0.0F, 98.0F, Canvas.W, Canvas.H - 98.0F, 330.0F + lines * 22.0F + 80.0F);
      c.shadow(20.0F, 28.0F, 112.0F, 112.0F, 30.0F, 18.0F, Look.dark ? 0x66000000 : 0x40101426);
      a.icon(c, 20.0F, 20.0F, 112.0F);
      c.bold(23.0F, Type.fit(Face.BOLD, 23.0F, a.name(), 220.0F), 150.0F, 52.0F, Look.text());
      c.text(14.0F, a.category(), 150.0F, 75.0F, Look.sub());
      this.get(ui, a, 150.0F, 101.0F, 96.0F, false);
      if (!a.fixed() && Phone.os.has(a) && ui.iconButton(Ui.id("store-remove"), Icon.TRASH, 278.0F, 116.0F, 22.0F, Look.RED, 0)) {
         Phone.os.askRemove(a);
      }

      c.rect(20.0F, 160.0F, Canvas.W - 40.0F, 0.75F, 0.0F, Look.line());
      this.fact(c, 0, Tx.t("PRICE", "PREIS"), Tx.t("Free", "Gratis"));
      this.fact(c, 1, Tx.t("MADE BY", "VON"), "Vexor");
      this.fact(c, 2, Tx.t("INSTALLED", "INSTALLIERT"), a.fixed() ? Tx.t("Always", "Immer") : Phone.os.has(a) ? Tx.t("Yes", "Ja") : Tx.t("No", "Nein"));
      c.rect(20.0F, 226.0F, Canvas.W - 40.0F, 0.75F, 0.0F, Look.line());
      c.bold(19.0F, Tx.t("About this app", "Über diese App"), 20.0F, 262.0F, Look.text());
      c.paragraph(Face.TEXT, 15.5F, a.about(), 20.0F, 292.0F, Canvas.W - 40.0F, 22.0F, Look.sub(), false);
      ui.endScroll();
      if (ui.header("", true)) {
         this.nav.pop();
      }
   }

   private void fact(Canvas c, int index, String label, String value) {
      float w = (Canvas.W - 40.0F) / 3.0F;
      float cx = 20.0F + w * (index + 0.5F);
      c.centered(Face.BOLD, 11.0F, label, cx, 180.0F, Look.faint());
      c.centered(Face.BOLD, 17.0F, value, cx, 204.0F, Look.sub());
      if (index > 0) {
         c.rect(20.0F + w * index, 178.0F, 0.75F, 32.0F, 0.0F, Look.line());
      }
   }
}